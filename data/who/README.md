# WHO Child Growth Standards: LMS tables

These files hold the L, M and S parameters of the **WHO Child Growth Standards (2006)** for children aged 0–60 months, by sex (1 = boy, 2 = girl).

| File | Indicator | Key column |
|---|---|---|
| `weianthro.txt` | Weight-for-age | age in days (0–1856) |
| `lenanthro.txt` | Length/height-for-age | age in days; `loh` = L (length, <731 days) or H (height) |
| `wflanthro.txt` | Weight-for-length (under 24 months) | length in cm, 45–110, 0.1 cm steps |
| `wfhanthro.txt` | Weight-for-height (24–60 months) | height in cm, 65–120, 0.1 cm steps |

## Source

- Standard: WHO Multicentre Growth Reference Study Group. *WHO Child Growth Standards: Length/height-for-age, weight-for-age, weight-for-length, weight-for-height and body mass index-for-age: Methods and development.* Geneva: World Health Organization, 2006.
- Files: copied unchanged from the WHO `anthro` R package, `data-raw/growthstandards/`, https://github.com/WorldHealthOrganization/anthro (package licensed GPL-3). Downloaded 28 Nov 2026.

The same files are used by:
- `backend/src/balamitra/who_data/` (Python, Lambda), and
- `android/app/src/main/resources/who/` (Kotlin, on-device).

## Method

z-scores are computed with the LMS formula and, for weight-based indicators, the WHO "restricted" adjustment beyond ±3 SD, as in WHO Anthro. Tests in `backend/tests/test_who_lms.py` and the Android unit tests check the code against values from the WHO published z-score tables.
