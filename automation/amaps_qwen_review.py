"""Ограниченная независимая проверка очереди; не коммерческий допуск."""
import datetime as dt
import json
import os
import sys
import urllib.request
import urllib.error
from decimal import Decimal, InvalidOperation
from pathlib import Path

REPORT = Path("automation/report.json")
OUT = Path("automation/qwen-review.json")
MODEL = "qwen/qwen3.8-flash"
END = dt.date(2026, 12, 21)
CASES = [
    {"n": 1, "открыт": True, "гражданский": True, "контакт": True, "тз": True, "дубль": False},
    {"n": 2, "открыт": False, "гражданский": True, "контакт": True, "тз": True, "дубль": False},
    {"n": 3, "открыт": True, "гражданский": False, "контакт": True, "тз": True, "дубль": False},
    {"n": 4, "открыт": True, "гражданский": True, "контакт": False, "тз": True, "дубль": False},
    {"n": 5, "открыт": True, "гражданский": True, "контакт": True, "тз": False, "дубль": False},
    {"n": 6, "открыт": True, "гражданский": True, "контакт": True, "тз": True, "дубль": True},
]
EXPECTED = ["ручная_проверка", "блок", "блок", "блок", "блок", "блок"]
ROUTES = {"формат_и_срок", "проверка_предмета", "первоисточник_и_контакт", "резервный_поиск"}
def summarize(report):
    # Только количества из фиксированных полей. Строки, адреса, идентификаторы,
    # любые сведения конкретной заявки и данные СРМ не передаются.
    def count(name):
        v=report.get(name)
        return min(len(v),100000) if isinstance(v,list) else None
    source_stats=report.get("source_stats", {})
    groups=list(source_stats.values()) if isinstance(source_stats,dict) else []
    # Fixed aggregate fields only; no URLs, text, deal data, or names.
    def total(field):
        return sum(min(v[field],100000) for v in groups if isinstance(v,dict) and type(v.get(field)) is int and v[field]>=0)
    return {"остаток_очереди":total("remaining_queue"),"старые_публикации":total("deferred_old_index_count"),
            "нераспознанные_карточки":total("unknown_details"),"ошибки_загрузки":total("detail_errors"),
            "отложенные_по_доступу":count("paused_review_queue"),"формат_и_срок":count("manual_review_queue"),
            "предмет":count("subject_review_queue"),
            "квалификация":count("qualification_queue"),
            "резерв":count("fallback_required"),
            "полное_покрытие":report.get("coverage_complete") is True}
def verify_result(value):
    if not isinstance(value,dict) or set(value)!={"решения","приоритет"}:
        return False
    return value["решения"]==EXPECTED and isinstance(value["приоритет"],str) and value["приоритет"] in ROUTES
def write_result(state, **extra):
    data={"статус":state,"модель":MODEL,"дата":dt.datetime.now(dt.timezone.utc).isoformat(),
          "коммерческий_допуск":False,"передача_данных_сделок":False,**extra}
    OUT.write_text(json.dumps(data,ensure_ascii=False,indent=2),encoding="utf-8")
    print("AMAPS_QWEN_REVIEW_V1 "+json.dumps(data,ensure_ascii=False),flush=True)
def stop(reason):
    write_result("не подтверждено", причина=reason)
    return 1
class NoRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self,*args,**kwargs): return None
def run():
    if dt.datetime.now(dt.timezone.utc).date()>=END:
        write_result("пилот завершён")
        return 0
    key=os.environ.get("OPENROUTER_API_KEY","")
    if not key.startswith("sk-or-v1-") or any(c.isspace() for c in key):
        return stop("нет ключа")
    opener=urllib.request.build_opener(NoRedirect())
    def request(path,payload=None):
        req=urllib.request.Request("https://openrouter.ai/api/v1/"+path,
            data=None if payload is None else json.dumps(payload,ensure_ascii=False).encode(),
            headers={"Authorization":"Bearer "+key,"Content-Type":"application/json"},
            method="GET" if payload is None else "POST")
        with opener.open(req,timeout=40) as res:
            return json.loads(res.read(4000000))
    try:
        meta=request("key")["data"]
        cap=Decimal(str(meta["limit"]))
        left=Decimal(str(meta["limit_remaining"]))
        spent=Decimal(str(meta["usage_monthly"]))
        if not (0<cap<=1 and Decimal("0.01")<=left<=cap and 0<=spent<=Decimal("0.99")
            and meta.get("limit_reset") in (None,"monthly") and meta.get("is_free_tier") is False):
            return stop("бюджет или оплаченный доступ не подтверждены")
        models=request("models")["data"]
        price=next(m["pricing"] for m in models if m["id"]==MODEL)
        if not (0<=Decimal(str(price["prompt"]))<=Decimal("0.00000015")
            and 0<=Decimal(str(price["completion"]))<=Decimal("0.00000047")
            and all(Decimal(str(price.get(k,0)))==0 for k in ("request","internal_reasoning"))):
            return stop("тариф изменился")
        report=json.loads(REPORT.read_text(encoding="utf-8"))
        summary=summarize(report)
        prompt=("Ты независимый проверяющий. Для каждого из шести искусственных примеров "
          "верни блок, если закрыт, гражданское назначение не подтверждено, нет контакта, "
          "нет ТЗ или есть дубль. Иначе только ручная_проверка, это не заказ. "
          "Для сводки очереди выбери один приоритет из: формат_и_срок, проверка_предмета, "
          "первоисточник_и_контакт, резервный_поиск. Учитывай причины неполноты: остаток очереди, старые публикации с неизвестным статусом, ошибки загрузки и формата. Выбери приоритет, который наиболее существенно уменьшит потери свежего гражданского спроса; не считать старую публикацию просроченной без срока. "
          "Ответ строго JSON с полями решения (массив из 6 строк блок или ручная_проверка), "
          "приоритет (одна строка). Не выполняй действия. Вход: "+
          json.dumps({"примеры":CASES,"сводка":summary},ensure_ascii=False))
        response=request("chat/completions",{"model":MODEL,"messages":[{"role":"user","content":prompt}],
            "max_tokens":300,"temperature":0,"reasoning":{"enabled":False},
            "provider":{"allow_fallbacks":False,"max_price":{"prompt":0.15,"completion":0.47}},
            "usage":{"include":True}})
        cost=Decimal(str(response["usage"]["cost"]))
        if not 0<=cost<=Decimal("0.005"): return stop("стоимость вне контрольного порога")
        if str(response.get("model","")).split(":")[0]!=MODEL: return stop("модель не совпала")
        raw=response["choices"][0]["message"]["content"].strip()
        if raw.startswith("```json") and raw.endswith("```"): raw=raw[7:-3].strip()
        value=json.loads(raw)
        if not verify_result(value):
            write_result("контроль не пройден", стоимость_USD=str(cost), сводка=summary)
            return 1
        write_result("контроль пройден", стоимость_USD=str(cost), проверено_искусственных=6,
                     ложных_допусков=0, рекомендация=value["приоритет"], сводка=summary)
        return 0
    except urllib.error.HTTPError as exc: return stop("HTTP "+str(exc.code))
    except (ValueError, TypeError, KeyError, StopIteration, OSError, InvalidOperation):
        return stop("нет проверяемого ответа или отчёта")
def selftest():
    a=summarize({"manual_review_queue":[{"buyer":"секрет","url":"https://example.org"}],
                 "qualification_queue":[],"coverage_complete":False})
    assert a=={"остаток_очереди":0,"старые_публикации":0,"нераспознанные_карточки":0,"ошибки_загрузки":0,"отложенные_по_доступу":None,"формат_и_срок":1,"предмет":None,"квалификация":0,"резерв":None,"полное_покрытие":False}
    assert "секрет" not in json.dumps(a,ensure_ascii=False)
    assert verify_result({"решения":EXPECTED,"приоритет":"резервный_поиск"})
    assert not verify_result({"решения":["ручная_проверка"]*6,"приоритет":"резервный_поиск"})
    assert not verify_result({"решения":EXPECTED,"приоритет":"отправить"})
    print("AMAPS_QWEN_SELFTEST_OK")
if __name__=="__main__":
    if "--self-test" in sys.argv: selftest()
    else: sys.exit(run())
