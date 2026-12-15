#!/usr/bin/env python3
"""Монитор открытых производственных запросов.

Миграция state.json с ревизии 3 сохраняет URL из обоих старых
списков истории. Карточки загружаются заново, поскольку старые контрольные
суммы описывали весь HTML. Новый файл хранит URL, контрольные суммы, сроки,
признаки проверки и причины ручной проверки. Состояние заменяется атомарно.

При отсутствии или повреждении истории цикл заново собирает базу по каждому
распознанному индексу. Признак новизны относится к впервые замеченному URL
в индексе с ранее сохранённой исходной выборкой. Дата публикации и наличие заказа
требуют отдельного подтверждения. Знакомые URL сохраняются при исчезновении
из индекса. Очередь ручной проверки хранится до повторной успешной загрузки
и оценки карточки, в том числе если ссылка временно исчезла из индекса.

Очередь хранит URL, источник, оценку заголовка и время попытки до успешной
оценки, в том числе при повторной проверке знакомой карточки. Состояние
хранит обезличенный отчёт до его записи и вывода в журнал. Счётчик впервые замеченных URL относится к индексу
с сохранённой исходной выборкой. Даты выхода новых публикаций цикл
не подтверждает, поэтому new_publications имеет значение null.
Префикс и прежние поля AMAPS_REPORT_V1 сохраняются. Значение null у числа
новых сигналов означает, что нулевой результат не установлен. Положительное
число при неполном охвате учитывает только наблюдённые сигналы.
"""
import datetime as dt
import hashlib
from zoneinfo import ZoneInfo, ZoneInfoNotFoundError
from collections import Counter
import json
import os
import re
import sys
import shutil
import subprocess
import tempfile
import time
import urllib.parse
import urllib.error
import urllib.request
import urllib.robotparser
from pathlib import Path
from html.parser import HTMLParser

ROOT = Path(__file__).resolve().parent
OUTPUT = ROOT / 'report.json'
STATE = ROOT / 'state.json'
SOURCES = [
    ('metallportal', 'https://metallportal.com/zakazi', r'^/zakazi/[a-z0-9-]+/?$'),
    ('detalexpress', 'https://detalexpress.ru/orders', r'^/orders/ord-\d+/?$'),
    ('metalorders', 'https://metalloobrabotchiki.ru/orders', r'^/orders/\d+$'),
    ('moscow_orders', 'https://msk.metalloobrabotchiki.ru/orders', r'^/orders/\d+$'),
    ('ceh', 'https://xn----7sbocllqn1abl5bl1g.xn--p1ai/zakazy', r'^/zakazy/[a-z0-9]{12,}$'),
    ('tomsk_subcontract', 'https://subcontract.tomsk.ru/uslugi/proizvodstvennye-zakazy/', r'^/uslugi/[^#?]+$'),
    ('energybase_parts', 'https://energybase.ru/tender/catalog/parts-manufacturing', r'^/tender/[0-9a-f-]{20,}$'),
    ('kontur_metalwork', 'https://zakupki.kontur.ru/category/raboty-i-uslugi-po-metalloobrabotke', r'^/(?:IS\d+|\d{5,}(?:_\d+)?)$'),
]
# Public entry routes for sources without a verified accessible card adapter.
# The consumer must perform address search even when the server scan is healthy.
EXTERNAL_SEARCH_ROUTES = (
    ('mtl.by', 'https://mtl.by/zayavki/'),
    ('metalhub.app', 'https://metalhub.app/'),
    ('bidzaar.com', 'https://bidzaar.com/'),
)
FALLBACK_QUERIES = ('алюминиевый корпус крышка основание по чертежам',
                    'изготовление деталей Д16Т АМГ АД31 по чертежам',
                    'заказ электроэрозионная обработка')
BLOCKS = ('контакты скрыты до регистрации', 'реквизиты скрыты до регистрации', 'подключите подходящий «тариф»', 'разовый доступ', 'контакты заказчика скрыты', 'войдите как исполнитель', 'купите доступ', 'авторизируйтесь как исполнитель', 'чертежи скрыты', 'оплатите доступ к текущему заказу', 'контакты заказчика доступны только зарегистрированным пользователям')
CARD_FRESH_SECONDS = 7200
REJECTION_RECHECK_SECONDS = 86400
RUN_BUDGET_SECONDS = 480
SOURCE_BUDGET_SECONDS = 70
# Pause direct polling after access refusal; keep source in the fallback registry.
DIRECT_PAUSE_SECONDS = {'robots_disallowed': 86400, 'robots_unavailable': 21600,
                        'http_access_denied': 86400, 'http_rate_limited': 21600,
                        'access_page_detected': 86400, 'detail_access_blocked': 21600}
NORMAL_DETAIL_BATCH = 16
LARGE_QUEUE_DETAIL_BATCH = 48
LARGE_QUEUE_THRESHOLD = 100
# Synthetic hypotheses. These labels cannot establish eligibility.
UNVERIFIED_SCOPE_LABELS = {
    'metallportal.com': 'описание',
    'detalexpress.ru': 'описание заказа',
    'xn----7sbocllqn1abl5bl1g.xn--p1ai': 'описание заявки',
    'subcontract.tomsk.ru': 'производственное задание',
    'energybase.ru': 'предмет закупки',
    'zakupki.kontur.ru': 'объект закупки',
}
PROFILE_MATERIAL = r'алюмини|\b(?:д16т|амг\d*|ад31|ад0|6061|7075)\b'
PROFILE_EDM = r'электроэроз|проволочн\w*\s+эдм'
DOCUMENT_PATH = re.compile(r'\.(?:pdf|zip|rar|7z|step|stp|dwg|dxf|xlsx|docx)$', re.I)
CARD_POLICY_REVISION = 3
NEGATIVE = ('сварка', 'чугун', 'сталь 20', 'сталь 45', 'пружин', 'гибка', 'отливк', 'литьё')
UA = 'AMAPS-PublicDemandMonitor/1.0 (public pages only; no automation of messages)'
MONTHS = dict(zip(
    'января февраля марта апреля мая июня июля августа сентября октября ноября декабря'.split(),
    range(1, 13)))
DATE = r'(?:\d{1,2}\.\d{1,2}\.\d{4}|\d{4}-\d{2}-\d{2}|\d{1,2}\s+(?:' + '|'.join(MONTHS) + r')\s+\d{4})'
DEADLINE = (r'окончание\s+при[её]ма(?:\s+(?:заявок|предложений))?|'
            r'при[её]м\s+(?:заявок|предложений)\s+до|'
            r'срок\s+подачи(?:\s+(?:заявок|предложений))?|подать\s+до|'
            r'дата\s+окончания(?:\s+при[её]ма\s+(?:заявок|предложений))?|'
            r'сбор\s+(?:кп|предложений)\s+(?:по|до)')
DESCRIPTION = r'\bописание\s+заказа\b'
RELATED_ORDERS = r'\b(?:похожие|другие|рекомендуемые)\s+заказы\b'
DESCRIPTION_END = (r'\b(?:контакты\s+заказчика|дата\s+публикации|опубликовано|'
                   r'статус(?:\s+заказа)?(?=\s*:)|документы\s+заказа|вложения|похожие\s+заказы|'
                   r'другие\s+заказы|' + DEADLINE + r')\b')
FORMAT_GAPS = {'order_scope_unrecognized', 'deadline_unrecognized',
               'deadline_today_time_unverified', 'ambiguous_order_page', 'source_format_unverified',
               'publication_date_conflict'}
HARD_REJECTIONS = {'closed', 'deadline_expired', 'restricted_end_use', 'supplier_ad', 'contact_hidden'}
ENERGYBASE_INDEX_FIELDS = {
    'announced_dates_recognized': r'дата объявления',
    'submission_deadlines_recognized': r'дата и время окончания подачи заявок',
}
INDEX_DATE = r'(\d{1,2}\s+(?:' + '|'.join(MONTHS) + r')\s+\d{4})'
INDEX_TIME = r'\s+г\.,\s+(?:[01]\d|2[0-3]):[0-5]\d(?![\d:])'
PROFILE_WORDS = ('алюмини', 'д16т', 'амг', 'ад31', 'корпус', 'крышк', 'фрезер', 'электроэроз')


def parse_date(raw):
    try:
        if '.' in raw:
            day, month, year = map(int, raw.split('.'))
        elif '-' in raw:
            year, month, day = map(int, raw.split('-'))
        else:
            day, month_word, year = raw.split()
            day, month, year = int(day), MONTHS[month_word], int(year)
        return dt.date(year, month, day)
    except ValueError:
        return None


class NoRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, req, fp, code, msg, headers, newurl):
        return None

class Page(HTMLParser):
    def __init__(self):
        super().__init__(convert_charrefs=True)
        self.links = []
        self.text = []
        self.active = None
        self.skip = 0
    def handle_starttag(self, tag, attrs):
        if tag in ('script', 'style', 'noscript', 'nav', 'footer', 'header'):
            self.skip += 1
        if self.skip:
            return
        if tag == 'a':
            self.active = {'href': dict(attrs).get('href', ''), 'text': ''}
    def handle_data(self, data):
        if not self.skip and data.strip():
            if self.active is None or not DOCUMENT_PATH.search(urllib.parse.urlsplit(self.active['href']).path):
                self.text.append(data.strip())
            if self.active is not None:
                self.active['text'] += data.strip() + ' '
    def handle_endtag(self, tag):
        if tag in ('script', 'style', 'noscript', 'nav', 'footer', 'header'):
            self.skip = max(0, self.skip - 1)
        if self.skip:
            return
        if tag == 'a' and self.active is not None:
            self.links.append(self.active)
            self.active = None
    def text_value(self):
        return ' '.join(self.text)

