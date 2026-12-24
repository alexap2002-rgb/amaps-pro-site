#!/usr/bin/env python3
"""Read-only public buyer-site pilot. No mail, CRM, secrets or commercial admission."""
import argparse
import datetime as dt
import hashlib
import json
import re
import sys
import urllib.error
import urllib.parse
import urllib.request
import urllib.robotparser
from html.parser import HTMLParser
from pathlib import Path
from unittest import TestCase, main as unittest_main

SOURCES = (
    ("agma", "https://agma.tech/contacts/"),
    ("edaspack", "https://edaspack.ru/contacts"),
    ("ryazan-cold", "https://terem-holod.ru/kontakty/"),
    ("betar", "https://www.betar.ru/"),
    ("machunit", "https://machunit.com/services/"),
    ("ekan", "https://ekan.spb.ru/predstavitelstvo-v-rossii/"),
    ("loip", "https://loip.ru/proizvodstvo/"),
    ("econix", "https://econix.com/"),
    ("megalit", "https://www.megalit23.ru/"),
    ("labconcept", "https://labconcept.ru/about/"),
)
UA = "AMAPS-DirectDemandMonitor/1.0"
PROC = re.compile(r"закуп|снабжен|поставщикам|тендер|коопераци|procurement|supplier|tender|zakup", re.I)
NEWS = re.compile(r"новост|news|модернизац|производств|production", re.I)
NEED = re.compile(r"требуется|закупаем|приглашаем поставщиков|запрос цен|запрос предложений|при[её]м предложений|закупка деталей", re.I)
PROFILE = re.compile(r"алюмини|Д16Т|АМг\d*|АД31|электроэроз|проволочн\w* ЭДМ", re.I)
DEADLINE = re.compile(r"(?:срок (?:подачи|при[её]ма)|окончание при[её]ма|подать до|предложения до).{0,80}(?:\d{1,2}\.\d{1,2}\.\d{4}|\d{4}-\d{2}-\d{2})", re.I)
SENSITIVE = re.compile(r"\b(?:ВПК|военн\w*|оборонн\w*|боев\w*|ракет\w*|оружи\w*|двойн\w* назначени\w*)\b", re.I)
CLOSED = re.compile(r"закупка завершена|при[её]м предложений заверш[её]н|закупка отменена|торги завершены", re.I)
OUT = Path("automation/direct-report.json")
STATE = Path("automation/direct-state.json")

def utc():
    return dt.datetime.now(dt.timezone.utc).isoformat()

def digest(text):
    return hashlib.sha256(text.encode("utf-8")).hexdigest()

def origin(url):
    p = urllib.parse.urlsplit(url)
    return (p.hostname or "").removeprefix("www.")

def safe_url(base, href):
    try:
        p = urllib.parse.urlsplit(urllib.parse.urljoin(base, href))
        if p.scheme != "https" or origin(base) != origin(p.geturl()) or p.username or p.password or p.port not in (None, 443):
            return None
        if re.search(r"\.(?:pdf|zip|rar|docx?|xlsx?|dwg|dxf|jpg|png)$", p.path, re.I):
            return None
        if re.search(r"/(?:login|auth|cart|checkout|personal)(?:/|$)", p.path, re.I):
            return None
        return p._replace(fragment="", query="").geturl()
    except ValueError:
        return None

class Page(HTMLParser):
    def __init__(self):
        super().__init__(convert_charrefs=True)
        self.skip = 0
        self.text = []
        self.links = []
        self.link = None
    def handle_starttag(self, tag, attrs):
        if tag in ("script", "style", "noscript", "footer"):
            self.skip += 1
        if self.skip == 0 and tag == "a":
            self.link = [dict(attrs).get("href", ""), ""]
    def handle_data(self, data):
        if not self.skip:
            self.text.append(data)
            if self.link is not None:
                self.link[1] += " " + data
    def handle_endtag(self, tag):
        if tag in ("script", "style", "noscript", "footer"):
            self.skip = max(0, self.skip - 1)
        if tag == "a" and self.link is not None:
            self.links.append(self.link)
            self.link = None
    def normalized(self):
        return " ".join(" ".join(self.text).split())

def route_links(base, page):
    found = {}
    for href, label in page.links:
        url = safe_url(base, href)
        if not url or url.rstrip("/") == base.rstrip("/"):
            continue
        key = label + " " + urllib.parse.urlsplit(url).path
        if PROC.search(key):
            found[url] = 2
        elif NEWS.search(key):
            found.setdefault(url, 1)
    return sorted(found, key=lambda x: (-found[x], x))

