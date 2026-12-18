"""One bounded OpenRouter request, no account mutations, no retries or key logging."""
import json, os, re, sys, pathlib, urllib.request, urllib.error
from decimal import Decimal
ROOT=pathlib.Path(__file__).resolve().parents[1]
OUT=ROOT/'audit-result'
OUT.mkdir(exist_ok=True)
def write(name,data):
    (OUT/name).write_text(json.dumps(data,ensure_ascii=False,indent=2),encoding='utf-8')
def stop(reason,**details):
    write('status.json',dict(status='blocked',reason=reason,**details))
    print('QWEN_AUDIT_BLOCKED: '+reason,flush=True)
    sys.exit(0)
key=os.environ.get('OPENROUTER_API_KEY','').strip()
if not key: stop('OPENROUTER_API_KEY absent from this workflow')
def request(path,payload=None):
    req=urllib.request.Request('https://openrouter.ai/api/v1/'+path,
        data=None if payload is None else json.dumps(payload,ensure_ascii=False).encode(),
        headers={'Authorization':'Bearer '+key,'Content-Type':'application/json','User-Agent':'FinControl-audit/0.8.1'})
    try:
        with urllib.request.urlopen(req,timeout=220 if payload else 30) as resp: return json.load(resp)
    except urllib.error.HTTPError as e: stop('OpenRouter HTTP '+str(e.code),endpoint=path)
    except Exception as e: stop('OpenRouter transport error',endpoint=path,error_type=type(e).__name__)
info=request('key').get('data',{})
try:
    usage=Decimal(str(info['usage_monthly']))+Decimal(str(info.get('byok_usage_monthly',0)))
    if not usage.is_finite() or usage<0: raise ValueError()
except Exception: stop('Cannot establish month-to-date key usage')
remaining=info.get('limit_remaining')
# 2.50 USD key-local conservative ceiling; no changes to any other workflows or billing settings.
MONTHLY_CAP=Decimal('2.50')
MAX_INPUT=Decimal('0.50') # USD per million
MAX_OUTPUT=Decimal('1.50')
MAX_TOKENS=18000
files=[]
test=(OUT/'tests.txt').read_text(encoding='utf-8')
prompt="""Ты Qwen — независимый продуктовый стратег. Дай короткий коммерческий план ФинКонтроль 0.8.1 на русском (не более 650 слов, начни с вывода). Не анализируй код заново. Исходные подтверждённые возможности пилота: финансовый журнал, 7 языков, вложенные категории, запланированные платежи, QR-распознавание, объекты ЖКХ с адресом, счётчики и анимация воды, ручной тариф, резервирование журнала с AES-GCM. Ограничения: резервирование не переносит объекты и счётчики, нет полноценной миграции, мультивалютности, облачного семейного доступа, верификации email/официальных тарифов, тестов на физических телефонах. JVM проверки 1001 PASS. Рынок: Wallet, Spendee и Дзен-мани имеют развитый финансовый учёт и банковскую синхронизацию, не заявляй уникальность без доказательств. Предложение Артёма: сфокусироваться на семье и собственниках недвижимости, сначала один регион с официальными тарифами; бесплатный учёт, один объект, QR, напоминания, экспорт/восстановление; платно несколько объектов, семейный доступ, прогноз/проверка начислений и аналитика. Гипотеза цены 149–299 ₽/мес, 1490–2490 ₽/год, пилот 100 участников и 10 платящих. Критически оцени предложение, укажи согласие/несогласие, план 3/6/12 месяцев, приоритеты, условия коммерческого запуска, метрики, гипотезу цены. Дай итоговый видимый ответ, не трать токены на длинное рассуждение. Не выдумывай исследования, цены конкурентов, продажи или проведённые тесты."""
# Token count upper bound: UTF-8 bytes + generous framing allowance (byte-based tokenizer).
upper=len(prompt.encode('utf-8'))+2048
estimate=(Decimal(upper)*MAX_INPUT+Decimal(MAX_TOKENS)*MAX_OUTPUT)/Decimal(1000000)
models=request('models').get('data',[])
def price(m,k):
    v=Decimal(str(m.get('pricing',{}).get(k,'0')))
    if not v.is_finite() or v<0: raise ValueError()
    return v
choices=[]
for m in models:
    mid=m.get('id','')
    if not mid.startswith('qwen/') or m.get('context_length',0)<upper+MAX_TOKENS: continue
    a=m.get('architecture',{})
    if 'text' not in a.get('output_modalities',['text']) or 'text' not in a.get('input_modalities',['text']): continue
    if not all(x in m.get('supported_parameters',[]) for x in ('max_tokens',)): continue
    try:
        pp,cp=price(m,'prompt'),price(m,'completion')
        if price(m,'request')!=0 or pp>MAX_INPUT/1000000 or cp>MAX_OUTPUT/1000000: continue
    except Exception: continue
    free=pp==0 and cp==0
    if not free and (usage+estimate>MONTHLY_CAP or (remaining is not None and Decimal(str(remaining))<estimate)): continue
    if mid != 'qwen/qwen4-35b-a3b:tee': continue
    choices.append((not free,0 if ('instruct' in mid or 'coder' in mid) and 'thinking' not in mid else 1,pp+cp,mid))
if not choices: stop('No Qwen text model within budget and context cap',monthly_usage_usd=str(usage),estimated_cap_usd=str(estimate),source_bytes=upper)
selected=sorted(choices)[0]
model=selected[-1]
free=not selected[0]
cap={'prompt':0 if free else float(MAX_INPUT),'completion':0 if free else float(MAX_OUTPUT),'request':0}
write('request-meta.json',dict(model=model,monthly_usage_usd=str(usage),conservative_key_monthly_cap_usd=str(MONTHLY_CAP),max_request_estimate_usd='0' if free else str(estimate),source_bytes=upper,source_files=files,max_tokens=MAX_TOKENS,free=free))
print('QWEN_REQUEST_MODEL='+model,flush=True)
res=request('chat/completions',{'model':model,'messages':[{'role':'user','content':prompt}],'max_tokens':MAX_TOKENS,'temperature':0.2,'provider':{'allow_fallbacks':False,'require_parameters':True,'max_price':cap,'data_collection':'deny','ignore':['openrouter']}})
if res.get('error'): stop('OpenRouter returned error object')
actual=res.get('model','')
choices=res.get('choices') or []
content=choices[0].get('message',{}).get('content','') if choices else ''
if not actual.startswith('qwen/') or not isinstance(content,str) or not content.strip(): stop('No verified Qwen text response',actual_model=actual,response_id=res.get('id'),usage=res.get('usage',{}),finish_reason=choices[0].get('finish_reason') if choices else None)
# Treat response as untrusted text; save, do not execute or print into workflow commands.
(OUT/'qwen-review.md').write_text(content,encoding='utf-8')
write('status.json',dict(status='success',model=actual,response_id=res.get('id'),usage=res.get('usage',{}),finish_reason=choices[0].get('finish_reason'),provider=res.get('provider')))
print('QWEN_AUDIT_RESPONSE_RECEIVED',flush=True)