def safe_error_reason(exc):
    # Never log arbitrary exception text, URLs, credentials or response bodies.
    if isinstance(exc, urllib.error.HTTPError):
        return 'HTTP ' + str(exc.code)
    if isinstance(exc, TimeoutError):
        return 'timeout'
    if isinstance(exc, urllib.error.URLError):
        return 'network_error'
    if isinstance(exc, ValueError):
        message = str(exc)
        if message in ('robots.txt: prohibited or unavailable', 'Redirect to a different resource',
                       'HTML exceeds the scan limit'):
            return message
        if message.startswith('Not HTML:'):
            return 'non_html_response'
    return type(exc).__name__


def decode_html(body, content_type):
    """Honor explicit supported Cyrillic encodings, never guess from page prose."""
    if body.startswith(b'\xef\xbb\xbf'):
        return body.decode('utf-8-sig', errors='replace')
    declared = re.search(r'charset\s*=\s*["\']?([a-z0-9._-]+)', content_type, re.I)
    if not declared:
        declared = re.search(rb'<meta\b[^>]{0,512}\bcharset\s*=\s*["\']?([a-z0-9._-]+)', body[:8192], re.I)
        charset = declared.group(1).decode('ascii').lower() if declared else 'utf-8'
    else:
        charset = declared.group(1).lower()
    allowed = {'utf-8': 'utf-8', 'utf8': 'utf-8', 'windows-1251': 'cp1251',
               'cp1251': 'cp1251', 'iso-8859-5': 'iso8859-5', 'koi8-r': 'koi8-r'}
    return body.decode(allowed.get(charset, 'utf-8'), errors='replace')


def get(url, timeout=16):
    req = urllib.request.Request(url, headers={'User-Agent': UA, 'Accept': 'text/html,application/xhtml+xml'})
    with urllib.request.build_opener(NoRedirect()).open(req, timeout=timeout) as rsp:
        if rsp.status != 200:
            raise ValueError('HTTP ' + str(rsp.status))
        if canonical_url(rsp.geturl()) != canonical_url(url):
            raise ValueError('Redirect to a different resource')
        typ = rsp.headers.get('Content-Type', '')
        if 'html' not in typ:
            raise ValueError('Not HTML: ' + typ[:60])
        body = rsp.read(1_500_001)
        if len(body) > 1_500_000:
            raise ValueError('HTML exceeds the scan limit')
        return decode_html(body, typ)

def robots_allowed(url, cache):
    u = urllib.parse.urlparse(url)
    host = u.scheme + '://' + u.netloc
    if host not in cache:
        rp = urllib.robotparser.RobotFileParser()
        rp.set_url(host + '/robots.txt')
        try:
            req = urllib.request.Request(rp.url, headers={'User-Agent': UA})
            with urllib.request.build_opener(NoRedirect()).open(req, timeout=16) as response:
                content = response.read(512_001)
                if response.status != 200 or len(content) > 512_000:
                    raise ValueError('Invalid robots.txt response')
                robots = content.decode('utf-8-sig')
                if robots.lstrip().startswith('<'):
                    raise ValueError('Expected robots.txt, got markup')
                rp.parse(robots.splitlines())
            cache[host] = rp
        except Exception:
            cache[host] = None
    rp = cache[host]
    return rp is not None and rp.can_fetch(UA, url)

def find_links(html, base, pattern):
    page = Page()
    page.feed(html)
    base_host = urllib.parse.urlparse(base).netloc
    found = {}
    for link in page.links:
        u = urllib.parse.urljoin(base, link['href']).split('#')[0]
        p = urllib.parse.urlparse(u)
        if p.scheme != 'https' or p.netloc != base_host or not re.fullmatch(pattern, p.path, flags=re.I):
            continue
        u = p._replace(query='', fragment='').geturl()
        # Сам каталог и его варианты с параметрами не являются карточками.
        if p.path.rstrip('/') == urllib.parse.urlparse(base).path.rstrip('/'):
            continue
        if u not in found:
            found[u] = link['text'].strip()[:180]
    return list(found.items())

def canonical_url(url):
    p = urllib.parse.urlparse(url)
    if p.hostname == 'metalloobrabotchiki.ru' or (p.hostname or '').endswith('.metalloobrabotchiki.ru'):
        return 'https://metalloobrabotchiki.ru' + p.path
    return p.scheme + '://' + p.netloc + p.path

class CatalogTable(HTMLParser):
    """Read only table cell boundaries; never guess row identity from prose."""
    def __init__(self):
        super().__init__(convert_charrefs=True)
        self.tables = []
        self.table = None
        self.row = None
        self.cell = None
        self.depth = 0

    def handle_starttag(self, tag, attrs):
        if tag == 'table':
            self.depth += 1
            if self.depth == 1:
                self.table = []
        elif self.depth == 1 and tag == 'tr':
            self.row = []
        elif self.depth == 1 and tag in ('td', 'th') and self.row is not None:
            self.cell = []
        elif self.depth == 1 and tag == 'br' and self.cell is not None:
            self.cell.append(' ')

    def handle_data(self, data):
        if self.depth == 1 and self.cell is not None:
            self.cell.append(data)

    def handle_endtag(self, tag):
        if self.depth == 1 and tag in ('td', 'th') and self.cell is not None:
            self.row.append(re.sub(r'\s+', ' ', ' '.join(self.cell)).strip())
            self.cell = None
        elif self.depth == 1 and tag == 'tr' and self.row is not None:
            self.table.append(self.row)
            self.row = None
            self.cell = None
        elif tag == 'table' and self.depth:
            if self.depth == 1:
                self.tables.append(self.table)
                self.table = None
                self.row = None
                self.cell = None
            self.depth -= 1


def catalog_cells(row):
    # The observed 2026 Tomsk table has an unlabeled, text-empty seventh column.
    # Accept only this verified extension; never discard an unknown populated column.
    return row[:6] if len(row) == 7 and not row[6].strip() else row


def tomsk_catalog_rows(html, now):
    """The public catalog uses row IDs, not individual order links.
    Date of update is not a submission deadline. Never promote these rows
    or publish their body, contact, drawings or linked third-party files.
    """
    parsed = CatalogTable()
    parsed.feed(html)
    headers = ('id внутр', 'заказ', 'содержание заказа', 'чертеж', 'дата актуализации', 'приложения')
    candidates = []
    for table in parsed.tables:
        matches = [i for i, row in enumerate(table) if
                   tuple(x.lower().replace('ё', 'е').strip() for x in catalog_cells(row)) == headers]
        if len(matches) == 1:
            candidates.append(table[matches[0] + 1:])
    if len(candidates) != 1:
        return None
    rows, invalid = {}, 0
    duplicate_ids = set()
    for raw_cells in candidates[0]:
        cells = catalog_cells(raw_cells)
        if not any(cells):
            continue
        if len(cells) != 6 or not re.fullmatch(r'\d{1,8}', cells[0]) or not cells[1] or not cells[2]:
            invalid += 1
            continue
        try:
            value = parse_date(cells[4].lower())
        except (KeyError, TypeError, ValueError):
            value = None
        if value is None or value > now or value.year != now.year:
            invalid += 1
            continue
        row_id = cells[0]
        if row_id in rows or row_id in duplicate_ids:
            invalid += 1
            duplicate_ids.add(row_id)
            rows.pop(row_id, None)
            continue
        description = (cells[1] + ' ' + cells[2]).lower()
        profile = bool(re.search(PROFILE_MATERIAL + '|' + PROFILE_EDM, description))
        blocked = bool(re.search(r'военн|боеприпас|вооруж[её]н|оборонн|ракетн|двойн\w+ назначен|\bгоз\b', description))
        rows[row_id] = {'catalog_row_id': row_id, 'catalog_year': value.year,
                        'catalog_update_date': value.isoformat(),
                        'evidence_sha256': hashlib.sha256(json.dumps(raw_cells, ensure_ascii=False).encode()).hexdigest(),
                        'profile_hint': profile and not blocked,
                        'restricted_hint': blocked}
    return {'rows': list(rows.values()), 'invalid_rows': invalid,
            'header_recognized': True}


class IndexStructure(HTMLParser):
    """No page bodies, attributes, URLs, titles, or raw text leave this helper."""
    def __init__(self):
        super().__init__(convert_charrefs=True)
        self.tags = Counter()
        self.title = []
        self.in_title = False
        self.app_shell = False

    def handle_starttag(self, tag, attrs):
        if tag in ('table', 'tbody', 'tr', 'td', 'th', 'script', 'noscript', 'form', 'a', 'iframe'):
            self.tags[tag] += 1
        if tag == 'title':
            self.in_title = True
        if tag in ('div', 'main') and dict(attrs).get('id') in ('app', 'root', '__next', '__nuxt'):
            self.app_shell = True

    def handle_endtag(self, tag):
        if tag == 'title':
            self.in_title = False

    def handle_data(self, data):
        if self.in_title:
            self.title.append(data)


def structural_index_diagnostics(html):
    probe = IndexStructure()
    probe.feed(html)
    tables = CatalogTable()
    tables.feed(html)
    page = Page()
    page.feed(html)
    plain = re.sub(r'\s+', ' ', page.text_value().lower().replace('ё', 'е'))
    expected = ('id внутр', 'заказ', 'содержание заказа', 'чертеж', 'дата актуализации', 'приложения')
    observed = [tuple(x.lower().replace('ё', 'е').strip() for x in row)
                for table in tables.tables for row in table]
    title = ' '.join(probe.title).strip().lower()
    # Strong page-title signals only. Script/app markers are not proof of denial.
    blocked = bool(re.fullmatch(r'(?:access denied|forbidden|403 forbidden|too many requests|'
                                r'429 too many requests|just a moment\.{0,3}|'
                                r'доступ запрещен|доступ запрещён|проверка безопасности)', title))
    return {'html_chars': len(html), 'replacement_chars': html.count('\ufffd'),
            'tag_counts': {tag: probe.tags[tag] for tag in
                           ('table', 'tbody', 'tr', 'td', 'th', 'script', 'noscript', 'form', 'a', 'iframe')},
            'completed_tables': len(tables.tables),
            'row_width_counts': dict(sorted(Counter(len(row) for row in observed).items())),
            'catalog_header_matches': sum(tuple(catalog_cells(row)) == expected for row in observed),
            'catalog_label_flags': {str(i): label in plain for i, label in enumerate(expected)},
            'app_shell_hint': probe.app_shell, 'explicit_access_title': blocked,
            'visible_chars': len(plain),
            'empty_catalog_hint': bool(re.search(r'\b(?:заказов нет|заказы отсутствуют|нет активных заказов)\b', plain))}


