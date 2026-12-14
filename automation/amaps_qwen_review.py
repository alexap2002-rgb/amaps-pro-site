"""Дополнительная проверка стратегии поиска. Не совершает коммерческих действий."""
import argparse
import json
import os
import re
import sys
import urllib.request
from pathlib import Path

COUNTS = (
    "sources_configured", "indexes_opened", "detail_pages_checked",
    "successful_details", "rejected_details", "confirmed_qualified_orders",
    "manual_review_count", "subject_review_count",
)
PROMPT = (
    "Ты независимый аналитик публичного гражданского промышленного спроса. "
    "Задача: улучшить поиск реальных запросов покупателей на изготовление небольших "
    "алюминиевых корпусов, крышек, оснований и электроэрозионные работы. "
    "Три направления: пищевое и упаковочное оборудование, бытовая техника, торговое оборудование. "
    "Только гражданское конечное использование, бесплатные официальные источники, "
    "не предлагай обход ограничений доступа и не ищи исполнителей. "
    "По агрегированным числам оцени пробелы поиска, предложи три конкретные русские "
    "поисковые формулировки и два независимых публичных маршрута, критерий проверки. "
    "Не придумывай действующие заявки, контакты, суммы или ссылки; не выдавай советы за подтверждение. "
    "Ответ до 500 слов по-русски, без персональных данных и указаний на отправку сообщений."
)

def aggregate(report):
    if not isinstance(report, dict):
        raise ValueError("Некорректный отчёт")
    result = {k: report[k] for k in COUNTS
              if type(report.get(k)) is int and report[k] >= 0}
    if "sources_configured" not in result or "detail_pages_checked" not in result:
        raise ValueError("Нет обязательных счётчиков")
    for k in ("coverage_complete", "scan_healthy"):
        if type(report.get(k)) is bool:
            result[k] = report[k]
    return result

def endpoint(base):
    base = base.rstrip("/")
    pattern = (r"https://[a-zA-Z0-9-]+\."
               r"(?:ap-southeast-1|us-east-1|cn-hongkong|ap-northeast-1)"
               r"\.maas\.aliyuncs\.com/compatible-mode/v1")
    if not re.fullmatch(pattern, base):
        raise ValueError("Не разрешённый официальный адрес Model Studio")
    return base + "/chat/completions"

def make_request(base, key, model, summary):
    if not re.fullmatch(r"qwen-[a-z0-9.-]{1,64}", model):
        raise ValueError("Не разрешённое имя модели Qwen")
    data = json.dumps({
        "model": model,
        "messages": [
            {"role": "system", "content": PROMPT},
            {"role": "user", "content": json.dumps(summary, ensure_ascii=False)},
        ],
        "max_tokens": 900,
        "temperature": 0.2,
        "stream": False,
    }, ensure_ascii=False).encode("utf-8")
    return urllib.request.Request(endpoint(base), data=data,
        headers={"Authorization": "Bearer " + key, "Content-Type": "application/json"},
        method="POST")

def self_test():
    sample = {"sources_configured": 8, "detail_pages_checked": 64,
              "confirmed_qualified_orders": 0, "coverage_complete": False,
              "manual_review_queue": [{"customer": "PRIVATE_SENTINEL", "url": "PRIVATE_URL"}],
              "key": "PRIVATE_TOKEN", "scan_healthy": False}
    data = aggregate(sample)
    assert "PRIVATE" not in json.dumps(data)
    assert data["coverage_complete"] is False
    req = make_request("https://test.ap-southeast-1.maas.aliyuncs.com/compatible-mode/v1",
                       "test-only", "qwen-plus", data)
    assert b"PRIVATE" not in req.data and b"test-only" not in req.data
    assert req.full_url.endswith("/chat/completions")
    for bad in ("http://test.ap-southeast-1.maas.aliyuncs.com/compatible-mode/v1",
                "https://example.org/compatible-mode/v1"):
        try:
            endpoint(bad)
        except ValueError:
            pass
        else:
            raise AssertionError("Недопустимый адрес принят")
    print("QWEN_REVIEW_SELFTEST_OK")

def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--self-test", action="store_true")
    parser.add_argument("--report", default="automation/report.json")
    args = parser.parse_args()
    if args.self_test:
        self_test()
        return 0
    if os.environ.get("QWEN_ENABLED") != "true":
        print("QWEN_REVIEW_DISABLED")
        return 0
    key = os.environ.get("QWEN_API_KEY", "")
    base = os.environ.get("QWEN_API_BASE", "")
    model = os.environ.get("QWEN_MODEL", "qwen-plus") or "qwen-plus"
    if not key or not base:
        print("QWEN_REVIEW_NOT_CONFIGURED")
        return 0
    try:
        summary = aggregate(json.loads(Path(args.report).read_text(encoding="utf-8")))
        req = make_request(base, key, model, summary)
        # Не пересылать авторизационный заголовок при перенаправлении.
        class NoRedirect(urllib.request.HTTPRedirectHandler):
            def redirect_request(self, req, fp, code, msg, headers, newurl):
                return None
        with urllib.request.build_opener(NoRedirect()).open(req, timeout=35) as response:
            result = json.loads(response.read(150000).decode("utf-8"))
        answer = result["choices"][0]["message"]["content"]
        if not isinstance(answer, str) or not answer.strip():
            raise ValueError("Ответ модели пуст")
        # Не печатать чужой текст в открытый журнал и не выполнять его команды.
        print("QWEN_REVIEW_RESPONSE_RECEIVED", "chars=" + str(len(answer)))
        # Публичные агрегаты и рекомендации, не коммерческая квалификация.
        Path("automation/qwen-review.txt").write_text(
            "РЕКОМЕНДАЦИИ QWEN — НЕ ПРОВЕРЕННЫЕ ЗАКАЗЫ. Никаких действий без проверки.\n"
            + answer[:12000], encoding="utf-8")
        return 0
    except Exception as exc:
        # Без содержимого ошибки, URL, ключей и ответов провайдера.
        print("QWEN_REVIEW_FAILED", type(exc).__name__)
        return 0

if __name__ == "__main__":
    sys.exit(main())
