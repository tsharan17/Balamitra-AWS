"""De-identification of free text before it is sent to (or processed by) the cloud.

Runs in two places:
  * on the device / browser, with the centre roster, so known names are masked
    before anything leaves the phone (the Kotlin `Deidentifier` mirrors this);
  * again in every Lambda handler, without a roster, as defence in depth
    (catches phone numbers, ID numbers, e-mails, dates and name phrases).

What it catches
  1. Known names from the roster (child -> <CHILD>, anyone else -> <PERSON>),
     in Latin, Telugu and Devanagari script. Indic scripts attach case
     suffixes to names ("రవికి", "रवि को"), so for those scripts the name may be
     followed by more letters; Latin names need a word boundary.
  2. Names introduced by a phrase: "my name is X", "named X", "Mr/Mrs/Sri/Smt X",
     "X garu", "mother X", "తల్లి X", "पिता X", "నా పేరు X", "मेरा नाम X" ...
  3. Indian phone numbers, 12-digit (Aadhaar-style) numbers, any other run of
     8+ digits, e-mail addresses and full dates.

What it cannot promise
  A name that is not in the roster and is not introduced by a known phrase
  ("Ravi and Sita played") can only be caught via the roster. That is why the
  device always passes the full centre roster, and why the cloud stores no
  free text at all.
"""
from __future__ import annotations

import re
from dataclasses import dataclass, field

CHILD = "<CHILD>"
PERSON = "<PERSON>"
PHONE = "<PHONE>"
ID = "<ID>"
EMAIL = "<EMAIL>"
DATE = "<DATE>"
NUMBER = "<NUMBER>"

# Letters of the scripts we handle (Latin handled by \w).
_INDIC = "ऀ-ॿఀ-౿"  # Devanagari, Telugu
_WORD = rf"[\w{_INDIC}]"
_NOT_WORD_BEFORE = rf"(?<![\w{_INDIC}])"
_NOT_WORD_AFTER = rf"(?![\w{_INDIC}])"

_EMAIL_RE = re.compile(r"[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}")
# +91 / 0 prefix optional, 10-digit mobile starting 6-9, spaces/dashes allowed.
_PHONE_RE = re.compile(
    r"(?<!\d)(?:\+?91[\s-]?|0)?[6-9]\d(?:[\s-]?\d){8}(?!\d)"
)
_AADHAAR_RE = re.compile(r"(?<!\d)\d{4}[\s-]?\d{4}[\s-]?\d{4}(?!\d)")
_DATE_RE = re.compile(
    r"(?<!\d)(?:\d{1,2}[/.-]\d{1,2}[/.-]\d{2,4}|\d{4}-\d{2}-\d{2})(?!\d)"
)
_LONG_NUMBER_RE = re.compile(r"(?<![\d.])\d{8,}(?![\d.])")

# Phrases that introduce a person's name. The name is the next token.
_NAME_TOKEN = rf"([A-Z][a-zA-Z]+|[{_INDIC}]+)"
_NAME_PHRASES = [
    # English (case-insensitive prefix, name must start with a capital letter)
    r"(?i:my name is|name is|named|called|mother(?: is)?|father(?: is)?|"
    r"guardian(?: is)?|mr\.?|mrs\.?|ms\.?|smt\.?|sri|shri|dr\.?)\s+",
    # Telugu: పేరు (name), తల్లి (mother), తండ్రి (father), అమ్మ, నాన్న, శ్రీ, శ్రీమతి
    r"(?:నా పేరు|పేరు|తల్లి|తండ్రి|అమ్మ|నాన్న|శ్రీమతి|శ్రీ)\s+",
    # Hindi: नाम (name), माँ/माता (mother), पिता (father), श्री, श्रीमती
    r"(?:मेरा नाम|नाम|माँ|माता|पिता|श्रीमती|श्री)\s+",
]
_NAME_PHRASE_RE = re.compile(
    "(?:" + "|".join(_NAME_PHRASES) + ")" + _NAME_TOKEN
)
# Suffix honorifics: "Lakshmi garu", "Ramesh ji", "లక్ష్మి గారు", "रमेश जी"
_SUFFIX_HONORIFIC_RE = re.compile(
    rf"{_NOT_WORD_BEFORE}([A-Z][a-zA-Z]+|[{_INDIC}]+)\s+(?:garu|gaaru|ji|గారు|जी)"
    rf"{_NOT_WORD_AFTER}"
)

# Words that a name-phrase might capture but which are never names.
_STOPWORDS = {
    "is", "was", "the", "a", "an", "and", "not", "has", "had", "child",
    "baby", "boy", "girl", "said", "told", "came", "says",
}


@dataclass
class DeidResult:
    text: str
    counts: dict = field(default_factory=dict)

    @property
    def changed(self) -> bool:
        return any(self.counts.values())


def _is_indic(s: str) -> bool:
    return any("ऀ" <= ch <= "ॿ" or "ఀ" <= ch <= "౿" for ch in s)


def _name_pattern(name: str) -> re.Pattern:
    escaped = re.escape(name.strip())
    if _is_indic(name):
        # Allow attached case suffixes after an Indic-script name.
        return re.compile(_NOT_WORD_BEFORE + escaped)
    # Latin: whole word ("Ravi's" still matches: the apostrophe is not a letter).
    return re.compile(_NOT_WORD_BEFORE + escaped + _NOT_WORD_AFTER, re.IGNORECASE)


def deidentify(text: str, child_names: list[str] | None = None,
               other_names: list[str] | None = None) -> DeidResult:
    """Return `text` with personal identifiers replaced by placeholders.

    child_names: every spelling/script variant of the child being described.
    other_names: everyone else on the roster (parents, siblings, other children).
    """
    counts = {k: 0 for k in ("child", "person", "phone", "id", "email", "date", "number")}
    if not text:
        return DeidResult(text or "", counts)

    def sub(pattern: re.Pattern, repl: str, key: str, s: str) -> str:
        new, n = pattern.subn(repl, s)
        counts[key] += n
        return new

    out = text
    # Order matters: structured identifiers first so digits inside them
    # are not half-matched by later rules.
    out = sub(_EMAIL_RE, EMAIL, "email", out)
    out = sub(_AADHAAR_RE, ID, "id", out)
    out = sub(_PHONE_RE, PHONE, "phone", out)
    out = sub(_DATE_RE, DATE, "date", out)
    out = sub(_LONG_NUMBER_RE, NUMBER, "number", out)

    # Longest names first so "Ravi Kumar" wins over "Ravi".
    for names, repl, key in ((child_names or [], CHILD, "child"),
                             (other_names or [], PERSON, "person")):
        for name in sorted({n for n in names if n and len(n.strip()) >= 2},
                           key=len, reverse=True):
            out = sub(_name_pattern(name), repl, key, out)

    def phrase_repl(m: re.Match) -> str:
        name = m.group(m.lastindex)
        if name.lower() in _STOPWORDS or name.startswith("<"):
            return m.group(0)
        counts["person"] += 1
        return m.group(0)[: m.start(m.lastindex) - m.start(0)] + PERSON

    out = _NAME_PHRASE_RE.sub(phrase_repl, out)

    def honorific_repl(m: re.Match) -> str:
        name = m.group(1)
        if name.lower() in _STOPWORDS:
            return m.group(0)
        counts["person"] += 1
        return PERSON + m.group(0)[len(name):]

    out = _SUFFIX_HONORIFIC_RE.sub(honorific_repl, out)
    return DeidResult(out, counts)


def reidentify(text: str, child_display_name: str) -> str:
    """Put the child's name back into model output (done on the device only)."""
    return text.replace(CHILD, child_display_name)