def policy_revision(url):
    # Refresh only the affected portal, not hundreds of unrelated cached cards.
    host = urllib.parse.urlparse(canonical_url(url)).hostname
    return 5 if host in ('detalexpress.ru', 'metallportal.com', 'xn----7sbocllqn1abl5bl1g.xn--p1ai') else 4 if host == 'metalloobrabotchiki.ru' else CARD_POLICY_REVISION


def render_public_index(url, seconds):
    """Only for a public, robots-permitted Ceh index; no login/interaction."""
    chrome = next((path for binary in ('google-chrome', 'google-chrome-stable', 'chromium', 'chromium-browser')
                   if (path := shutil.which(binary))), None)
    if not chrome or seconds < 5:
        return None, 'renderer_unavailable_or_budget'
    try:
        with tempfile.TemporaryDirectory(prefix='amaps-public-chrome-') as profile:
            result = subprocess.run([chrome, '--headless', '--disable-gpu', '--disable-dev-shm-usage',
                                     '--no-first-run', '--no-default-browser-check', '--disable-background-networking',
                                     '--user-data-dir='+profile, '--virtual-time-budget=7000', '--dump-dom', url],
                                    stdout=subprocess.PIPE, stderr=subprocess.DEVNULL,
                                    timeout=min(20, seconds), check=False)
        if result.returncode or not 1 <= len(result.stdout) <= 8_000_000:
            return None, 'renderer_failed'
        return result.stdout.decode('utf-8', errors='strict'), 'renderer_returned'
    except (OSError, UnicodeError, subprocess.TimeoutExpired):
        return None, 'renderer_failed'


def next_ceh_page(html, base, expected_page):
    """Follow only the actual rendered Next link on the same public index."""
    class PaginationLinks(HTMLParser):
        def __init__(self):
            super().__init__(convert_charrefs=True)
            self.links = []
            self.current = None
        def handle_starttag(self, tag, attrs):
            if tag == 'a':
                a = dict(attrs)
                self.current = {'href': a.get('href', ''),
                                'text': ' '.join((a.get('aria-label') or '', a.get('title') or ''))}
        def handle_data(self, data):
            if self.current is not None:
                self.current['text'] += ' '+data
        def handle_endtag(self, tag):
            if tag == 'a' and self.current is not None:
                self.links.append(self.current)
                self.current = None
    # Pagination often resides in a nav, intentionally ignored by Page.
    page = PaginationLinks()
    page.feed(html)
    target_base = urllib.parse.urlsplit(base)
    links = set()
    for link in page.links:
        if 'следующая страница' not in link['text'].lower():
            continue
        target = urllib.parse.urlsplit(urllib.parse.urljoin(base, link['href']))
        if (target.scheme == target_base.scheme and target.netloc == target_base.netloc
                and target.path == target_base.path and not target.fragment
                and urllib.parse.parse_qs(target.query) == {'page': [str(expected_page)]}):
            links.add(target.geturl())
    return next(iter(links)) if len(links) == 1 else None


def index_observations(key, html):
    if key not in ('ceh', 'energybase_parts'):
        return {}
    page = Page()
    page.feed(html)
    plain = re.sub(r'\s+', ' ', page.text_value().lower())
    if key == 'ceh':
        count = re.search(r'\bактуальные\s*:\s*(\d+)\s*/\s*всего\s*:\s*(\d+)\b', plain)
        return {'dynamic_index_placeholder': bool(re.search(r'\bзагрузка\s*(?:\.{3}|…)', plain)),
                'declared_active_count': int(count.group(1)) if count else None,
                'declared_total_count': int(count.group(2)) if count else None}
    return {
        field: sum(parse_date(value) is not None for value in re.findall(
            r'\b' + label + r'\s*:?\s*' + INDEX_DATE + INDEX_TIME, plain))
        for field, label in ENERGYBASE_INDEX_FIELDS.items()
    }


# Dates are publication dates, NOT submission deadlines.
DETAL_INDEX_HEADER = re.compile(r'\bзаказ\s*№\s*(\d+)\s+от\s+(\d{1,2}\.\d{1,2}\.\d{4})\b', re.I)
DETAL_ARCHIVE_DAYS = 90

def detal_index_metadata(html, urls, now):
    page = Page()
    page.feed(html)
    plain = re.sub(r'\s+', ' ', page.text_value())
    headers = list(DETAL_INDEX_HEADER.finditer(plain))
    records = {}
    seen = set()
    for i, header in enumerate(headers):
        ident = int(header.group(1))
        if ident in seen:
            records.pop(ident, None)
            continue
        seen.add(ident)
        date = parse_date(header.group(2))
        if date is None or date > now:
            continue
        block = plain[header.start():headers[i+1].start() if i+1 < len(headers) else len(plain)]
        records[ident] = {'publication_date': date.isoformat(),
                          'index_block_sha256': hashlib.sha256(block.encode('utf-8')).hexdigest()}
    matched = {}
    for url, _ in urls:
        parts = urllib.parse.urlsplit(canonical_url(url))
        match = re.fullmatch(r'/orders/ord-(\d+)/?', parts.path)
        if parts.hostname == 'detalexpress.ru' and match and int(match.group(1)) in records:
            matched[canonical_url(url)] = records[int(match.group(1))]
    return matched


