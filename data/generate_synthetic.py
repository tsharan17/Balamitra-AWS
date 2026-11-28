"""Seeded synthetic data generator for the Balamitra demo.

EVERYTHING THIS PRODUCES IS FAKE. No real child, parent or centre data is used.

* Names are common Telangana given names (in English, Telugu and Hindi script),
  combined at random. Centres are named after real mandals of a district only to
  look plausible; the centre codes and all numbers are invented.
* Growth: height-for-age and weight-for-height z-scores are drawn from normal
  distributions with illustrative parameters (shifted below the WHO median, as is
  typical in surveys in India); they are NOT survey estimates. Measurements are
  converted back from z-scores with the WHO LMS tables, so they are internally
  consistent with the WHO standards.

Usage:
    python data/generate_synthetic.py            # writes data/synthetic/*.json, web/src/data/demo.json and the Android demo asset
    python data/generate_synthetic.py --seed 7
"""
from __future__ import annotations

import argparse
import json
import math
import os
import random
import sys
from collections import Counter
from datetime import date

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
sys.path.insert(0, os.path.join(ROOT, "backend", "src"))
from balamitra import who_lms  # noqa: E402

GIRLS = [("Sravya", "శ్రావ్య", "श्राव्या"), ("Harika", "హారిక", "हारिका"), ("Pranitha", "ప్రణీత", "प्रणीता"),
         ("Keerthana", "కీర్తన", "कीर्तना"), ("Sahithi", "సాహితి", "साहिती"), ("Bhavya", "భవ్య", "भव्या"),
         ("Deepika", "దీపిక", "दीपिका"), ("Manasa", "మానస", "मानसा"), ("Varshini", "వర్షిణి", "वर्षिणी"),
         ("Akshaya", "అక్షయ", "अक्षया"), ("Sindhu", "సింధు", "सिंधु"), ("Tejaswini", "తేజస్విని", "तेजस्विनी"),
         ("Navya", "నవ్య", "नव्या"), ("Hasini", "హాసిని", "हासिनी"), ("Mounika", "మౌనిక", "मौनिका")]
BOYS = [("Karthik", "కార్తీక్", "कार्तिक"), ("Vamshi", "వంశీ", "वंशी"), ("Charan", "చరణ్", "चरण"),
        ("Sai Teja", "సాయి తేజ", "साई तेजा"), ("Rohith", "రోహిత్", "रोहित"), ("Abhiram", "అభిరామ్", "अभिराम"),
        ("Manikanta", "మణికంఠ", "मणिकंठ"), ("Srikanth", "శ్రీకాంత్", "श्रीकांत"), ("Nikhil", "నిఖిల్", "निखिल"),
        ("Praneeth", "ప్రణీత్", "प्रणीत"), ("Harsha", "హర్ష", "हर्षा"), ("Vinay", "వినయ్", "विनय"),
        ("Akhil", "అఖిల్", "अखिल"), ("Tarun", "తరుణ్", "तरुण"), ("Sathvik", "సాత్విక్", "सात्विक")]
CAREGIVERS = [("Padma", "పద్మ", "पद्मा"), ("Swapna", "స్వప్న", "स्वप्ना"), ("Manjula", "మంజుల", "मंजुला"),
              ("Sunitha", "సునీత", "सुनीता"), ("Lavanya", "లావణ్య", "लावण्या"), ("Rajitha", "రజిత", "रजिता"),
              ("Kavitha", "కవిత", "कविता"), ("Saritha", "సరిత", "सरिता"), ("Anitha", "అనిత", "अनीता"),
              ("Madhavi", "మాధవి", "माधवी"), ("Shailaja", "శైలజ", "शैलजा"), ("Renuka", "రేణుక", "रेणुका")]

DISTRICT = "Ranga Reddy (synthetic)"
MANDALS = {"Shamshabad": "SHB", "Maheshwaram": "MHW", "Chevella": "CHV", "Ibrahimpatnam": "IBP"}
CENTRES_PER_MANDAL = 4

# Illustrative distribution parameters (NOT survey estimates).
HAZ_MEAN, HAZ_SD = -1.1, 1.15
WHZ_MEAN, WHZ_SD = -0.6, 1.05

DOMAINS = ["MOTOR", "LANGUAGE_COGNITIVE", "SOCIO_EMOTIONAL", "SELF_CARE"]
OBS_TEMPLATES = {
    "MOTOR": ["Stacked {n} blocks", "Ran and jumped in the yard", "Held a crayon with a full-hand grip",
              "Threaded {n} large beads", "Could not yet hop on one foot"],
    "LANGUAGE_COGNITIVE": ["Named {n} colours", "Joined the counting rhyme", "Did not answer when asked to name fruits",
                           "Sorted bottle caps by colour", "Said a 3-word sentence"],
    "SOCIO_EMOTIONAL": ["Shared toys with a friend", "Stayed alone during group play", "Cried when the mother left",
                        "Took turns in the ball game", "Helped a younger child"],
    "SELF_CARE": ["Washed hands without help", "Ate the meal alone", "Needed help to put on slippers",
                  "Kept the plate back after eating"],
}
FOODS = ["Rice", "Dal", "Egg", "Milk", "Banana", "Ragi malt", "Khichdi", "Upma", "Vegetables", "Roti"]


