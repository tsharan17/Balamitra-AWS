"""Non-diagnostic safety guardrail (Python port of android SafetyGuardrail.kt).

Balamitra separates OBSERVATION from INTERPRETATION from DIAGNOSIS and never
shows a diagnosis. Any diagnostic label that appears in model output, in
English, Telugu or Hindi, is rewritten into observational / referral language
in the language of the output. Every LLM response passes through `sanitize`
before it is returned to the client.

The Telugu and Hindi wording below should be reviewed by a native speaker
before real-world use.
"""
from __future__ import annotations

import re
from dataclasses import dataclass, field

# (pattern, {lang: replacement})
_RULES: list[tuple[re.Pattern, dict[str, str]]] = [
    (re.compile(r"(?i)\b(autism|autistic|asd)\b|ఆటిజం|ఆటిస్టిక్|ऑटिज़्म|ऑटिज्म|ऑटिस्टिक"), {
        "en": "needs further observation in social communication; follow the referral protocol if concerns continue",
        "te": "సామాజిక సంభాషణలో ఇంకా గమనించాల్సి ఉంది; ఆందోళన కొనసాగితే రిఫరల్ ప్రక్రియను అనుసరించండి",
        "hi": "सामाजिक संवाद में और अवलोकन की ज़रूरत है; चिंता बनी रहे तो रेफ़रल प्रक्रिया अपनाएँ",
    }),
    (re.compile(r"(?i)\b(developmental delay|developmentally delayed|delayed child|global delay)\b|అభివృద్ధి ఆలస్యం|विकास में देरी|विकासात्मक देरी"), {
        "en": "patterns worth observing over time with the Anganwadi supervisor",
        "te": "అంగన్‌వాడీ సూపర్‌వైజర్‌తో కలిసి కాలక్రమేణా గమనించాల్సిన అంశాలు",
        "hi": "आंगनवाड़ी सुपरवाइज़र के साथ समय के साथ देखने योग्य बातें",
    }),
    (re.compile(r"(?i)\b(malnourished|malnutrition|undernourished|stunted|stunting|wasted|wasting|severe acute malnutrition|moderate acute malnutrition)\b|పోషకాహార లోపం|పోషకాహార లోపంతో|కుపోషణ|कुपोषण|कुपोषित|बौनापन|ठिगनापन"), {
        "en": "growth that should be reviewed with the supervisor and health worker",
        "te": "సూపర్‌వైజర్ మరియు ఆరోగ్య కార్యకర్తతో సమీక్షించాల్సిన ఎదుగుదల",
        "hi": "विकास जिसकी सुपरवाइज़र और स्वास्थ्य कार्यकर्ता के साथ समीक्षा होनी चाहिए",
    }),
    (re.compile(r"(?i)\b(adhd|attention deficit|hyperactivity disorder|hyperactive disorder)\b"), {
        "en": "high energy and attention patterns that benefit from short, structured games",
        "te": "చిన్న, క్రమబద్ధమైన ఆటలతో మెరుగయ్యే చురుకుదనం మరియు దృష్టి అలవాట్లు",
        "hi": "ऊर्जा और ध्यान के पैटर्न, जिनमें छोटे और व्यवस्थित खेल मदद करते हैं",
    }),
    (re.compile(r"(?i)\b(mental retardation|retarded|intellectual disability|slow learner)\b|మానసిక వైకల్యం|बौद्धिक अक्षमता|मंदबुद्धि"), {
        "en": "an individual learning pace that can be supported with concrete materials",
        "te": "ప్రత్యక్ష వస్తువులతో ప్రోత్సహించగల వ్యక్తిగత నేర్చుకునే వేగం",
        "hi": "सीखने की अपनी गति, जिसे ठोस सामग्री से सहारा दिया जा सकता है",
    }),
    (re.compile(r"(?i)\b(has a disease|is sick with|diagnosed with|suffers from|suffering from)\b"), {
        "en": "has observed physical signs to discuss with primary health centre staff",
        "te": "ప్రాథమిక ఆరోగ్య కేంద్ర సిబ్బందితో చర్చించాల్సిన శారీరక సంకేతాలు ఉన్నాయి",
        "hi": "शारीरिक संकेत दिखे हैं जिन पर प्राथमिक स्वास्थ्य केंद्र से बात करें",
    }),
]

SAFETY_NOTICE = {
    "en": "Balamitra points out patterns worth observing. It does not diagnose. Follow your health centre's referral protocol if concerns continue.",
    "te": "బాలమిత్ర గమనించాల్సిన అంశాలను మాత్రమే చూపిస్తుంది, నిర్ధారణ చేయదు. ఆందోళన కొనసాగితే ఆరోగ్య కేంద్రం రిఫరల్ ప్రక్రియను అనుసరించండి.",
    "hi": "बालमित्र केवल देखने योग्य पैटर्न बताता है, निदान नहीं करता। चिंता बनी रहे तो स्वास्थ्य केंद्र की रेफ़रल प्रक्रिया अपनाएँ।",
}


@dataclass
class GuardrailResult:
    text: str
    rewrites: int = 0
    rules: list[str] = field(default_factory=list)


def sanitize(text: str, lang: str = "en") -> GuardrailResult:
    lang = lang if lang in ("en", "te", "hi") else "en"
    out, total, hit = text or "", 0, []
    for i, (pattern, repl) in enumerate(_RULES):
        out, n = pattern.subn(repl[lang], out)
        if n:
            total += n
            hit.append(f"rule_{i}")
    return GuardrailResult(out, total, hit)


def contains_diagnostic_claim(text: str) -> bool:
    return any(p.search(text or "") for p, _ in _RULES)


def sanitize_obj(obj, lang: str = "en"):
    """Recursively sanitize every string in a JSON-like object.
    Returns (new_obj, rewrite_count)."""
    if isinstance(obj, str):
        r = sanitize(obj, lang)
        return r.text, r.rewrites
    if isinstance(obj, list):
        total, out = 0, []
        for item in obj:
            v, n = sanitize_obj(item, lang)
            out.append(v)
            total += n
        return out, total
    if isinstance(obj, dict):
        total, out = 0, {}
        for k, item in obj.items():
            v, n = sanitize_obj(item, lang)
            out[k] = v
            total += n
        return out, total
    return obj, 0
