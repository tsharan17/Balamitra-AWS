"""POST /v1/insights/connect-dots

Request : {"language": "te"|"hi"|"en", "child": {"age_months", "sex"},
           "growth"?: {"waz","haz","whz"},
           "history": [{"days_ago": int, "foods": [str], "observation": str, "domain": str}]  (max 12)}
Response: {"patterns": [{"summary", "evidence": [int]}], "suggestion": {"activity","why","domain"},
           "alternatives": [str], ...}
Every pattern must cite history entries as evidence; uncited patterns are dropped.
The worker decides: DO the suggestion, CHANGE to an alternative, or SKIP.
"""
import json

from balamitra import guardrail, llm, validate
from balamitra.deidentify import deidentify
from balamitra.http import BadRequest, api_handler
from balamitra.prompts import LANG_NAMES, SCRIPT_RULES

MAX_HISTORY = 12

PROMPT = """You help an Anganwadi worker see patterns in one child's recent observations.
Write all text in {lang_name}. {script_rule}
Refer to the child only as <CHILD>. Never diagnose or use medical labels; describe what was observed.

Rules:
- "patterns": 1 to 3 patterns. Each "summary" is one sentence. "evidence" lists the numbers (#) of the history entries that support it. Only state patterns the entries actually show.
- "suggestion": one play activity for the next week using cheap materials found in an Anganwadi, "why" (one sentence linking it to the evidence), and "domain" (one of MOTOR, LANGUAGE_COGNITIVE, SOCIO_EMOTIONAL, SELF_CARE).
- "alternatives": 2 other short activity ideas, in case the worker wants to change it.
- Output ONE JSON object and nothing else:
{{"patterns":[{{"summary":string,"evidence":[int]}}],"suggestion":{{"activity":string,"why":string,"domain":string}},"alternatives":[string,string]}}

Child (de-identified): {child}
Growth z-scores (WHO): {growth}
History (oldest first):
{history}
"""


def _history(body) -> list:
    h = body.get("history")
    if not isinstance(h, list) or not h:
        raise BadRequest("history must be a non-empty list")
    out = []
    for i, e in enumerate(h[:MAX_HISTORY]):
        if not isinstance(e, dict):
            raise BadRequest("history entries must be objects")
        obs = deidentify(str(e.get("observation", ""))[:200]).text
        foods = [str(f)[:30] for f in (e.get("foods") or [])][:6]
        days = e.get("days_ago")
        if not isinstance(days, int) or not 0 <= days <= 730:
            raise BadRequest("history.days_ago must be 0-730")
        dom = e.get("domain") if e.get("domain") in validate.DOMAINS else None
        out.append({"n": i + 1, "days_ago": days, "foods": foods, "observation": obs, "domain": dom})
    return out


@api_handler("POST /v1/insights/connect-dots")
def handler(body, event):
    lang = validate.require_lang(body)
    child = validate.child_context(body)
    hist = _history(body)
    g = body.get("growth") or {}
    growth = {k: g.get(k) for k in ("waz", "haz", "whz") if isinstance(g.get(k), (int, float))}

    lines = "\n".join(f"#{e['n']} ({e['days_ago']} days ago) [{e['domain'] or '-'}] ate: {', '.join(e['foods']) or '-'}; seen: {e['observation']}" for e in hist)
    prompt = PROMPT.format(lang_name=LANG_NAMES[lang], script_rule=SCRIPT_RULES[lang],
                           child=json.dumps(child), growth=json.dumps(growth), history=lines)
    try:
        raw, meta = llm.converse_json(prompt, max_tokens=700, temperature=0.2)
    except llm.LLMError as e:
        return 503, {"error": "llm_unavailable", "fallback": "offline_rules"}, {"engine": "bedrock", "llm_error": str(e)[:80]}

    valid_ids = {e["n"] for e in hist}
    patterns = []
    for p in raw.get("patterns") or []:
        if not isinstance(p, dict):
            continue
        summary = validate.clean_str(p.get("summary"), 300)
        ev = sorted({int(x) for x in (p.get("evidence") or []) if isinstance(x, (int, float)) and int(x) in valid_ids})
        if summary and ev:
            patterns.append({"summary": summary, "evidence": ev})
    s = raw.get("suggestion") or {}
    suggestion = {
        "activity": validate.clean_str(s.get("activity"), 300),
        "why": validate.clean_str(s.get("why"), 300),
        "domain": s.get("domain") if s.get("domain") in validate.DOMAINS else None,
    }
    alternatives = [a for a in (validate.clean_str(x, 200) for x in (raw.get("alternatives") or [])) if a][:2]
    if not suggestion["activity"]:
        return 503, {"error": "llm_unusable_output", "fallback": "offline_rules"}, {"engine": "bedrock"}

    result, rewrites = guardrail.sanitize_obj(
        {"patterns": patterns[:3], "suggestion": suggestion, "alternatives": alternatives}, lang)
    return 200, {**result, "language": lang, "safety_notice": guardrail.SAFETY_NOTICE[lang],
                 "engine": {**meta, "label": "Cloud LLM (Amazon Bedrock)"},
                 "guardrail": {"rewrites": rewrites}}, {"engine": "bedrock", "model_latency_ms": meta["model_latency_ms"]}