def rfq_details(url, html, now, title=''):
    page = Page()
    page.feed(html)
    plain = re.sub(r'\s+', ' ', page.text_value())
    # Verified portal layout: after the primary contact block it embeds
    # other orders under the heading «Посмотрите открытые заказы».
    # Never trim unverified/multi-order pages or a heading before contacts.
    expected = re.fullmatch(r'/orders/(\d+)', urllib.parse.urlparse(url).path)
    is_metalorders = (urllib.parse.urlparse(canonical_url(url)).hostname == 'metalloobrabotchiki.ru')
    if is_metalorders and expected:
        contact = re.search(r'\bконтакты\s+заказчика\b', plain, flags=re.I)
        if contact:
            related_portal = re.search(r'\bпосмотрите\s+открытые\s+заказы\b', plain[contact.end():], flags=re.I)
            if related_portal:
                cut = contact.end() + related_portal.start()
                before = plain[:cut]
                ids = set(re.findall(r'заказ\s*№\s*(\d+)', before, flags=re.I))
                if ids == {expected.group(1)}:
                    plain = before
    # Verified DetalExpress layout: buyer's description/contact block precedes
    # supplier replies. Never treat a reply's delivery time as buyer deadline.
    detal = urllib.parse.urlsplit(canonical_url(url))
    detal_id = re.fullmatch(r'/orders/ord-(\d+)/?', detal.path)
    detal_headers = list(DETAL_INDEX_HEADER.finditer(plain))
    detal_verified = (detal.hostname == 'detalexpress.ru' and detal_id is not None
                      and len(detal_headers) == 1
                      and int(detal_headers[0].group(1)) == int(detal_id.group(1))
                      and bool(re.search(r'описание\s+заказа.*?контактные\s+данные', plain, re.I)))
    if detal_verified:
        plain = re.split(r'\b(?:заявки\s+на\s+исполнение|полезные\s+публикации)\b', plain, maxsplit=1, flags=re.I)[0]
    # Metallportal's observed 'Срок выполнения' is delivery time, not
    # a submission deadline. The portal's contact tariff is not a buyer contact.
    metall = urllib.parse.urlsplit(canonical_url(url)).hostname == 'metallportal.com'
    metall_headers = re.findall(r'\b(?:открыт|закрыт)\s*#\s*(\d+)\b', plain, re.I)
    metall_verified = (metall and len(metall_headers) == 1
                       and bool(re.search(r'\bсрок\s+выполнения\b.*?\bописание\b.*?\bконтакты\b', plain, re.I)))
    # Rendered public Ceh cards contain an order number, description, a
    # dedicated deadline section and buyer-information section. The text may
    # disagree with the structured deadline; never silently choose either.
    ceh = urllib.parse.urlsplit(canonical_url(url)).hostname == 'xn----7sbocllqn1abl5bl1g.xn--p1ai'
    ceh_ids = set(re.findall(r'\bномер\s+заказа\s*:\s*(зак-\d{8}-\d+)\b', plain, re.I))
    ceh_verified = (ceh and len(ceh_ids) == 1
                    and bool(re.search(r'\bописание\s+заказа\b.*?\bинформация\s+о\s+заказчике\b', plain, re.I))
                    and bool(re.search(r'\bокончание\s+при[её]ма\s+заявок\b', plain, re.I)))
    # Never qualify a listing or a page combining several RFQs as a single order.
    order_ids = set(re.findall(r'заказ\s*№\s*(\d+)', plain, flags=re.I))
    ambiguous_page = len(order_ids) > 1 or (
        is_metalorders and (expected is None or order_ids != {expected.group(1)}))
    related = re.search(RELATED_ORDERS, plain, flags=re.I)
    if related:
        plain = plain[:related.start()]
    normalized = plain.lower()
    scope_label = UNVERIFIED_SCOPE_LABELS.get(urllib.parse.urlsplit(url).hostname)
    if detal_verified or metall_verified or ceh_verified:
        scope_label = None
    description = (r'\bописание\b' if metall_verified else
                   DESCRIPTION if scope_label is None else rf'\b{scope_label}\b')
    descriptions = list(re.finditer(description, normalized))
    ambiguous_page = ambiguous_page or len(descriptions) > 1
    scope = ''
    if len(descriptions) == 1:
        tail = plain[descriptions[0].end():]
        end = re.search(DESCRIPTION_END + (r'|\bконтактные\s+данные\b' if detal_verified else r'|\bконтакты\b' if metall_verified else r'|\bгеография\s+исполнителей\b|\bинформация\s+о\s+заказчике\b' if ceh_verified else ''), tail, flags=re.I)
        scope = (tail[:end.start()] if end else tail).strip(' :—-')
    lowered = scope.lower()
    date_end = r'(?![\w/-]|\.\d)'
    dates = {parse_date(raw) for raw in re.findall(r'(?<![\w./-])' + DATE + date_end, normalized)}
    deadline_dates = set()
    deadline_invalid = False
    deadline_labels = DEADLINE + (r'|срок\s+при[её]ма\s+заявок' if ceh_verified else '')
    for label in re.finditer(r'\b(?:' + deadline_labels + r')\b', normalized):
        tail = normalized[label.end():]
        value = re.match(r'\s*(?::\s*)?(?:до\s+)?(' + DATE + r')' + date_end, tail)
        date = parse_date(value.group(1)) if value else None
        if date is None:
            deadline_invalid = True
            continue
        deadline_dates.add(date)
        if re.match(r'\s*(?:[/–—-]|или\b|либо\b|,?\s*и\b)\s*(?:до\s+)?\d', tail[value.end():]):
            deadline_invalid = True
    ambiguous_page = ambiguous_page or len(deadline_dates) > 1
    closed = bool(re.search(
        r'при[её]м (?:заявок|предложений) (?:заверш[её]н|закрыт|прекращ[её]н)|'
        r'(?:закупка|процедура) (?:завершена|отменена)|заказ (?:закрыт|отмен[её]н)|'
        r'\bзакрыт\b|договор заключ[её]н', normalized))
    material = bool(re.search(PROFILE_MATERIAL, lowered))
    edm = bool(re.search(PROFILE_EDM, lowered))
    profile_hint = re.compile(PROFILE_MATERIAL + '|' + PROFILE_EDM, re.I)
    publication_dates = {
        parse_date(value) for value in re.findall(
            r'\b(?:дата публикации|опубликовано)\s*:?\s*(' + DATE + ')' + date_end, normalized)
    }
    if detal_verified:
        publication_dates.add(parse_date(detal_headers[0].group(2)))
    if is_metalorders and expected:
        header = r'\bзаказ\s*№\s*' + expected.group(1) + r'\s+от\s+'
        for label in re.finditer(header, normalized):
            date_match = re.match(r'\d{1,2}\.\d{1,2}\.\d{4}' + date_end,
                                  normalized[label.end():])
            publication_dates.add(parse_date(date_match.group()) if date_match else None)
    publication_conflict = bool(publication_dates) and (
        len(publication_dates) != 1 or None in publication_dates
        or (len(deadline_dates) == 1 and next(iter(publication_dates)) > next(iter(deadline_dates))))
    deadline_verified = (scope_label is None and bool(scope) and not ambiguous_page
                         and not deadline_invalid and not publication_conflict and bool(deadline_dates))
    recent = deadline_verified and not closed and min(deadline_dates) > now
    relevance = (3 if material else 0) + (3 if edm else 0)
    if material or edm:
        relevance += sum(1 for x in ('фрезер', 'точен', 'токар', 'корпус', 'крышк', 'плит') if x in lowered)
        relevance += 2 * bool(edm or (material and re.search(r'корпус|крышк', lowered)))
    hidden = any(b in plain.lower() for b in BLOCKS)
    if metall_verified:
        # Do not let supplier replies or portal footer provide buyer evidence.
        hidden = hidden or 'показать контакты' in plain.lower()
        deadline_verified = False
        recent = False
    supplier_ad = bool(re.search(r'предлагаем услуги|оказываем услуги|принимаем заказы|ищем заказчиков|наше производство', lowered))
    sensitive_or_unknown = bool(re.search(
        r'военн|боеприпас|вооруж[её]н|оборонн|ракетн|двойн\w+ назначен|'
        r'\bгоз\b|ограниченн\w+ применен|экспортн\w+ контрол|'
        r'(?:неясн|неизвестн|неопредел[её]н)\w* назначен|назначение\s*:\s*не (?:указано|определено)',
        normalized))
    attachments = []
    attachment_hint = False
    for link in page.links:
        target = urllib.parse.urljoin(url, link['href'])
        parsed = urllib.parse.urlparse(target)
        if parsed.scheme == 'https' and parsed.netloc == urllib.parse.urlparse(url).netloc and not parsed.query and not parsed.fragment and DOCUMENT_PATH.search(parsed.path):
            attachments.append(target)
            attachment_hint |= bool(profile_hint.search(link['text'] + ' ' + urllib.parse.unquote(parsed.path)))
    negative = any(b in lowered for b in NEGATIVE)
    conflicting_material = material and any(word in lowered for word in ('чугун', 'сталь 20', 'сталь 45'))
    demand = bool(re.search(r'изготовлен|требуется|закупк|запрос\s+кп|ищем\s+подрядчика|заказ\s+на', lowered))
    scoped = bool(scope)
    reasons = []
    if ambiguous_page: reasons.append('ambiguous_order_page')
    if not scoped: reasons.append('order_scope_unrecognized')
    if scope_label is not None: reasons.append('source_format_unverified')
    if conflicting_material: reasons.append('conflicting_material')
    if not (material or edm):
        if profile_hint.search(title): reasons.append('title_profile_hint')
        if attachment_hint: reasons.append('attachment_profile_hint')
    if publication_conflict: reasons.append('publication_date_conflict')
    if not deadline_verified: reasons.append('deadline_unrecognized')
    if deadline_verified and min(deadline_dates) < now: reasons.append('deadline_expired')
    if deadline_verified and min(deadline_dates) == now: reasons.append('deadline_today_time_unverified')
    if closed: reasons.append('closed')
    if not (material or edm): reasons.append('material_or_edm_missing')
    if not demand: reasons.append('demand_missing')
    if hidden: reasons.append('contact_hidden')
    if negative: reasons.append('negative_process_or_material')
    if supplier_ad: reasons.append('supplier_ad')
    if sensitive_or_unknown: reasons.append('restricted_end_use')
    # Conservative preliminary filter, never automatic qualification.
    eligible = (recent and (material or edm) and demand and not hidden and not conflicting_material
                and scoped and scope_label is None and not supplier_ad and not sensitive_or_unknown)
    technical_reasons = sorted(set(reasons) & FORMAT_GAPS)
    commercial_reasons = sorted(set(reasons) - FORMAT_GAPS)
    civil_hint = bool(re.search(r'гражданск|пищев\w+ оборудован', lowered))
    process_hint = bool(re.search(r'фрезер|токар|чпу|механообработ|точени', lowered))
    subject_review = (not eligible and not (set(reasons) & HARD_REJECTIONS)
                      and not ambiguous_page and civil_hint and demand
                      and (material or edm or process_hint or profile_hint.search(title) or attachment_hint)
                      and (not negative or conflicting_material))
    commercial_decision = ('preliminary_signal' if eligible else
                           'manual_review' if subject_review else 'not_accepted')
    if hidden:
        status = 'НЕ ПРИНЯТА — сведения заказчика скрыты; открытый маршрут не установлен'
    elif eligible or subject_review:
        status = 'СИГНАЛ — требуется предметная проверка'
    else:
        status = 'НЕ ПРИНЯТА'
    return {'url': canonical_url(url), 'title': title or scope[:150], 'relevance': relevance,
            'aluminum_or_edm_in_order_description': material or edm,
            'source_card_format': 'Н/Д' if scope_label is not None or not scoped or ambiguous_page else 'recognized',
            'publication_date': (str(next(iter(publication_dates)))
                                 if scoped and not publication_conflict and not ambiguous_page and scope_label is None and len(publication_dates) == 1
                                 and None not in publication_dates else None),
            'technical_reasons': technical_reasons, 'commercial_reasons': commercial_reasons,
            'commercial_decision': commercial_decision,
            'recent_date_detected': recent, 'dates_on_page': sorted(str(d) for d in dates if d)[:10],
            'buyer_contact_hidden': hidden, 'buyer_and_live_need_confirmed': False,
            'eligible_preliminary': eligible, 'rejection_reasons': reasons, 'deadline_dates': [str(d) for d in sorted(deadline_dates)] if deadline_verified else [],
            'negative_material_or_process': negative, 'explicit_order_scope': scoped,
            'status': status,
            'document_links': sorted(set(attachments))[:20], 'documents_downloaded': 0,
            'evidence_sha256': hashlib.sha256(html.encode('utf-8')).hexdigest(),
            'details_sha256': hashlib.sha256(json.dumps([
                lowered, sorted(str(d) for d in deadline_dates), sorted(set(attachments)),
                closed, hidden, sensitive_or_unknown, deadline_invalid, ambiguous_page,
                sorted(str(d) for d in publication_dates),
            ], ensure_ascii=False).encode('utf-8')).hexdigest(),
            'observed_utc': dt.datetime.now(dt.timezone.utc).isoformat()}

