# Balamitra on AWS

A privacy-first assistant for Anganwadi workers. Speak an observation about a child in Telugu, Hindi or English and get a structured record, a WHO growth check, a pattern across past notes with a play activity, and a message for the parent. The child's identity never leaves the phone.

Built for the Techfest 2026-27 Campus to Cloud Hackathon (sponsored by AWS) by **Sharan Tangalapally** and **Alle Nithya Hasini** (VNR VJIET).

- **Live web app:** https://main.d2h4jjnb2ynnns.amplifyapp.com
- **API:** `https://a300xnr3u7.execute-api.ap-southeast-2.amazonaws.com`
- **Android APK:** [Releases](https://github.com/tsharan17/Balamitra-AWS/releases)

> **All data is synthetic.** No real children, parents, workers or centres are used anywhere.

## What it does

| Feature | How |
|---|---|
| Voice note to structured record | On-device de-identification, then Amazon Bedrock (Gemma 3 27B) via `POST /v1/observations/extract`. JSON is validated; a weight or height is kept only if its number is in the note. |
| WHO growth check | Weight-for-age, height-for-age, weight-for-height z-scores from the WHO Child Growth Standards 2006 LMS tables, in the Python backend and the Kotlin app, with tests against WHO reference values. |
| Connect the dots | `POST /v1/insights/connect-dots`: patterns that cite numbered past observations, one activity plus alternatives; the worker chooses DO / CHANGE / SKIP. |
| Parent message | `POST /v1/explanations/parent` in en/te/hi with a non-diagnostic guardrail; real text-to-speech on Android. |
| Supervisor dashboard | Cognito sign-in (`supervisor` group); centre and mandal counts by WHO band with "<5" small-count suppression. |
| Offline | A keyword rule-based fallback, clearly labelled. Every result says which engine made it. |
| Sync | WorkManager sends monthly centre counts only (`worker` group). |

## Docs

- [Idea brief](docs/IDEA_BRIEF.md)
- [Build summary](docs/BUILD_SUMMARY.md)
- [Architecture](docs/ARCHITECTURE.md) (Mermaid diagram)
- [Privacy and Indian law](docs/PRIVACY.md) (DPDP Act 2023 / Rules 2025, Aadhaar Act s.29(4), IT Act; not legal advice)
- [Demo script](docs/DEMO_SCRIPT.md)
- [Costs](docs/COSTS.md)

## AWS services

Amazon Bedrock, AWS Lambda, Amazon API Gateway (HTTP API), Amazon DynamoDB, Amazon Cognito, AWS Amplify Hosting, Amazon CloudWatch, Amazon SNS, AWS CloudFormation / SAM. Region: ap-southeast-2 (Sydney).

## Repository layout

```
android/   Kotlin / Compose app: SQLCipher DB, WHO z-scores, de-identification, cloud client, sync
backend/   SAM template, Lambda handlers, shared libs, pytest tests
web/       React + Vite + TypeScript worker app and supervisor dashboard
data/      Seeded synthetic data generator (feeds web, Android and the dashboard)
scripts/   deploy.sh, deploy-web.sh, seed.sh, create-demo-users.sh, teardown.sh
docs/      Submission documents
```

## Tests

```bash
cd backend && python -m pytest -q          # 70 tests
cd web && npm install && npm test          # 12 tests
```

Android JVM tests and the APK build run on GitHub Actions (`.github/workflows/android.yml`); a `v*` tag publishes the APK to Releases.

## Deploy your own

Requires AWS CLI v2 signed in with `aws login` (short-lived credentials, nothing written to disk), AWS SAM CLI, Python 3 and Node 20+.

```bash
bash scripts/deploy.sh                 # backend
bash scripts/seed.sh                   # synthetic dashboard aggregates
bash scripts/create-demo-users.sh      # one demo user per role; passwords printed to your terminal only
bash scripts/deploy-web.sh             # web app to Amplify Hosting
bash scripts/teardown.sh               # delete everything
```

`REGION` defaults to `ap-southeast-2`; set `REGION=ap-south-1` for Mumbai on an account that allows it.

## Try it

- **Web:** open the live URL, pick a child, tap a sample note or type one. The panel shows exactly what is sent.
- **Dashboard:** sign in with the demo supervisor account (ask the team; credentials are not in this repo).
- **Android:** install the APK, choose **Demo mode** on the login screen. Use the status chip in the header to force offline and see the fallback.

## Limits

Prototype only. It does not diagnose and is not connected to Poshan Tracker or any government system. Secondary suppression does not yet cover subtraction across rows; name masking depends on the roster. The Telugu and Hindi wording needs native-speaker review. See [PRIVACY.md](docs/PRIVACY.md).

## License

MIT, see [LICENSE](LICENSE). WHO growth reference tables in `backend/src/balamitra/who_data/` and `android/app/src/main/resources/who/` come from the WHO Child Growth Standards; see the note in [BUILD_SUMMARY.md](docs/BUILD_SUMMARY.md).

## Credits

Built on the original **Balamitra** Android app by Alle Nithya Hasini and team: https://github.com/nithyahasinialle-rgb/Balamitra. The Android code in `android/` was imported from that repository and corrected and extended here.
