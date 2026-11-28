"""WHO Child Growth Standards (2006) z-scores for children 0-60 months.

Indicators
  * weight-for-age      (WFA)  table weianthro  (age in days 0-1856)
  * length/height-for-age (HFA) table lenanthro  (age in days; length <731 d, height >=731 d)
  * weight-for-length/height (WFH) tables wflanthro (45-110 cm, <24 m) / wfhanthro (65-120 cm, >=24 m)

Method (as in the WHO Anthro software / WHO igrowup macros)
  z = ((y / M) ** L - 1) / (L * S)                       (L != 0)
  For WFA and WFH, when |z| > 3 the WHO "restricted" adjustment is applied:
    z = 3 + (y - SD3pos) / SD23pos     if z > 3
    z = -3 + (y - SD3neg) / SD23neg    if z < -3
  where SDk = M * (1 + L*S*k) ** (1/L).
  Age is converted to days as round(months * 30.4375).
  Measurement position is assumed to follow the standard convention (lying
  length under 24 months, standing height from 24 months), so no 0.7 cm
  adjustment is applied.

Source of the LMS parameters: WHO Child Growth Standards, files from the
WHO `anthro` R package (github.com/WorldHealthOrganization/anthro, GPL-3).
See data/who/README.md.
"""
from __future__ import annotations

import math
import os
from dataclasses import dataclass
from functools import lru_cache

_DIR = os.path.join(os.path.dirname(__file__), "who_data")
DAYS_PER_MONTH = 30.4375
MAX_AGE_DAYS = 1856  # 60 months + a few days


@lru_cache(maxsize=None)
def _table(name: str) -> dict:
    """{sex: {key: (L, M, S)}} where key is age-days (int) or length-in-mm (int)."""
    out: dict = {1: {}, 2: {}}
    with open(os.path.join(_DIR, f"{name}.txt"), encoding="utf-8") as f:
        next(f)
        for line in f:
            parts = line.split("\t")
            sex = int(parts[0])
            key = parts[1]
            k = int(key) if name in ("weianthro", "lenanthro") else int(round(float(key) * 10))
            out[sex][k] = (float(parts[2]), float(parts[3]), float(parts[4]))
    return out


def _sex_code(sex: str) -> int:
    if sex not in ("M", "F"):
        raise ValueError("sex must be 'M' or 'F'")
    return 1 if sex == "M" else 2


def months_to_days(age_months: float) -> int:
    return int(round(age_months * DAYS_PER_MONTH))


def _z_raw(y: float, L: float, M: float, S: float) -> float:
    if abs(L) < 1e-9:
        return math.log(y / M) / S
    return ((y / M) ** L - 1.0) / (L * S)


def _sd(k: float, L: float, M: float, S: float) -> float:
    if abs(L) < 1e-9:
        return M * math.exp(S * k)
    return M * (1.0 + L * S * k) ** (1.0 / L)


def _z_restricted(y: float, L: float, M: float, S: float) -> float:
    z = _z_raw(y, L, M, S)
    if z > 3:
        sd3, sd2 = _sd(3, L, M, S), _sd(2, L, M, S)
        return 3 + (y - sd3) / (sd3 - sd2)
    if z < -3:
        sd3n, sd2n = _sd(-3, L, M, S), _sd(-2, L, M, S)
        return -3 + (y - sd3n) / (sd2n - sd3n)
    return z


def _lms_by_length(table: str, sex: int, length_cm: float):
    """Linear interpolation of LMS between 0.1 cm grid points."""
    mm = length_cm * 10
    lo, hi = int(math.floor(mm)), int(math.ceil(mm))
    t = _table(table)[sex]
    if lo not in t or hi not in t:
        return None
    if lo == hi:
        return t[lo]
    f = mm - lo
    return tuple(a + (b - a) * f for a, b in zip(t[lo], t[hi]))


def wfa(weight_kg: float, age_days: int, sex: str) -> float | None:
    if not 0 <= age_days <= MAX_AGE_DAYS or weight_kg <= 0:
        return None
    L, M, S = _table("weianthro")[_sex_code(sex)][age_days]
    return _z_restricted(weight_kg, L, M, S)


def hfa(height_cm: float, age_days: int, sex: str) -> float | None:
    if not 0 <= age_days <= MAX_AGE_DAYS or height_cm <= 0:
        return None
    L, M, S = _table("lenanthro")[_sex_code(sex)][age_days]
    return _z_raw(height_cm, L, M, S)


def wfh(weight_kg: float, height_cm: float, age_days: int, sex: str) -> float | None:
    if weight_kg <= 0 or height_cm <= 0 or age_days > MAX_AGE_DAYS:
        return None
    table = "wflanthro" if age_days < 731 else "wfhanthro"
    lms = _lms_by_length(table, _sex_code(sex), height_cm)
    if lms is None:
        return None
    return _z_restricted(weight_kg, *lms)


# Worker-facing bands. Wording is deliberately non-diagnostic.
BANDS = {
    "severe_low": "Below -3 SD: refer to the health centre",
    "moderate_low": "Between -3 and -2 SD: review with the supervisor",
    "normal": "Within the normal range (-2 to +2 SD)",
    "high": "Above +2 SD: review with the supervisor",
}


def band(z: float | None) -> str | None:
    if z is None:
        return None
    if z < -3:
        return "severe_low"
    if z < -2:
        return "moderate_low"
    if z > 2:
        return "high"
    return "normal"


@dataclass
class GrowthAssessment:
    age_days: int
    waz: float | None
    haz: float | None
    whz: float | None

    @property
    def bands(self) -> dict:
        return {"weight_for_age": band(self.waz), "height_for_age": band(self.haz),
                "weight_for_height": band(self.whz)}

    @property
    def overall(self) -> str:
        """'needs_review' if any computed indicator is outside -2..+2, 'normal' if all
        computed ones are inside, 'unknown' if nothing could be computed."""
        bs = [b for b in self.bands.values() if b]
        if not bs:
            return "unknown"
        return "normal" if all(b == "normal" for b in bs) else "needs_review"

    def to_dict(self) -> dict:
        r = lambda z: None if z is None else round(z, 2)
        return {"age_days": self.age_days, "waz": r(self.waz), "haz": r(self.haz),
                "whz": r(self.whz), "bands": self.bands, "overall": self.overall,
                "standard": "WHO Child Growth Standards 2006"}


def assess(age_months: float, sex: str, weight_kg: float | None = None,
           height_cm: float | None = None) -> GrowthAssessment:
    days = months_to_days(age_months)
    waz = wfa(weight_kg, days, sex) if weight_kg else None
    haz = hfa(height_cm, days, sex) if height_cm else None
    whz = wfh(weight_kg, height_cm, days, sex) if (weight_kg and height_cm) else None
    return GrowthAssessment(days, waz, haz, whz)
