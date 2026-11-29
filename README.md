<div align="center">

<img src="web/public/logo.png" alt="Balamitra logo" width="96">

# Balamitra · బాలమిత్ర

**A voice assistant for Anganwadi workers, built on AWS.**<br>
Speak one sentence about a child and get a checked record, a WHO growth check, one next step and a message for the parent.<br>
The child's name never leaves the phone.

[![Live demo](https://img.shields.io/badge/Live_demo-Amplify-f5b041?style=for-the-badge)](https://main.d2h4jjnb2ynnns.amplifyapp.com)
[![Download APK](https://img.shields.io/badge/Android_APK-v1.0.0-1c1c1c?style=for-the-badge&logo=android&logoColor=white)](https://github.com/tsharan17/Balamitra-AWS/releases/latest/download/balamitra-debug.apk)

[![Android build](https://github.com/tsharan17/Balamitra-AWS/actions/workflows/android.yml/badge.svg)](https://github.com/tsharan17/Balamitra-AWS/actions/workflows/android.yml)
![Tests](https://img.shields.io/badge/tests-120_passing-2e7d32)
![Amazon Bedrock](https://img.shields.io/badge/Amazon_Bedrock-Gemma_3_27B-232f3e)
![Serverless](https://img.shields.io/badge/AWS-serverless-232f3e)
[![License: MIT](https://img.shields.io/badge/license-MIT-blue)](LICENSE)

**Techfest 2026-27 · Campus to Cloud Hackathon sponsored by AWS**<br>
Sharan Tangalapally · Alle Nithya Hasini · VNR VJIET<br>
Team ID: `TM-7BFF72E32EA`

[Idea brief](docs/IDEA_BRIEF.md) · [Build summary](docs/BUILD_SUMMARY.md) · [Architecture](docs/ARCHITECTURE.md) · [Privacy](docs/PRIVACY.md) · [Costs](docs/COSTS.md)

</div>

<br>

<p align="center"><img src="docs/images/home.png" alt="Balamitra home page on the live site" width="900"></p>

> [!NOTE]
> **All data is synthetic.** No real children, parents, workers or centres are used anywhere: not in this repo, the app or the cloud.

## The problem

India has **13.31 lakh Anganwadi workers** serving **8.94 crore** people ([PIB, July 2026](https://pib.gov.in/FactsheetDetails.aspx?Id=150905)). They weigh and measure children, serve meals, run play activities and talk to parents, and most of it is written in registers or long app forms.

The records exist, but nobody connects them over time, so a child who is slowly falling behind is easy to miss. In NFHS-6 (2023-24), **29.3%** of children under five in India are stunted and **19.0%** are wasted ([fact sheet](https://www.nfhsiips.in/nfhsuser/assets/National%20Family%20Health%20Survey%20%28NFHS-6%29%202023-2024%20Fact%20Sheets.pdf)).

## How it works

| | Step | What happens |
|:-:|---|---|
| 🎙️ | **Speak** | The worker says one sentence in Telugu, Hindi or English. |
| 🔒 | **Mask** | On the phone, names become `<CHILD>` / `<PERSON>` and phone or ID numbers are removed. |
| ☁️ | **Record** | Gemma 3 27B on Amazon Bedrock turns the note into foods, measurements and observations. A measurement is kept only if it was said. |
| 📏 | **Check** | Weight-for-age, height-for-age and weight-for-height z-scores from the WHO Child Growth Standards, computed by tested code, not the AI. |
| 🧩 | **Connect the dots** | Patterns across the child's last few notes, each citing its evidence, and one play activity. The worker chooses do, change or skip. |
| 💬 | **Tell the parent** | A short message in the parent's language with one home tip. A guardrail blocks medical or alarming words. |
| 📊 | **Supervise** | Counts per centre by WHO band. Any count under 5 is shown as "<5". |

<table>
  <tr>
    <td align="center" valign="top" width="25%"><img src="docs/images/mask.png" alt="Masked text that leaves the device"><br><sub><b>Masked on the phone</b><br>exactly what is sent</sub></td>
    <td align="center" valign="top" width="25%"><img src="docs/images/record.png" alt="Structured record from Amazon Bedrock"><br><sub><b>Record from Bedrock</b><br>model and latency shown</sub></td>
    <td align="center" valign="top" width="25%"><img src="docs/images/connect-the-dots.png" alt="Connect the dots with evidence numbers"><br><sub><b>Connect the dots</b><br>evidence cited, worker decides</sub></td>
    <td align="center" valign="top" width="25%"><img src="docs/images/parent.png" alt="Parent message in Telugu"><br><sub><b>Parent message</b><br>name restored on the device</sub></td>
  </tr>
</table>

<p align="center"><img src="docs/images/dashboard.png" alt="Supervisor dashboard with small counts hidden" width="900"><br><sub><b>Supervisor dashboard:</b> children per WHO band by area, counts under 5 hidden (synthetic data)</sub></p>

## Built on AWS

```mermaid
flowchart LR
    W["Worker app<br/>Android / web<br/>masks names on device"] -- "masked text, random id, age, sex" --> API
    S["Supervisor<br/>web dashboard"] -- "Cognito JWT" --> API
    subgraph AWS["AWS, ap-southeast-2"]
        API["API Gateway<br/>HTTP API"] --> L["5 Lambda functions<br/>Python 3.12, arm64"]
        L --> BR["Amazon Bedrock<br/>Gemma 3 27B"]
        L --> DB[("DynamoDB<br/>centre and month counts only")]
        COG["Cognito"] -. "JWT" .-> API
        L -.-> CW["CloudWatch<br/>ids, status, latency only"]
        AMP["Amplify Hosting"]
    end
    AMP -. "serves web app" .-> W
```

| Service | Why we use it |
|---|---|
| **Amazon Bedrock** | A multilingual model (Telugu, Hindi, English) with no GPUs to run; pay per token |
| **AWS Lambda** | Five small functions that cost nothing when idle; reserved concurrency caps spend |
| **Amazon API Gateway** | One HTTPS API with throttling, CORS locked to our site and a built-in JWT check |
| **Amazon DynamoDB** | Stores only monthly counts per centre, never a child record |
| **Amazon Cognito** | Worker and supervisor accounts; the centre comes from the token, not the request |
| **AWS Amplify Hosting** | Serves the React web app over HTTPS |
| **CloudWatch, SNS, SAM** | Logs without any child data, error alarms, and one template to deploy or tear down |

More in [ARCHITECTURE.md](docs/ARCHITECTURE.md) and [COSTS.md](docs/COSTS.md) (about $0.01 per worker per day in model costs).

## Privacy by design

- 🔒 The child's name never leaves the phone. It is masked before every cloud call and put back on the device.
- 🗄️ The cloud stores no per-child data, only counts per centre per month.
- 🚫 No Aadhaar, no photos, no location. The Android database is encrypted (SQLCipher, key in Android Keystore) and excluded from backups.
- 📝 Logs hold only request id, route, status and latency, never the note.

Details, including how this maps to the DPDP Act 2023: [PRIVACY.md](docs/PRIVACY.md).

## Try it

| | How |
|---|---|
| 🌐 **Web** | Open the [live demo](https://main.d2h4jjnb2ynnns.amplifyapp.com) → **Worker demo** → pick a child → tap a sample note or type one. The panel shows exactly what is sent. |
| 📱 **Android** | Install the [APK](https://github.com/tsharan17/Balamitra-AWS/releases/latest/download/balamitra-debug.apk) → tap **Demo mode**. Use the status chip in the header to force offline and see the labelled fallback. |
| 📊 **Dashboard** | Sign in with the demo supervisor account (ask the team; credentials are not in this repo). |

## Tested

| Suite | Tests | Covers |
|---|:-:|---|
| Backend (pytest) | 70 | WHO z-scores against WHO reference values, masking, guardrail, JSON validation, handlers, small-count suppression |
| Web (vitest) | 12 | Sign-in token parsing, masking, synthetic roster |
| Android (JVM, on GitHub Actions) | 38 | WHO z-scores, masking, centre counts, demo seed, offline parser, connect-the-dots evidence |

```bash
cd backend && python -m pytest -q      # 70 passed
cd web && npm install && npm test      # 12 passed
```

The Android build and tests run on every push; a `v*` tag publishes the APK to [Releases](https://github.com/tsharan17/Balamitra-AWS/releases).

## Run it yourself

Needs AWS CLI v2 signed in with `aws login`, AWS SAM CLI, Python 3 and Node 20+.

```bash
bash scripts/deploy.sh                 # backend (SAM)
bash scripts/seed.sh                   # synthetic dashboard data
bash scripts/create-demo-users.sh      # one demo user per role; passwords printed to your terminal only
bash scripts/deploy-web.sh             # web app to Amplify Hosting
bash scripts/teardown.sh               # delete everything
```

`REGION` defaults to `ap-southeast-2`.

## Repository

```
android/   Kotlin + Jetpack Compose app: encrypted DB, WHO z-scores, masking, cloud client, sync
backend/   SAM template, Lambda handlers, shared library, pytest suite
web/       React + Vite + TypeScript: worker demo and supervisor dashboard
data/      Seeded synthetic data generator and WHO reference tables
scripts/   Deploy, seed, demo users, teardown
docs/      Idea brief, build summary, architecture, privacy, costs, demo script
```

## License

[MIT](LICENSE). The WHO growth tables are reference data from the WHO `anthro` package, kept unchanged ([data/who/README.md](data/who/README.md)). The Android app started from the original [Balamitra](https://github.com/nithyahasinialle-rgb/Balamitra) repository by Alle Nithya Hasini and team.
