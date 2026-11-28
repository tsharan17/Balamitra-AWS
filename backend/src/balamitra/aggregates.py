"""Centre-level aggregates and small-count suppression.

The cloud only ever stores counts per Anganwadi centre and month. Before counts
are shown, every cell with a value under 5 is replaced by "<5" (primary
suppression). If a group then has exactly one suppressed cell, the smallest other
cell is suppressed too (secondary suppression), so the hidden value cannot be
worked out by subtracting from the total.
"""
from __future__ import annotations

import re

from .http import BadRequest

THRESHOLD = 5
SUPPRESSED = "<5"
BANDS = ("severe_low", "moderate_low", "normal", "high", "missing")
INDICATORS = ("waz", "haz", "whz")
DOMAINS = ("MOTOR", "LANGUAGE_COGNITIVE", "SOCIO_EMOTIONAL", "SELF_CARE")
MAX_COUNT = 10000
PERIOD_RE = re.compile(r"^20\d\d-(0[1-9]|1[0-2])$")
CENTRE_RE = re.compile(r"^AWC-[A-Z]{3}-\d{2}$")


def _count(v, where: str) -> int:
    if isinstance(v, bool) or not isinstance(v, int) or not 0 <= v <= MAX_COUNT:
        raise BadRequest(f"{where} must be an integer 0-{MAX_COUNT}")
    return v


def validate_period(period) -> str:
    if not isinstance(period, str) or not PERIOD_RE.match(period):
        raise BadRequest("period must look like YYYY-MM")
    return period


def validate_counts(c: dict) -> dict:
    if not isinstance(c, dict):
        raise BadRequest("counts must be an object")
    out = {"children": _count(c.get("children"), "counts.children")}
    for ind in INDICATORS:
        group = c.get(ind) or {}
        if not isinstance(group, dict):
            raise BadRequest(f"counts.{ind} must be an object")
        out[ind] = {b: _count(group.get(b, 0), f"counts.{ind}.{b}") for b in BANDS}
        if sum(out[ind].values()) != out["children"]:
            raise BadRequest(f"counts.{ind} must add up to counts.children")
    dom = c.get("observations_by_domain") or {}
    out["observations_by_domain"] = {d: _count(dom.get(d, 0), f"counts.observations_by_domain.{d}") for d in DOMAINS}
    out["observations"] = sum(out["observations_by_domain"].values())
    return out


def add(a: dict, b: dict) -> dict:
    """Sum two counts dicts (same shape)."""
    out = {}
    for k in set(a) | set(b):
        va, vb = a.get(k, 0), b.get(k, 0)
        out[k] = add(va or {}, vb or {}) if isinstance(va, dict) or isinstance(vb, dict) else (va or 0) + (vb or 0)
    return out


def suppress_group(group: dict) -> dict:
    """Suppress one group of cells that share a published total."""
    out = {k: (SUPPRESSED if v < THRESHOLD else v) for k, v in group.items()}
    hidden = [k for k, v in out.items() if v == SUPPRESSED]
    if len(hidden) == 1:
        visible = sorted((v, k) for k, v in group.items() if out[k] != SUPPRESSED)
        if visible:
            out[visible[0][1]] = SUPPRESSED
    return out


def suppress(counts: dict) -> dict:
    """Apply suppression to a full counts dict for display."""
    total = counts.get("children", 0)
    out = {"children": SUPPRESSED if total < THRESHOLD else total}
    for ind in INDICATORS:
        out[ind] = suppress_group(counts.get(ind, {}))
    out["observations_by_domain"] = suppress_group(counts.get("observations_by_domain", {}))
    obs = counts.get("observations", 0)
    out["observations"] = SUPPRESSED if obs < THRESHOLD else obs
    return out


def dashboard_view(items: list[dict]) -> dict:
    """items: stored rows {centre_id, mandal, district, period, counts}."""
    centres, mandals, district = [], {}, {}
    for it in sorted(items, key=lambda x: (x.get("mandal", ""), x["centre_id"])):
        c = it["counts"]
        centres.append({"centre_id": it["centre_id"], "mandal": it.get("mandal"),
                        "period": it["period"], "counts": suppress(c)})
        m = it.get("mandal") or "Unknown"
        mandals[m] = add(mandals.get(m, {}), c)
        district = add(district, c)
    return {
        "centres": centres,
        "mandals": [{"mandal": m, "centres": sum(1 for x in items if (x.get("mandal") or "Unknown") == m),
                     "counts": suppress(c)} for m, c in sorted(mandals.items())],
        "total": suppress(district) if items else None,
        "suppression": {"threshold": THRESHOLD, "rule": "cells under 5 shown as '<5'; one extra cell hidden when only one would be"},
    }
