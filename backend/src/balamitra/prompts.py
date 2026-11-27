"""Prompt templates. Every prompt asks for ONE JSON object and nothing else."""
from __future__ import annotations

import json

LANG_NAMES = {"en": "English", "te": "Telugu", "hi": "Hindi"}

EXTRACT_PROMPT = """You help an Anganwadi (childcare centre) worker in India turn a spoken note about one child into a structured record.
The note is in {lang_name}. Names and identifiers have already been replaced with placeholders such as <CHILD>, <PERSON>, <PHONE>. Keep placeholders as they are; never guess real names.

Rules:
- Extract ONLY what the note says. If something is not mentioned, leave it empty or null.
- weight_kg / height_cm: fill ONLY if the worker actually said a weight / height. Convert number words to digits. Never estimate.
- foods: foods the child ate, as short English names (e.g. "Rice", "Dal", "Egg", "Banana", "Ragi malt").
- observations: each developmental behaviour the worker saw, as a neutral observation (what the child did), never a diagnosis or label. text_en in English, text_local in {lang_name}. domain is one of MOTOR, LANGUAGE_COGNITIVE, SOCIO_EMOTIONAL, SELF_CARE.
- confidence: 0 to 1, how sure you are the record matches the note.
- Output ONE JSON object and nothing else.

Child context (de-identified): {child}

JSON shape:
{{"foods": [string], "weight_kg": number|null, "height_cm": number|null,
 "observations": [{{"text_en": string, "text_local": string, "domain": string}}],
 "primary_domain": string|null, "confidence": number}}

Worker note:
\"\"\"{transcript}\"\"\"
"""

PARENT_PROMPT = """You write a short, warm message from an Anganwadi worker to a child's parent in rural India.
Write in simple, everyday {lang_name} that a parent with little schooling understands.
{script_rule}

Rules:
- Refer to the child ONLY as <CHILD> (the app inserts the name on the worker's phone).
- {gender_rule}
- "message": 2 short sentences about what <CHILD> did or ate. Be specific and encouraging.
- "home_tip": 1 practical sentence for something to do at home with things a poor household already has.
- Never diagnose, never use medical labels, never mention z-scores or numbers from the growth record.
- If growth_status is "needs_review", gently ask the parent to meet the Anganwadi worker for a routine check; do not alarm them.
- Output ONE JSON object and nothing else: {{"message": string, "home_tip": string}}

Facts about today (de-identified):
{record}
"""


def extract_prompt(transcript: str, lang: str, child: dict) -> str:
    return EXTRACT_PROMPT.format(
        lang_name=LANG_NAMES[lang],
        child=json.dumps(child or {}, ensure_ascii=False),
        transcript=transcript.replace('"""', "'''"),
    )


SCRIPT_RULES = {
    "en": "Use plain English.",
    "te": "Write ONLY in Telugu script (తెలుగు లిపి). Do not use Latin/English letters except the placeholder <CHILD>. Food names must also be in Telugu (e.g. అన్నం, పప్పు, గుడ్డు).",
    "hi": "Write ONLY in Devanagari script (देवनागरी). Do not use Latin/English letters except the placeholder <CHILD>.",
}


def _gender_rule(sex: str | None) -> str:
    if sex == "M":
        return "<CHILD> is a boy; use matching grammar."
    if sex == "F":
        return "<CHILD> is a girl; use matching grammar."
    return "The child's sex is not given; use gender-neutral wording."


def parent_prompt(record: dict, lang: str) -> str:
    return PARENT_PROMPT.format(
        lang_name=LANG_NAMES[lang],
        script_rule=SCRIPT_RULES[lang],
        gender_rule=_gender_rule(record.get("sex")),
        record=json.dumps(record, ensure_ascii=False, indent=1),
    )