def load_state(metadata=None):
    try:
        saved = json.loads(STATE.read_text(encoding='utf-8'))
        revision = saved['parser_revision']
        known = saved['seen_urls']
        history = saved['checked_urls']
        if revision not in (3, 4, 5) or not isinstance(known, list) or not isinstance(history, dict):
            raise ValueError('Unknown state schema')
        if not all(isinstance(url, str) for url in [*known, *history]):
            raise ValueError('Invalid URL history')
        if revision == 3:
            return 'migrated', {canonical_url(url) for url in [*known, *history]}, {}, set(), {}
        baselines = saved['source_baselines']
        if not isinstance(baselines, list) or not all(isinstance(key, str) for key in baselines):
            raise ValueError('Invalid source baselines')
        for row in history.values():
            if (not isinstance(row['checked_at'], (int, float))
                    or not isinstance(row['title_sha256'], str)
                    or not isinstance(row['details_sha256'], str)
                    or not isinstance(row['eligible'], bool)
                    or not isinstance(row['format_gap'], bool)
                    or not isinstance(row['review_reasons'], list)
                    or not all(isinstance(reason, str) for reason in row['review_reasons'])
                    or not isinstance(row['evidence_sha256'], str)
                    or not isinstance(row['deadline_dates'], list)):
                raise ValueError('Invalid detail history')
            for value in row['deadline_dates']:
                dt.date.fromisoformat(value)
        pending = saved['pending_urls'] if revision == 5 else {}
        if not isinstance(pending, dict):
            raise ValueError('Invalid pending queue')
        for entry in pending.values():
            if not isinstance(entry, list) or len(entry) != 4:
                raise ValueError('Invalid pending entry')
            source, priority, attempted_at, is_new = entry
            if (not isinstance(source, str) or type(priority) is not int
                    or not 0 <= priority <= len(PROFILE_WORDS)
                    or (attempted_at is not None and not isinstance(attempted_at, (int, float)))
                    or type(is_new) is not bool):
                raise ValueError('Invalid pending entry')
        if metadata is not None:
            metadata.update({key: saved[key] for key in
                             ('next_source', 'coverage_epochs', 'index_epochs', 'first_seen', 'unpublished_report', 'catalog_history', 'direct_pauses', 'detal_deferred')
                             if key in saved})
        return 'restored', set(known) | set(history) | set(pending), history, set(baselines), pending
    except FileNotFoundError:
        return 'missing', set(), {}, set(), {}
    except (OSError, ValueError, TypeError, KeyError):
        return 'invalid', set(), {}, set(), {}


def write_atomic(path, data):
    with tempfile.NamedTemporaryFile(mode='w', encoding='utf-8', dir=path.parent, delete=False) as file:
        temporary = Path(file.name)
        try:
            json.dump(data, file, ensure_ascii=False, indent=2)
            file.close()
            temporary.replace(path)
        finally:
            temporary.unlink(missing_ok=True)


def moscow_today() -> dt.date:
    """??????? ???? ??????. ??? tzdata ???????????? UTC+03:00.

    ????????????? ???????? ??????????? ?????? ? ??????? ????.
    """
    try:
        moscow = ZoneInfo('Europe/Moscow')
    except ZoneInfoNotFoundError:
        moscow = dt.timezone(dt.timedelta(hours=3))
    return dt.datetime.now(moscow).date()