def from_z(z: float, L: float, M: float, S: float) -> float:
    if abs(L) < 1e-9:
        return M * math.exp(S * z)
    return M * (1 + L * S * z) ** (1 / L)


def make_child(rng: random.Random, idx: int, centre: str) -> dict:
    sex = rng.choice("MF")
    name = rng.choice(BOYS if sex == "M" else GIRLS)
    caregiver = rng.choice(CAREGIVERS)
    age_m = rng.randint(6, 59)
    days = who_lms.months_to_days(age_m)
    sexc = 1 if sex == "M" else 2

    haz = max(-4.5, min(3.0, rng.gauss(HAZ_MEAN, HAZ_SD)))
    L, M, S = who_lms._table("lenanthro")[sexc][days]
    height = round(from_z(haz, L, M, S), 1)
    table = "wflanthro" if days < 731 else "wfhanthro"
    lo, hi = (45.0, 110.0) if table == "wflanthro" else (65.0, 120.0)
    height = min(max(height, lo), hi)
    lms = who_lms._lms_by_length(table, sexc, height)
    whz = max(-4.0, min(3.0, rng.gauss(WHZ_MEAN, WHZ_SD)))
    weight = round(from_z(whz, *lms), 1)

    a = who_lms.assess(age_m, sex, weight, height)
    history = []
    for k in range(rng.randint(3, 6)):
        dom = rng.choice(DOMAINS)
        history.append({
            "days_ago": 7 * (k + 1) + rng.randint(0, 4),
            "foods": sorted(rng.sample(FOODS, rng.randint(1, 3))),
            "observation": rng.choice(OBS_TEMPLATES[dom]).format(n=rng.randint(2, 6)),
            "domain": dom,
        })
    return {
        "pid": f"p_{rng.getrandbits(32):08x}",
        "centre_id": centre,
        "names": {"en": name[0], "te": name[1], "hi": name[2]},
        "caregiver": {"en": caregiver[0], "te": caregiver[1], "hi": caregiver[2]},
        "sex": sex,
        "age_months": age_m,
        "weight_kg": weight,
        "height_cm": height,
        "growth": a.to_dict(),
        "history": sorted(history, key=lambda h: -h["days_ago"]),
    }


def aggregate(children: list[dict]) -> dict:
    out = {"children": len(children)}
    for ind, key in (("weight_for_age", "waz"), ("height_for_age", "haz"), ("weight_for_height", "whz")):
        c = Counter(ch["growth"]["bands"][ind] or "missing" for ch in children)
        out[key] = {b: c.get(b, 0) for b in ("severe_low", "moderate_low", "normal", "high", "missing")}
    dom = Counter(h["domain"] for ch in children for h in ch["history"])
    out["observations_by_domain"] = {d: dom.get(d, 0) for d in DOMAINS}
    out["observations"] = sum(out["observations_by_domain"].values())
    return out


def main() -> None:
    ap = argparse.ArgumentParser()
    ap.add_argument("--seed", type=int, default=2026)
    args = ap.parse_args()
    rng = random.Random(args.seed)
    period = date.today().strftime("%Y-%m")

    centres, all_children = [], []
    for mandal, code in MANDALS.items():
        for i in range(1, CENTRES_PER_MANDAL + 1):
            cid = f"AWC-{code}-{i:02d}"
            kids = [make_child(rng, j, cid) for j in range(rng.randint(14, 32))]
            all_children += kids
            centres.append({"centre_id": cid, "mandal": mandal, "district": DISTRICT,
                            "period": period, "counts": aggregate(kids)})

    out_dir = os.path.join(ROOT, "data", "synthetic")
    os.makedirs(out_dir, exist_ok=True)
    meta = {"synthetic": True, "seed": args.seed, "generator": "data/generate_synthetic.py",
            "note": "All records are fake. Not survey data."}
    with open(os.path.join(out_dir, "centre_aggregates.json"), "w", encoding="utf-8") as f:
        json.dump({**meta, "centres": centres}, f, ensure_ascii=False, indent=1)
    with open(os.path.join(out_dir, "children.json"), "w", encoding="utf-8") as f:
        json.dump({**meta, "children": all_children}, f, ensure_ascii=False, indent=1)

    # Demo roster for the web app: the first centre's children, max 8, with history.
    demo_centre = centres[0]["centre_id"]
    demo = [c for c in all_children if c["centre_id"] == demo_centre][:8]
    with open(os.path.join(ROOT, "web", "src", "data", "demo.json"), "w", encoding="utf-8") as f:
        json.dump({**meta, "centre_id": demo_centre, "children": demo}, f, ensure_ascii=False, indent=1)
    # Demo roster for the Android app: the whole first centre (matches the demo worker's centre).
    android_assets = os.path.join(ROOT, "android", "app", "src", "main", "assets")
    os.makedirs(android_assets, exist_ok=True)
    centre_kids = [c for c in all_children if c["centre_id"] == demo_centre]
    with open(os.path.join(android_assets, "demo_children.json"), "w", encoding="utf-8") as f:
        json.dump({**meta, "centre_id": demo_centre, "children": centre_kids}, f, ensure_ascii=False, indent=1)

    bands = Counter(c["growth"]["overall"] for c in all_children)
    print(f"{len(centres)} centres, {len(all_children)} synthetic children; overall bands {dict(bands)}")


if __name__ == "__main__":
    main()