def classify(text):
    if SENSITIVE.search(text):
        return "исключено: назначение требует проверки"
    if CLOSED.search(text):
        return "исключено: закрытая процедура"
    if NEED.search(text) and PROFILE.search(text) and DEADLINE.search(text):
        return "сигнал: требуется проверка срока, ТЗ, покупателя и гражданского назначения"
    if NEED.search(text) and PROFILE.search(text):
        return "сигнал: требуется подтвердить свободный спрос и срок"
    return "нет доказанного сигнала в прочитанном тексте"

class NoRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, *args, **kwargs):
        return None

class Fetcher:
    def __init__(self):
        self.robots = {}
        self.opener = urllib.request.build_opener(NoRedirect())
    def raw(self, url, max_bytes=1500000):
        req = urllib.request.Request(url, headers={"User-Agent": UA, "Accept": "text/html,text/plain"})
        with self.opener.open(req, timeout=9) as rsp:
            b = rsp.read(max_bytes + 1)
            if len(b) > max_bytes:
                raise ValueError("страница превышает лимит")
            return b, rsp.headers.get("Content-Type","")
    def allowed(self, url):
        p = urllib.parse.urlsplit(url)
        host = p.scheme + "://" + p.netloc
        if host not in self.robots:
            rp = urllib.robotparser.RobotFileParser()
            try:
                b, typ = self.raw(host + "/robots.txt", 512000)
                if "html" in typ or b.lstrip().startswith(b"<"):
                    raise ValueError("неверный robots.txt")
                rp.parse(b.decode("utf-8-sig").splitlines())
            except urllib.error.HTTPError as ex:
                if ex.code == 404:
                    rp.parse([])
                else:
                    self.robots[host] = None
                    return False
            except (OSError, ValueError):
                self.robots[host] = None
                return False
            self.robots[host] = rp
        rp = self.robots[host]
        return rp is not None and rp.can_fetch(UA, url)
    def get(self, url):
        if not self.allowed(url):
            raise ValueError("robots.txt запрещает или не подтверждает доступ")
        try:
            b, typ = self.raw(url)
        except urllib.error.HTTPError as ex:
            if ex.code not in (301,302,307,308):
                raise
            target = safe_url(url, ex.headers.get("Location",""))
            if not target or target == url or not self.allowed(target):
                raise ValueError("перенаправление не разрешено")
            b, typ = self.raw(target)
        if "html" not in typ:
            raise ValueError("не HTML")
        enc = re.search(r"charset=([\w-]+)", typ, re.I)
        return b.decode(enc.group(1) if enc else "utf-8", errors="replace")

def check_source(key, seed, fetch, previous, current):
    out = {"source":key,"seed":seed,"attempt_utc":utc(),"checks":[],"fallback_required":True,
           "confirmed_orders":0,"new_signals":None,"coverage":"Н/Д"}
    queue = [seed]
    signal_count, changed, successes = 0, 0, 0
    visited = set()
    while queue and len(visited)<3:
        url = queue.pop(0)
        if url in visited:
            continue
        visited.add(url)
        row = {"kind":"исходная страница" if url==seed else "официальный раздел","checked_utc":utc()}
        # Public repository: no deal URL, text, contact, documents, or private data in artifacts.
        route_id = digest(url)
        row["route_sha256"] = route_id
        try:
            h = fetch(url)
            page = Page()
            page.feed(h)
            text = page.normalized()
            if len(text)<120 or text.count("\ufffd")>10 or re.search(r"captcha|access denied|проверка браузера",text[:250],re.I):
                raise ValueError("содержание не распознано")
            sha = digest(text)
            prior = previous.get(route_id, {})
            first = prior.get("first_seen_utc", row["checked_utc"])
            changed_now = bool(prior) and prior.get("sha256") != sha
            decision = classify(text)
            current[route_id] = {"sha256":sha,"first_seen_utc":first,"last_success_utc":row["checked_utc"]}
            row.update(status="прочитано",content_sha256=sha,first_seen_utc=first,changed=changed_now,decision=decision)
            successes += 1
            if decision.startswith("сигнал:"):
                signal_count += 1
                changed += int(not prior or changed_now)
            if url==seed:
                queue.extend(route_links(url,page)[:2])
        except urllib.error.HTTPError as ex:
            row.update(status="Н/Д",error="HTTP "+str(ex.code))
            if ex.code in (403,429):
                out["access_limited"]=True
        except (OSError,ValueError,LookupError) as ex:
            row.update(status="Н/Д",error=str(ex)[:100])
        out["checks"].append(row)
    out.update(pages_read=successes,observed_signals=signal_count,new_or_changed_observed_signals=changed,
               status="прочитано — ограниченная выборка" if successes else "Н/Д — требуется адресный резерв")
    return out