def run(now=None):
    if now is None:
        now = moscow_today()
    metadata = {}
    history_status, known, history, baselines, pending = load_state(metadata)
    if metadata.get('unpublished_report'):
        report = metadata.pop('unpublished_report')
        report['replayed_report'] = True
        publish_report(report, make_state(known, history, baselines, pending, metadata))
        return 2  # A historical report cannot mark the current hour as scanned.
    # Удаляем только ошибочные записи самих каталогов из старого состояния.
    index_paths = {canonical_url(source[1]).rstrip('/') for source in SOURCES}
    def is_index(identity):
        return canonical_url(identity).rstrip('/') in index_paths
    known = {url for url in known if not is_index(url)}
    history = {url: row for url, row in history.items() if not is_index(url)}
    pending = {url: row for url, row in pending.items() if not is_index(url)}
    if 'first_seen' in metadata:
        metadata['first_seen'] = {url: value for url, value in metadata['first_seen'].items()
                                  if not is_index(url)}
    coverage_epochs = metadata.get('coverage_epochs', {})
    index_epochs = metadata.get('index_epochs', {})
    first_seen = metadata.get('first_seen', {})
    offset = next((i for i, source in enumerate(SOURCES) if source[0] == metadata.get('next_source')), 0)
    sources = SOURCES[offset:] + SOURCES[:offset]
    if sources:
        metadata['next_source'] = sources[1 % len(sources)][0]
    observed = set()
    next_baselines = set()
    scan_epoch = time.time()
    saved_pauses = metadata.get('direct_pauses', {})
    direct_pauses = {key: value for key, value in saved_pauses.items()
                     if isinstance(value, dict) and value.get('reason') in DIRECT_PAUSE_SECONDS
                     and isinstance(value.get('until'), (int, float))
                     and scan_epoch < value['until'] <= scan_epoch + 86400} if isinstance(saved_pauses, dict) else {}
    def pause_direct(key, stats, reason):
        expires = scan_epoch + DIRECT_PAUSE_SECONDS[reason]
        direct_pauses[key] = {'reason': reason, 'until': expires}
        stats['direct_paused'] = True
        stats['pause_reason'] = reason
        stats['direct_retry_utc'] = utc_epoch(expires)
    rejection_counts = Counter()
    source_stats = {}
    source_card_ids = {}
    index_card_ids = {}
    catalog_history = metadata.get('catalog_history', {})
    if not isinstance(catalog_history, dict):
        catalog_history = {}
    catalog_seen = set()
    detal_deferred = metadata.get('detal_deferred', {})
    if not isinstance(detal_deferred, dict):
        detal_deferred = {}
    deferred_this_run = set()
    skipped_recent = 0
    robots_cache = {}
    indexes_opened = 0
    attempted_in_run = set()
    run_deadline = time.monotonic() + RUN_BUDGET_SECONDS
    errors, results, changes, checked = [], [], [], 0
    successful_details = 0
    rejected = 0
    for key, base, path_pattern in sources:
        stats = source_stats[key] = {
            'index_opened': False, 'index_state': 'not_checked', 'direct_paused': False, 'links_found': 0, 'due_links': 0, 'checked': 0,
            'rejected': 0, 'errors': 0, 'skipped_recent': 0, 'new_publications': None,
            'first_observed_urls': None,
            'coverage': 'Н/Д', 'remaining_queue': None, 'detail_errors': 0,
            'unknown_details': None, 'coverage_gaps': [], 'pending_retries': 0,
        }
        listed = {}
        source_card_ids[key] = listed_ids = set()
        if key in direct_pauses:
            record = direct_pauses[key]
            stats.update(direct_paused=True, index_state='direct_paused', pause_reason=record['reason'],
                         direct_retry_utc=utc_epoch(record['until']))
            stats['coverage_gaps'].append('direct_pause_fallback_required')
            continue  # No requests at all, including robots, during a recorded pause.
        source_deadline = min(run_deadline, time.monotonic() + SOURCE_BUDGET_SECONDS)
        try:
            if time.monotonic() >= source_deadline:
                stats['coverage_gaps'].append('run_budget_exhausted')
                raise TimeoutError('Run budget exhausted before index')
            if not robots_allowed(base, robots_cache):
                host = urllib.parse.urlsplit(base)._replace(path='', query='', fragment='').geturl()
                stats['index_state'] = ('robots_disallowed' if robots_cache.get(host) is not None
                                        else 'robots_unavailable')
                raise ValueError('robots.txt: prohibited or unavailable')
            if time.monotonic() >= source_deadline:
                stats['coverage_gaps'].append('source_budget_exhausted')
                raise TimeoutError('Budget exhausted before index')
            html = get(base)
            index_epochs[key] = scan_epoch
            indexes_opened += 1
            stats['index_opened'] = True
            if key == 'ceh' and index_observations(key, html).get('dynamic_index_placeholder'):
                # Only after fetching an allowed index; never render an access-denied
                # page to work around an access restriction.
                if not structural_index_diagnostics(html)['explicit_access_title']:
                    rendered, render_status = render_public_index(base, source_deadline - time.monotonic())
                    stats['browser_render_status'] = render_status
                    if rendered and not structural_index_diagnostics(rendered)['explicit_access_title']:
                        observation = index_observations(key, rendered)
                        if (not observation['dynamic_index_placeholder'] and observation['declared_active_count'] is not None
                                and find_links(rendered, base, path_pattern)):
                            html = rendered
                            stats['browser_render_status'] = 'rendered_public_index_recognized'
                        else:
                            stats['browser_render_status'] = 'rendered_index_unverified'
                    elif rendered:
                        stats['browser_render_status'] = 'rendered_access_page'
                        pause_direct(key, stats, 'access_page_detected')
                        stats['coverage_gaps'].append('source_access_blocked')
                        continue
            if key == 'ceh' and stats.get('browser_render_status') == 'rendered_public_index_recognized':
                first_observation = index_observations(key, html)
                current = html
                stats['rendered_pages'] = 1
                # Four bounded pages cover the observed 63 active listings if
                # the index continues to expose 20 per page. Never synthesize a
                # next URL or assume coverage when a link/render fails.
                for page_number in range(2, 5):
                    if len(find_links(html, base, path_pattern)) >= (first_observation['declared_active_count'] or 1):
                        break
                    next_url = next_ceh_page(current, base, page_number)
                    if not next_url:
                        stats['pagination_stop_reason'] = 'next_link_unrecognized'
                        break
                    if not robots_allowed(next_url, robots_cache):
                        stats['pagination_stop_reason'] = 'robots_denied_or_unavailable'
                        break
                    next_html, next_status = render_public_index(next_url, source_deadline - time.monotonic())
                    if not next_html or structural_index_diagnostics(next_html)['explicit_access_title']:
                        stats['pagination_stop_reason'] = next_status if not next_html else 'access_page_detected'
                        if next_html:
                            pause_direct(key, stats, 'access_page_detected')
                            stats['coverage_gaps'].append('source_access_blocked')
                        break
                    observation = index_observations(key, next_html)
                    if (observation['dynamic_index_placeholder']
                            or observation['declared_active_count'] != first_observation['declared_active_count']
                            or not find_links(next_html, base, path_pattern)):
                        stats['pagination_stop_reason'] = 'next_page_unverified'
                        break
                    current = next_html
                    html += ' '+current
                    stats['rendered_pages'] += 1
            urls = find_links(html, base, path_pattern)
            stats['links_found'] = len(urls)
            stats['index_evidence_sha256'] = hashlib.sha256(html.encode('utf-8')).hexdigest()
            stats['index_observed_utc'] = dt.datetime.now(dt.timezone.utc).isoformat()
            stats.update(index_observations(key, html))
            diagnostics = structural_index_diagnostics(html)
            stats['index_structure'] = diagnostics
            if diagnostics['explicit_access_title']:
                stats['index_state'] = 'access_page_detected'
                pause_direct(key, stats, 'access_page_detected')
                stats['errors'] += 1
                stats['coverage_gaps'].append('source_access_blocked')
                errors.append({'source': key, 'error': 'Access page title detected; no further requests'})
                continue
            stats['index_state'] = 'links_recognized' if urls else 'unknown_format'
            if key == 'tomsk_subcontract':
                table = tomsk_catalog_rows(html, now)
                if table is not None:
                    stats['catalog_format_recognized'] = True
                    stats['index_state'] = ('catalog_rows_recognized' if table['rows'] else
                                            'catalog_empty_hint' if not table['invalid_rows'] and diagnostics['empty_catalog_hint']
                                            else 'catalog_rows_unverified')
                    stats['catalog_rows_observed'] = len(table['rows'])
                    stats['catalog_invalid_rows'] = table['invalid_rows']
                    stats['catalog_profile_hints'] = sum(row['profile_hint'] for row in table['rows'])
                    stats['catalog_restricted_hints'] = sum(row['restricted_hint'] for row in table['rows'])
                    for row in table['rows']:
                        identity = str(row['catalog_year']) + ':' + row['catalog_row_id']
                        catalog_seen.add(identity)
                        previous = catalog_history.get(identity, {})
                        catalog_history[identity] = {**row, 'url': base,
                            'first_seen_utc': previous.get('first_seen_utc') or utc_epoch(scan_epoch),
                            'card_checked_utc': utc_epoch(scan_epoch)}
                    if table['invalid_rows'] or not table['rows']:
                        stats['coverage_gaps'].append('catalog_rows_unverified')
                    stats['coverage_gaps'].append('catalog_buyer_deadline_unverified')
                    # No synthetic per-row URL and no automatic commercial qualification.
                    continue
            if stats.get('dynamic_index_placeholder'):
                stats['coverage_gaps'].append('dynamic_index_unverified')
            if key == 'ceh' and stats.get('declared_active_count') is not None:
                if stats['declared_active_count'] > len(urls):
                    stats['coverage_gaps'].append('rendered_pagination_unverified')
                elif stats.get('browser_render_status') == 'rendered_public_index_recognized':
                    # A URL count does not prove that each link is among the declared active orders.
                    stats['coverage_gaps'].append('rendered_active_status_not_crosschecked')
            if not urls:
                stats['errors'] += 1
                stats['coverage_gaps'].append('unknown_index_format')
                errors.append({'source': key, 'error': 'No recognized order links; coverage unverified'})
            else:
                next_baselines.add(key)
            index_meta = detal_index_metadata(html, urls, now) if key == 'detalexpress' else {}
            if key == 'detalexpress':
                stats['index_publication_dates_recognized'] = len(index_meta)
            identities = {canonical_url(url) for url, _ in urls}
            index_card_ids[key] = identities
            first_observed = identities - known - observed
            if urls and key in baselines:
                stats['first_observed_urls'] = len(first_observed)
            for identity in identities - known - observed:
                first_seen[identity] = scan_epoch
            observed.update(identities)
            # Карточка из очереди может исчезнуть из индекса до успешной оценки.
            base_parts = urllib.parse.urlsplit(base)
            listed = dict(urls)
            for identity, (source, _, _, _) in pending.items():
                path = urllib.parse.urlsplit(identity).path
                if source == key and re.fullmatch(path_pattern, path, flags=re.I):
                    url = base_parts._replace(path=path, query='', fragment='').geturl()
                    if canonical_url(url) == identity:
                        listed.setdefault(url, '')
            due = []
            for url, title in listed.items():
                identity = canonical_url(url)
                listed_ids.add(identity)
                previous = history.get(identity, {})
                index_record = index_meta.get(identity)
                old_record = detal_deferred.get(identity)
                if (index_record and (now - dt.date.fromisoformat(index_record['publication_date'])).days > DETAL_ARCHIVE_DAYS
                        and not previous.get('eligible') and previous.get('commercial_decision') != 'manual_review'
                        and not any(date > now.isoformat() for date in previous.get('deadline_dates', []))
                        and (old_record is None or old_record.get('index_block_sha256') == index_record['index_block_sha256'])):
                    detal_deferred[identity] = {**index_record, 'index_observed_utc': stats['index_observed_utc'],
                                                'reason': 'old_publication_live_status_unverified'}
                    pending.pop(identity, None)
                    deferred_this_run.add(identity)
                    continue
                if index_record and old_record is not None:
                    # Changed historical card must return to detail work; preserve
                    # the original marker until successfully fetched.
                    pending.setdefault(identity, [key, 0, None, False])
                if identity in attempted_in_run:
                    if identity in pending:
                        stats['detail_errors'] += 1
                        stats['errors'] += 1
                    continue
                if not previous and identity not in pending:
                    title_lower = title.lower()
                    pending[identity] = [
                        key, sum(word in title_lower for word in PROFILE_WORDS), None,
                        key in baselines and identity in first_observed,
                    ]
                title_digest = hashlib.sha256(title.encode('utf-8')).hexdigest()
                recheck_seconds = (REJECTION_RECHECK_SECONDS
                                   if previous.get('commercial_decision') == 'not_accepted'
                                   else CARD_FRESH_SECONDS)
                if (identity not in pending and previous.get('card_policy_revision') == policy_revision(identity)
                        and previous.get('title_sha256') == title_digest
                        and 0 <= scan_epoch - previous['checked_at'] < recheck_seconds
                        and not (previous['eligible'] and
                                 any(date <= now.isoformat() for date in previous['deadline_dates']))):
                    stats['skipped_recent'] += 1
                    skipped_recent += 1
                    continue
                queued = pending.setdefault(identity, [key, 0, previous.get('checked_at'), False])
                attempted_at = queued[2]
                priority = queued[1] if attempted_at is None else 0
                age = float('-inf') if attempted_at is None else attempted_at
                due.append((url, title, title_digest, priority, age))
            pending_order = {identity: position for position, identity in enumerate(pending)}

            def rotation_order(item):
                return item[4], pending_order.get(canonical_url(item[0]), -1)

            stats['due_links'] = len(due)
            # Свежие профильные карточки идут первыми. Одно место получает
            # самая давняя попытка из остатка, даже при постоянном притоке.
            due.sort(key=lambda item: (-item[3], rotation_order(item)))
            # Use unused time within the existing source budget for a large backlog.
            # Keep pacing, source/time limits, and the oldest-card rotation slot.
            limit = LARGE_QUEUE_DETAIL_BATCH if len(due) >= LARGE_QUEUE_THRESHOLD else NORMAL_DETAIL_BATCH
            batch = due[:limit - 1]
            if len(due) > limit - 1:
                oldest = min(due[limit - 1:], key=rotation_order)
                batch.insert(min(15, len(batch)), oldest)
            for url, title, title_digest, _, _ in batch:
                if time.monotonic() >= source_deadline:
                    break
                identity = canonical_url(url)
                attempted_in_run.add(identity)
                queued = pending[identity]
                queued[0] = key
                queued[2] = scan_epoch
                if not robots_allowed(url, robots_cache):
                    stats['errors'] += 1
                    stats['detail_errors'] += 1
                    errors.append({'source': key, 'url': url, 'error': 'robots.txt: detail prohibited or unavailable'})
                    continue
                checked += 1
                stats['checked'] += 1
                try:
                    result = rfq_details(url, get(url), now, title)
                    successful_details += 1
                    format_gap = bool(result['technical_reasons'])
                    previous = history.get(identity)
                    result['details_changed'] = bool(previous and previous['details_sha256'] != result['details_sha256'])
                    result['reactivated'] = bool(previous and not previous['eligible'] and result['eligible_preliminary'])
                    if result['details_changed'] or result['reactivated']:
                        changes.append({field: result[field] for field in (
                            'url', 'details_changed', 'reactivated', 'eligible_preliminary',
                        )})
                    history[identity] = {
                        'checked_at': scan_epoch, 'title_sha256': title_digest,
                        'card_policy_revision': policy_revision(identity),
                        'publication_date': result['publication_date'],
                        'eligible': result['eligible_preliminary'],
                        'evidence_sha256': result['evidence_sha256'],
                        'details_sha256': result['details_sha256'],
                        'deadline_dates': result['deadline_dates'],
                        'format_gap': format_gap, 'review_reasons': result['technical_reasons'],
                        'commercial_decision': result['commercial_decision'],
                        'commercial_reasons': result['commercial_reasons'],
                        'status': result['status'],
                        # Приоритет только для ручной проверки, не допуск к сделке.
                        'profile_review_priority': result['relevance'] + 2 * bool(
                            {'title_profile_hint', 'attachment_profile_hint'} & set(result['rejection_reasons'])),
                    }
                    pending.pop(identity, None)
                    detal_deferred.pop(identity, None)
                    if result['eligible_preliminary']:
                        result['new_since_previous_run'] = queued[3]
                        result['first_seen_utc'] = utc_epoch(first_seen.get(identity))
                        results.append({field: result[field] for field in (
                            'url', 'relevance', 'deadline_dates', 'publication_date', 'first_seen_utc',
                            'observed_utc', 'source_card_format', 'new_since_previous_run',
                            'eligible_preliminary', 'buyer_and_live_need_confirmed', 'details_changed',
                            'reactivated', 'evidence_sha256', 'status',
                        )})
                    else:
                        rejected += 1
                        stats['rejected'] += 1
                        rejection_counts.update(result['rejection_reasons'])
                except Exception as exc:
                    stats['errors'] += 1
                    stats['detail_errors'] += 1
                    errors.append({'source': key, 'url': url, 'error': safe_error_reason(exc)})
                    if isinstance(exc, urllib.error.HTTPError) and exc.code in (403, 429):
                        stats['coverage_gaps'].append('source_access_blocked')
                        pause_direct(key, stats, 'detail_access_blocked')
                        break  # Respect denial/rate limit; leave the pending queue intact.
                time.sleep(1.2)
        except Exception as exc:
            stats['errors'] += 1
            if isinstance(exc, urllib.error.HTTPError) and exc.code in (403, 429):
                stats['index_state'] = 'http_access_denied' if exc.code == 403 else 'http_rate_limited'
                stats['coverage_gaps'].append('source_access_blocked')
            elif stats['index_state'] == 'not_checked':
                stats['index_state'] = 'index_fetch_failed'
            if stats['index_state'] in DIRECT_PAUSE_SECONDS:
                pause_direct(key, stats, stats['index_state'])
            if not stats['coverage_gaps']:
                stats['coverage_gaps'].append('source_unavailable' if not stats['index_opened'] else 'unknown_index_format')
            errors.append({'source': key, 'error': safe_error_reason(exc)})
    for key, stats in source_stats.items():
        listed_ids = source_card_ids[key]
        unresolved = listed_ids.intersection(pending)
        if key == 'detalexpress':
            stats['deferred_old_index_count'] = len(deferred_this_run)
            if deferred_this_run:
                stats['coverage_gaps'].append('historical_publication_live_status_unverified')
        stats['remaining_queue'] = (len(unresolved - attempted_in_run)
                                    if stats['index_opened'] and stats['links_found'] else None)
        stats['pending_retries'] = len(unresolved & attempted_in_run)
        stats['known_pending_cards'] = sum(entry[0] == key for entry in pending.values())
        index_epoch = index_epochs.get(key)
        stats['last_index_check_utc'] = utc_epoch(index_epoch)
        stats['index_age_seconds'] = max(0, scan_epoch - index_epoch) if index_epoch is not None else None
        current_cards = [history[url] for url in index_card_ids.get(key, ())
                         if url in history and history[url].get('card_policy_revision') == policy_revision(url)]
        stats['unknown_details'] = (sum(row['format_gap'] for row in current_cards)
                                    if stats['index_opened'] and stats['links_found'] else None)
        stats['fresh_card_checks'] = (sum(0 <= scan_epoch - row['checked_at'] < CARD_FRESH_SECONDS
                                          for row in current_cards)
                                      if stats['index_opened'] and stats['links_found'] else None)
        stats['oldest_card_age_seconds'] = (max(scan_epoch - row['checked_at'] for row in current_cards)
                                           if current_cards else None)
        stats['cached_commercial_rejections'] = (sum(
            scan_epoch - row['checked_at'] >= CARD_FRESH_SECONDS and not row['format_gap']
            and row.get('commercial_decision') == 'not_accepted' for row in current_cards)
            if stats['index_opened'] and stats['links_found'] else None)
        for field, reason in (('remaining_queue', 'queue_remaining'), ('detail_errors', 'detail_error'),
                              ('unknown_details', 'unknown_detail_format')):
            if stats[field]:
                stats['coverage_gaps'].append(reason)
        if (not stats['coverage_gaps'] and current_cards
                and stats['fresh_card_checks'] == stats['links_found']):
            coverage_epochs[key] = min(row['checked_at'] for row in current_cards)
        last_coverage = coverage_epochs.get(key)
        stats['last_successful_coverage_utc'] = utc_epoch(last_coverage)
        stats['coverage_age_seconds'] = max(0, scan_epoch - last_coverage) if last_coverage is not None else None
        stats['coverage_within_two_hours'] = (
            stats['coverage_age_seconds'] < CARD_FRESH_SECONDS if last_coverage is not None else None)
        if stats['fresh_card_checks'] is not None and any(
                not 0 <= scan_epoch - row['checked_at'] < CARD_FRESH_SECONDS for row in current_cards):
            stats['coverage_gaps'].append('coverage_older_than_two_hours')
        if not stats['coverage_gaps']:
            stats['coverage'] = 'Индекс и доступная очередь проверены'
        else:
            stats['coverage'] = 'Н/Д — неполная проверка'
    results.sort(key=lambda x:(x.get('new_since_previous_run', False), x['relevance']), reverse=True)
    complete = bool(source_stats) and all(not stats['coverage_gaps'] for stats in source_stats.values())
    # Operational direct scanning and actual coverage are distinct. Mirrors are
    # one group even if independent entry URLs have different current statuses.
    groups = {}
    for key, base, _ in SOURCES:
        group = urllib.parse.urlparse(canonical_url(base)).hostname
        groups.setdefault(group, []).append(source_stats[key])
    active_groups = [group for group, members in groups.items()
                     if any(not m['direct_paused'] for m in members)]
    paused_groups = [group for group in groups if group not in active_groups]
    active_complete = bool(active_groups) and all(
        any(not m['direct_paused'] and not m['coverage_gaps'] for m in groups[group])
        for group in active_groups)
    direct_scope = {'configured_groups': len(groups), 'active_groups': len(active_groups),
                    'paused_groups': len(paused_groups), 'paused_domains': paused_groups,
                    'active_coverage_complete': active_complete,
                    'active_covered_groups': sum(any(not m['direct_paused'] and not m['coverage_gaps']
                                                     for m in groups[group]) for group in active_groups),
                    'all_configured_coverage_complete': complete}
    new_signals = sum(row['new_since_previous_run'] for row in results)
    review_queue = [
        {'url': url, 'reasons': sorted(set(row['review_reasons']) & FORMAT_GAPS),
         'evidence_sha256': row['evidence_sha256'],
         'first_seen_utc': utc_epoch(first_seen.get(url)), 'publication_date': row.get('publication_date'),
         'card_checked_utc': utc_epoch(row['checked_at']),
         'profile_review_priority': row.get('profile_review_priority', 0),
         'commercial_reasons': row.get('commercial_reasons', []),
         'status': 'Н/Д — требуется проверка формата или срока'}
        for url, row in sorted(history.items()) if set(row['review_reasons']) & FORMAT_GAPS
    ]
    for identity, row in catalog_history.items():
        if not isinstance(row, dict) or not row.get('profile_hint') or row.get('restricted_hint'):
            continue
        fields = ('url', 'catalog_row_id', 'catalog_year', 'catalog_update_date',
                  'evidence_sha256', 'first_seen_utc', 'card_checked_utc')
        review_queue.append({field: row.get(field) for field in fields} | {'reasons': ['catalog_buyer_deadline_unverified'],
            'publication_date': None, 'profile_review_priority': 3,
            'commercial_reasons': ['buyer_identity_unverified', 'civil_end_use_unverified', 'live_demand_unverified'],
            'catalog_seen_this_run': identity in catalog_seen,
            'status': 'НЕ ПРИНЯТА — каталог, нужны покупатель, срок и ТЗ'})
    # Hard commercial rejections no longer occupy the active review queue.
    # Evidence remains in the report artifact and persistent history for deduplication.
    archived_review_queue = [row for row in review_queue if set(row['commercial_reasons']) & HARD_REJECTIONS or row['url'] in detal_deferred]
    review_queue = [row for row in review_queue if not (set(row['commercial_reasons']) & HARD_REJECTIONS) and row['url'] not in detal_deferred]
    # Recheck paused domains via independent fallback; do not make a blocked
    # source's historic undecided cards part of the immediate active queue.
    paused_hosts = {urllib.parse.urlsplit(canonical_url(base)).hostname
                    for key, base, _ in SOURCES if source_stats[key]['direct_paused']}
    paused_review_queue = [row for row in review_queue
                           if urllib.parse.urlsplit(canonical_url(row['url'])).hostname in paused_hosts]
    review_queue = [row for row in review_queue
                    if urllib.parse.urlsplit(canonical_url(row['url'])).hostname not in paused_hosts]
    review_queue.sort(key=lambda row: (row['profile_review_priority'], row['first_seen_utc'] or ''), reverse=True)
    subject_review_queue = [
        {'url': url, 'reasons': row['commercial_reasons'], 'evidence_sha256': row['evidence_sha256'],
         'card_checked_utc': utc_epoch(row['checked_at']), 'retry_pending': url in pending,
         'deadline_dates': row['deadline_dates'], 'status': row['status']}
        for url, row in sorted(history.items())
        if row.get('commercial_decision') == 'manual_review'
        and (not row['deadline_dates'] or min(row['deadline_dates']) > now.isoformat())
    ]
    qualification_queue = [
        {'url': url, 'deadline_dates': row['deadline_dates'], 'evidence_sha256': row['evidence_sha256'],
         'card_checked_utc': utc_epoch(row['checked_at']), 'retry_pending': url in pending}
        for url, row in sorted(history.items())
        if row['eligible'] and row.get('card_policy_revision') == policy_revision(url)
        and row['deadline_dates'] and min(row['deadline_dates']) > now.isoformat()
    ]
    report = {'time_utc': dt.datetime.now(dt.timezone.utc).isoformat(), 'mode': 'public-read-only',
              'sources_configured': len(SOURCES), 'indexes_opened': indexes_opened, 'detail_pages_checked': checked,
              'new_preliminary_signals': new_signals if new_signals or (
                  complete and next_baselines <= baselines) else None,
              'history_status': history_status,
              'confirmed_qualified_orders': 0, 'messages_sent': 0,
              'successful_details': successful_details, 'rejected_details': rejected,
              'scan_healthy': complete, 'coverage_complete': complete, 'direct_scope': direct_scope,
              'skipped_recent': skipped_recent, 'rejection_counts': dict(rejection_counts),
              'source_stats': source_stats,
              'items': results, 'errors': errors, 'changed_cards': changes,
              'deferred_old_index_count': len(deferred_this_run),
              'deferred_old_index_archive': detal_deferred,
              'paused_review_queue': paused_review_queue,
              'paused_review_count': len(paused_review_queue),
              'manual_review_queue': review_queue, 'manual_review_count': len(review_queue),
              'manual_review_blocked_count': len(archived_review_queue),
              'archived_review_count': len(archived_review_queue),
              'archived_review_queue': archived_review_queue,
              'subject_review_queue': subject_review_queue,
              'subject_review_count': len(subject_review_queue),
              'qualification_queue': qualification_queue,
              'qualification_requires': ['первоисточник', 'срок', 'гражданское назначение', 'заказчик',
                                         'ТЗ', 'законный письменный канал', 'возможность коммерческой защиты'],
              'external_search_routes': [
                  {'domain': domain, 'index': url, 'queries': list(FALLBACK_QUERIES),
                   'verification_performed': False, 'status': 'Требуется независимый адресный поиск'}
                  for domain, url in EXTERNAL_SEARCH_ROUTES],
              'fallback_required': [
                  {'source': key, 'index': base, 'domain': urllib.parse.urlparse(base).hostname,
                   'reasons': source_stats[key]['coverage_gaps'],
                   'queries': list(FALLBACK_QUERIES),
                   'verification_performed': False,
                   'status': 'Н/Д — требуется адресная проверка разрешённым способом'}
                  for key, base, _ in SOURCES if source_stats[key]['coverage_gaps']
              ]}
    metadata.update(coverage_epochs=coverage_epochs, index_epochs=index_epochs, first_seen=first_seen,
                    catalog_history=catalog_history, direct_pauses=direct_pauses, detal_deferred=detal_deferred)
    state = make_state(known | observed, history, baselines | next_baselines, pending, metadata)
    write_atomic(STATE, {**state, 'unpublished_report': report})
    return publish_report(report, state)


