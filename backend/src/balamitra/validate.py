"""Input validation and output normalisation (a small, dependency-free schema check).

The extraction contract is published as JSON Schema in
backend/schemas/observation.schema.json; `normalize_extraction` enforces the
same rules in code and additionally drops any measurement that was not
actually present in the transcript.
"""
from __future__ import annotations

import re

from .http import BadRequest

LANGS = ("en", "te", "hi")
DOMAINS = ("MOTOR", "LANGUAGE_COGNITIVE", "SOCIO_EMOTIONAL", "SELF_CARE")
SEXES = ("M", "F")

WEIGHT_RANGE = (1.5, 40.0)    # kg, children 0-6 years
HEIGHT_RANGE = (40.0, 130.0)  # cm

_WEIGHT_UNITS = re.compile(r"(?i)kg|kgs|kilo|kilos|kilogram|కిలో|కేజీ|కేజి|किलो|केजी")
_HEIGHT_UNITS = re.compile(r"(?i)cm|centimet|సెం\.?మీ|సెంటీ|సెం|सेमी|सेंटी")


def require_lang(body: dict) -> str:
    lang = body.get("language", "en")
    if lang not in LANGS:
        raise BadRequest(f"language must be one of {LANGS}")
    return lang


def require_text(body: dict, key: str, max_len: int) -> str:
    val = body.get(key)
    if not isinstance(val, str) or not val.strip():
        raise BadRequest(f"'{key}' must be a non-empty string")
    if len(val) > max_len:
        raise BadRequest(f"'{key}' is longer than {max_len} characters")
    return val.strip()


def child_context(body: dict) -> dict:
    """Optional de-identified child context: pseudonymous id, age in months, sex."""
    c = body.get("child") or {}
    if not isinstance(c, dict):
        raise BadRequest("'child' must be an object")
    out = {}
    if "pid" in c:
        if not isinstance(c["pid"], str) or not re.fullmatch(r"[A-Za-z0-9_-]{4,64}", c["pid"]):
            raise BadRequest("child.pid must be a random pseudonymous id")
        out["pid"] = c["pid"]
    if "age_months" in c:
        age = c["age_months"]
        if not isinstance(age, (int, float)) or not 0 <= age <= 72:
            raise BadRequest("child.age_months must be 0-72")
        out["age_months"] = int(age)
    if "sex" in c:
        if c["sex"] not in SEXES:
            raise BadRequest("child.sex must be 'M' or 'F'")
        out["sex"] = c["sex"]
    extra = set(c) - {"pid", "age_months", "sex"}
    if extra:
        # Refuse anything that could carry identity (name, dob, parents...).
        raise BadRequest(f"child has unexpected fields: {sorted(extra)}")
    return out


def _num(v):
    if isinstance(v, bool):
        return None
    if isinstance(v, (int, float)):
        return float(v)
    if isinstance(v, str):
        try:
            return float(v.strip())
        except ValueError:
            return None
    return None


def _spoken(value: float, transcript: str, unit_re: re.Pattern) -> bool:
    """True if the measurement was really in the transcript.

    If the transcript contains digits, the value must match one of them.
    If it contains no digits (number spoken in words, e.g. "పన్నెండు కిలోలు"),
    we accept the model's conversion only when the unit word is present.
    """
    digits = re.findall(r"\d+(?:[.,]\d+)?", transcript)
    if digits:
        for d in digits:
            try:
                if abs(float(d.replace(",", ".")) - value) < 0.051:
                    return True
            except ValueError:
                pass
        return False
    return bool(unit_re.search(transcript))


def clean_str(v, max_len: int) -> str | None:
    if not isinstance(v, str):
        return None
    v = " ".join(v.split())
    return v[:max_len] if v else None


def normalize_extraction(raw: dict, transcript: str) -> dict:
    foods = []
    for f in raw.get("foods") or []:
        f = clean_str(f, 40)
        if f and f.lower() not in {x.lower() for x in foods}:
            foods.append(f[:1].upper() + f[1:])
    foods = foods[:15]

    w = _num(raw.get("weight_kg"))
    if w is not None and not (WEIGHT_RANGE[0] <= w <= WEIGHT_RANGE[1] and _spoken(w, transcript, _WEIGHT_UNITS)):
        w = None
    h = _num(raw.get("height_cm"))
    if h is not None and not (HEIGHT_RANGE[0] <= h <= HEIGHT_RANGE[1] and _spoken(h, transcript, _HEIGHT_UNITS)):
        h = None

    observations = []
    for o in raw.get("observations") or []:
        if not isinstance(o, dict):
            continue
        text_en = clean_str(o.get("text_en"), 200)
        if not text_en:
            continue
        domain = o.get("domain") if o.get("domain") in DOMAINS else None
        observations.append({
            "text_en": text_en,
            "text_local": clean_str(o.get("text_local"), 300) or text_en,
            "domain": domain or "LANGUAGE_COGNITIVE",
        })
    observations = observations[:8]

    primary = raw.get("primary_domain")
    if primary not in DOMAINS:
        primary = observations[0]["domain"] if observations else None

    conf = _num(raw.get("confidence"))
    conf = 0.5 if conf is None else max(0.0, min(1.0, conf))

    return {
        "foods": foods,
        "weight_kg": round(w, 2) if w is not None else None,
        "height_cm": round(h, 1) if h is not None else None,
        "observations": observations,
        "primary_domain": primary,
        "confidence": round(conf, 2),
    }
