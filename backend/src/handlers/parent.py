"""POST /v1/explanations/parent

Request : {"language": "te"|"hi"|"en",
           "record": {"age_months"?: int, "sex"?: "M"|"F", "foods"?: [str],
                      "observations"?: [str], "growth_status"?: "normal"|"needs_review"|"unknown",
                      "activity"?: str}}
Response: {"message": str, "home_tip": str, "safety_notice": str, ...}
The message refers to the child as <CHILD>; the client re-inserts the name locally.
"""
from balamitra import guardrail, llm, prompts, validate
from balamitra.deidentify import deidentify
from balamitra.http import BadRequest, api_handler

GROWTH = ("normal", "needs_review", "unknown")

# Fixed, reviewed wording; appended deterministically instead of trusting the model.
REVIEW_NOTE = {
    "en": "Please visit the Anganwadi centre this week for a routine growth check with the worker.",
    "te": "ఈ వారం సాధారణ ఎదుగుదల పరీక్ష కోసం దయచేసి అంగన్‌వాడీ కేంద్రానికి రండి.",
    "hi": "कृपया इस हफ़्ते सामान्य वृद्धि जाँच के लिए आंगनवाड़ी केंद्र आएँ।",
}


def _clean_record(rec: dict) -> dict:
    if not isinstance(rec, dict):
        raise BadRequest("'record' must be an object")
    out = {}
    if "age_months" in rec:
        a = rec["age_months"]
        if not isinstance(a, (int, float)) or not 0 <= a <= 72:
            raise BadRequest("record.age_months must be 0-72")
        out["age_months"] = int(a)
    if rec.get("sex") in validate.SEXES:
        out["sex"] = rec["sex"]
    for key, limit in (("foods", 15), ("observations", 8)):
        items = rec.get(key) or []
        if not isinstance(items, list):
            raise BadRequest(f"record.{key} must be a list")
        out[key] = [deidentify(str(x)[:200]).text for x in items[:limit]]
    gs = rec.get("growth_status", "unknown")
    out["growth_status"] = gs if gs in GROWTH else "unknown"
    if isinstance(rec.get("activity"), str):
        out["activity"] = deidentify(rec["activity"][:200]).text
    return out


@api_handler("POST /v1/explanations/parent")
def handler(body, event):
    lang = validate.require_lang(body)
    record = _clean_record(body.get("record") or {})
    if not record.get("foods") and not record.get("observations"):
        raise BadRequest("record needs at least one food or observation")

    try:
        raw, meta = llm.converse_json(prompts.parent_prompt(record, lang),
                                      max_tokens=400, temperature=0.3)
    except llm.LLMError as e:
        return 503, {"error": "llm_unavailable", "fallback": "offline_template"}, \
            {"engine": "bedrock", "llm_error": str(e)[:80]}

    message = validate.clean_str(raw.get("message"), 600)
    tip = validate.clean_str(raw.get("home_tip"), 300)
    if not message:
        return 503, {"error": "llm_unusable_output", "fallback": "offline_template"}, \
            {"engine": "bedrock"}

    m = guardrail.sanitize(message, lang)
    t = guardrail.sanitize(tip or "", lang)
    text = m.text
    if record["growth_status"] == "needs_review":
        text = f"{text} {REVIEW_NOTE[lang]}"
    return 200, {
        "message": text,
        "home_tip": t.text,
        "language": lang,
        "safety_notice": guardrail.SAFETY_NOTICE[lang],
        "engine": {**meta, "label": "Cloud LLM (Amazon Bedrock)"},
        "guardrail": {"rewrites": m.rewrites + t.rewrites},
    }, {"engine": "bedrock", "model_latency_ms": meta["model_latency_ms"]}