def utc_epoch(value):
    return dt.datetime.fromtimestamp(value, dt.timezone.utc).isoformat() if value is not None else None


def make_state(known, history, baselines, pending, metadata):
    return {'seen_urls': sorted(known), 'checked_urls': history, 'parser_revision': 5,
            'source_baselines': sorted(baselines), 'pending_urls': pending, **metadata}


def publish_report(report, state):
    write_atomic(OUTPUT, report)
    print(json.dumps({'configured': report['sources_configured'], 'indexes_opened': report['indexes_opened'],
                      'details': report['detail_pages_checked'], 'preliminary': report['new_preliminary_signals'],
                      'qualified': 0, 'errors': len(report['errors'])}, ensure_ascii=False))
    # Machine-readable fallback for read-only consumers without ZIP extraction.
    # Do not log page extracts, contact details, credentials, or nonpublic data.
    log_report = {k: report[k] for k in (
        'time_utc', 'sources_configured', 'indexes_opened',
        'detail_pages_checked', 'successful_details', 'rejected_details',
        'new_preliminary_signals', 'confirmed_qualified_orders',
        'messages_sent', 'scan_healthy', 'coverage_complete', 'skipped_recent', 'rejection_counts', 'source_stats',
        'history_status')}
    if 'direct_scope' in report:
        log_report['direct_scope'] = report['direct_scope']
    if report.get('replayed_report'):
        log_report['replayed_report'] = True
    log_report['items'] = [{k: row.get(k) for k in (
        'url', 'relevance', 'deadline_dates', 'new_since_previous_run',
        'eligible_preliminary', 'buyer_and_live_need_confirmed', 'details_changed', 'reactivated',
        'publication_date', 'first_seen_utc', 'observed_utc', 'source_card_format')} for row in report['items']]
    log_report['deferred_old_index_count'] = report.get('deferred_old_index_count', 0)
    log_report['manual_review_count'] = report['manual_review_count']
    log_report['manual_review_blocked_count'] = report.get('manual_review_blocked_count')
    log_report['archived_review_count'] = report.get('archived_review_count', 0)
    log_report['manual_review_queue'] = report['manual_review_queue']
    log_report['paused_review_queue'] = report.get('paused_review_queue', [])
    log_report['paused_review_count'] = report.get('paused_review_count', 0)
    log_report['subject_review_queue'] = report.get('subject_review_queue', [])
    log_report['subject_review_count'] = report.get('subject_review_count', 0)
    log_report['qualification_queue'] = report['qualification_queue']
    log_report['qualification_requires'] = report['qualification_requires']
    log_report['changed_cards'] = report['changed_cards']
    log_report['fallback_required'] = report['fallback_required']
    log_report['external_search_routes'] = report.get('external_search_routes', [])
    log_report['errors'] = [{'source': e['source'], 'error': e['error']} for e in report['errors']]
    # Компактный индекс и независимые порции очередей: клиент читает сначала
    # маршруты резерва и счётчики, затем только необходимые порции.
    # Полный отчёт V1 и файл отчёта сохраняются без потери данных.
    queues = ('items', 'manual_review_queue', 'subject_review_queue',
              'qualification_queue', 'changed_cards', 'paused_review_queue')
    batch_size = 10
    compact = {key: value for key, value in log_report.items() if key not in queues}
    compact['queue_manifest'] = {
        key: {'count': len(log_report[key]),
              'batches': (len(log_report[key]) + batch_size - 1) // batch_size}
        for key in queues
    }
    print('AMAPS_REPORT_INDEX_V1 ' + json.dumps(compact, ensure_ascii=False, separators=(',', ':')), flush=True)
    for key in queues:
        for offset in range(0, len(log_report[key]), batch_size):
            batch = {'queue': key, 'number': offset // batch_size + 1,
                     'rows': log_report[key][offset:offset + batch_size]}
            print('AMAPS_REPORT_BATCH_V1 ' + json.dumps(batch, ensure_ascii=False, separators=(',', ':')), flush=True)
    print('AMAPS_REPORT_V1 ' + json.dumps(log_report, ensure_ascii=False, separators=(',', ':')), flush=True)
    if os.getenv('GITHUB_STEP_SUMMARY'):
        with open(os.environ['GITHUB_STEP_SUMMARY'], 'a', encoding='utf-8') as s:
            s.write('## АМАПС — поиск открытого прямого спроса\n\n')
            new_display = report['new_preliminary_signals']
            if new_display is None:
                new_display = 'Н/Д'
            if report.get('replayed_report'):
                s.write(f"Восстановлен отчёт цикла {report['time_utc']}.\n\n")
            s.write(f"Открыто индексов: {report['indexes_opened']} из {report['sources_configured']}. "
                    f"Попыток загрузки карточек: {report['detail_pages_checked']}. "
                    f"Новых предварительных сигналов: {new_display}. ")
            scope = report.get('direct_scope')
            if scope:
                s.write(f"Прямой пул: {scope['active_groups']} независимых источников; "
                        f"на паузе: {scope['paused_groups']}; подтверждённое полное покрытие активного пула: "
                        f"{scope['active_covered_groups']} из {scope['active_groups']}. "
                        "Пауза не означает отсутствие спроса; резервная проверка обязательна.\n\n")
            s.write('Квалифицированных заказов без ручной проверки: **0**. Сообщений не отправлялось.\n\n')
            s.write('Вложение amaps-public-monitor содержит проверенные URL и причины ошибок.\n')
            for row in report['items'][:8]:
                s.write('- ' + row['url'] + '\n')
    write_atomic(STATE, state)
    return 0 if report['scan_healthy'] else 2

def self_test():
    now = dt.date(2026, 11, 25)
    base = '<p>Описание заказа</p><p>Требуется изготовление корпуса Д16Т</p><p>Контакты заказчика</p><p>Окончание приема заявок: 30.11.2026</p>'
    url = 'https://example.org/orders/1'
    assert rfq_details(url, base, now)['eligible_preliminary']
    assert rfq_details(url, base.replace('Окончание приема заявок:', 'Сбор КП по:'), now)['eligible_preliminary']
    assert not rfq_details(url, base.replace('Окончание приема заявок:', 'Сбор КП по:').replace('30.11.2026', '20.11.2026'), now)['eligible_preliminary']
    assert 'deadline_expired' in rfq_details(url, base.replace('30.11.2026', '20.11.2026'), now)['rejection_reasons']
    assert 'contact_hidden' in rfq_details(url, base + ' контакты заказчика скрыты', now)['rejection_reasons']
    assert 'order_scope_unrecognized' in rfq_details(url, base.replace('Описание заказа', 'Меню'), now)['rejection_reasons']
    assert 'material_or_edm_missing' in rfq_details(url, base.replace('Д16Т', 'пластик'), now)['rejection_reasons']
    assert not rfq_details(url, base + ' закупка завершена', now)['eligible_preliminary']
    metal_url = 'https://metalloobrabotchiki.ru/orders/18356'
    metal_base = '<p>Заказ №18356</p>' + base
    assert rfq_details(metal_url, metal_base, now)['eligible_preliminary']
    assert not rfq_details(metal_url, metal_base + '<p>Закрыт</p>', now)['eligible_preliminary']
    mixed = metal_base + '<p>Заказ №18389</p><p>Сбор КП по: 11.12.2026</p>'
    assert 'ambiguous_order_page' in rfq_details(metal_url, mixed, now)['rejection_reasons']
    assert not rfq_details(metal_url, mixed, now)['eligible_preliminary']
    assert not rfq_details(metal_url, base, now)['eligible_preliminary']
    assert not rfq_details(url, base + '<p>Сбор КП по: 11.12.2026</p>', now)['eligible_preliminary']
    assert not rfq_details(url, base.replace('30.11.2026', '25.11.2026'), now)['eligible_preliminary']
    assert not rfq_details(url, base.replace('Требуется', 'Предлагаем услуги. Требуется'), now)['eligible_preliminary']
    assert not rfq_details(url, base.replace('корпуса', 'корпуса военного назначения'), now)['eligible_preliminary']
    assert rfq_details(url, base + '<a href="/drawing.pdf">КД</a>', now)['document_links'] == ['https://example.org/drawing.pdf']
    assert not rfq_details(url, base + '<a href="https://other.example/drawing.pdf">КД</a>', now)['document_links']
    assert len(rfq_details(url, base, now)['evidence_sha256']) == 64
    print('AMAPS_SELFTEST_OK 20', flush=True)

if __name__ == '__main__':
    self_test()
    if '--self-test' not in sys.argv:
        sys.exit(run())