def write(path, obj):
    path.parent.mkdir(parents=True,exist_ok=True)
    tmp=path.with_suffix(".tmp")
    tmp.write_text(json.dumps(obj,ensure_ascii=False,indent=2),encoding="utf-8")
    tmp.replace(path)

def run():
    try:
        prev=json.loads(STATE.read_text(encoding="utf-8"))
        if not isinstance(prev,dict):
            prev={}
        prev={k:v for k,v in prev.items() if isinstance(v,dict)}
    except (OSError,ValueError):
        prev={}
    current=dict(prev)
    fetcher=Fetcher()
    sources=[check_source(key,url,fetcher.get,prev,current) for key,url in SOURCES]
    successes=sum(bool(s["pages_read"]) for s in sources)
    report={"schema":"AMAPS_DIRECT_V1","time_utc":utc(),"configured_sources":len(SOURCES),
        "sources_read":successes,"pages_read":sum(s["pages_read"] for s in sources),
        "coverage_complete":False,"confirmed_qualified_orders":0,"new_confirmed_orders":None,
        "commercial_admission":False,"sources":sources,
        "status":"Н/Д — ни один источник не прочитан" if successes==0 else "ограниченная выборка — требуется проверка первоисточника и адресный резерв"}
    write(STATE,current)
    write(OUT,report)
    print("AMAPS_DIRECT_V1 "+json.dumps({k:v for k,v in report.items() if k!="sources"},ensure_ascii=False),flush=True)
    for s in sources:
        print(s["source"],s["status"],"страниц:",s["pages_read"],"сигналов:",s["observed_signals"],"резерв: обязателен",flush=True)
    return 2 if not successes else 0

class Tests(TestCase):
    def test_domain_and_file(self):
        base="https://example.org/"
        self.assertIsNone(safe_url(base,"https://other.example/zakupki"))
        self.assertIsNone(safe_url(base,"/order.pdf"))
        self.assertIsNone(safe_url(base,"http://example.org/zakupki"))
        self.assertEqual(safe_url(base,"/zakupki?tracking=1#x"),"https://example.org/zakupki")
    def test_rank(self):
        p=Page()
        p.feed('<a href="/news">Новости</a><a href="/zakupki">Закупки</a><a href="/catalog">Каталог</a>')
        self.assertEqual(route_links("https://example.org/",p)[0],"https://example.org/zakupki")
    def test_filter(self):
        self.assertTrue(classify("Требуется корпус Д16Т. Приём предложений до 31.12.2099").startswith("сигнал"))
        self.assertTrue(classify("Требуется корпус Д16Т. Оборонная продукция").startswith("исключено"))
        self.assertFalse(classify("Мы продаём алюминиевые корпуса").startswith("сигнал"))
        self.assertTrue(classify("Закупка отменена. Требуется Д16Т").startswith("исключено"))
    def test_error_not_zero(self):
        def fail(_): raise urllib.error.HTTPError("https://example.org/",429,"limited",{},None)
        r=check_source("test","https://example.org/",fail,{}, {})
        self.assertIsNone(r["new_signals"])
        self.assertTrue(r["fallback_required"])
        self.assertEqual(r["pages_read"],0)
    def test_dedup_and_no_admission(self):
        html="<p>"+("Требуется изготовление корпуса Д16Т. Приём предложений до 31.12.2099. "*4)+"</p>"
        state={}
        first=check_source("test","https://example.org/",lambda _:html,{},state)
        again=check_source("test","https://example.org/",lambda _:html,state,{})
        self.assertEqual(first["new_or_changed_observed_signals"],1)
        self.assertEqual(again["new_or_changed_observed_signals"],0)
        self.assertEqual(again["confirmed_orders"],0)
        self.assertNotIn("Д16Т",json.dumps(first,ensure_ascii=False))

if __name__=="__main__":
    if "--self-test" in sys.argv:
        unittest_main(argv=[sys.argv[0]])
    else:
        sys.exit(run())
