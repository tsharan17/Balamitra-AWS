"""POST /v1/observations/extract

Request : {"transcript": str, "language": "te"|"hi"|"en",
           "child": {"pid"?: str, "age_months"?: int, "sex"?: "M"|"F"}}
Response: {"record": {...}, "engine": {...}, "deidentification": {...}}
503 on any Bedrock problem -> the client falls back to its offline parser.
"""
from balamitra import guardrail, llm, prompts, validate, who_lms
from balamitra.deidentify import deidentify
from balamitra.http import api_handler

MAX_TRANSCRIPT = 1500


@api_handler("POST /v1/observations/extract")
def handler(body, event):
    lang = validate.require_lang(body)
    transcript = validate.require_text(body, "transcript", MAX_TRANSCRIPT)
    child = validate.child_context(body)

    # Defence in depth: the client already de-identified with the roster;
    # strip any phone/ID/e-mail/date/name-phrase that slipped through.
    deid = deidentify(transcript)

    try:
        raw, meta = llm.converse_json(
            prompts.extract_prompt(deid.text, lang, child), max_tokens=600, temperature=0.0)
    except llm.LLMError as e:
        return 503, {"error": "llm_unavailable", "fallback": "offline_rule_based",
                     "message": "Cloud model unavailable; use the offline rule-based parser."}, \
            {"engine": "bedrock", "llm_error": str(e)[:80]}

    record = validate.normalize_extraction(raw, deid.text)
    record, rewrites = guardrail.sanitize_obj(record, lang)
    growth = None
    if "age_months" in child and "sex" in child and (record["weight_kg"] or record["height_cm"]):
        growth = who_lms.assess(child["age_months"], child["sex"],
                                record["weight_kg"], record["height_cm"]).to_dict()
    return 200, {
        "record": record,
        "growth": growth,
        "engine": {**meta, "label": "Cloud LLM (Amazon Bedrock)"},
        "deidentification": {"server_side_replacements": deid.counts},
        "guardrail": {"rewrites": rewrites},
    }, {"engine": "bedrock", "model_latency_ms": meta["model_latency_ms"]}
