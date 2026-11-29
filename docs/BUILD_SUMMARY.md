# Build summary

**Team:** Sharan Tangalapally, Alle Nithya Hasini (VNR VJIET)
**Team ID:** TM-7BFF72E32EA

What we built for the Campus to Cloud Hackathon, what changed from the original Balamitra app, and how it was tested.

## Starting point

The original Balamitra Android app (https://github.com/nithyahasinialle-rgb/Balamitra) had a good worker-centred design, but many of its "AI" results were hard-coded. Before building anything new, we removed every claim the code did not back up:

| Removed or replaced | Why |
|---|---|
| "Gemma / IndicBERT on-device", "IndicConformer", a fixed `sttLatencyMs = 380` | No such models ran in the app. Now the real cloud model id and measured latency are shown. |
| Keyword parser presented as on-device AI | Kept, renamed `OfflineRuleBasedParser`, and labelled "Offline rule-based fallback (keyword matching, no AI)". |
| Four hard-coded children, a fixed `heightCm = 94.0`, canned connect-the-dots and parent texts | Replaced with a seeded synthetic roster and real computation (cloud LLM, or labelled offline rules). |
| Camera "AI activity verifier" | Did no computer vision. Removed, along with the CAMERA permission. |
| "44.9 MB saved", "0.62 KB synced to State ICDS server" | Invented. Data used is now measured by the API client; sync goes to our own API and says what happened. |
| Aadhaar last-4 field, prefilled PIN 1234, real place names | Removed; Demo mode is an explicit button; centre names are synthetic. |

## What we built

**Backend (AWS SAM, Python 3.12, arm64)**
- Five Lambda functions behind an API Gateway HTTP API: extract, parent message, connect-the-dots, sync aggregates, dashboard.
- Amazon Bedrock (Gemma 3 27B, Converse API). Output is parsed as JSON and validated against a schema; measurements are dropped unless their number appears in the note; on Bedrock errors the API returns 503 so clients fall back.
- Parent-message guardrail in English, Telugu and Hindi; unsafe text is replaced by a safe template.
- WHO Child Growth Standards 2006 z-scores (WFA, HFA, WFL/WFH) with the WHO LMS method and the restricted-tail rule for weight indicators.
- DynamoDB table of monthly centre counts; dashboard applies small-count suppression ("<5").
- Cognito user pool, admin-created users only, groups `worker` and `supervisor`; the centre comes from the token.
- Logs contain request id, route, status and latency only. 14-day retention, error alarms, throttling and reserved concurrency as cost guards.

**Web app (React, Vite, TypeScript, on Amplify Hosting)**
- Worker flow: pick a synthetic child, speak or type, see the masked text that will be sent, get the record, WHO gauges, connect-the-dots with evidence numbers and DO / CHANGE / SKIP, and a parent message.
- Supervisor dashboard: Cognito sign-in, period and indicator selectors, mandal filter, centre x WHO band matrix with suppressed cells shown hatched.
- Status colours always come with an icon and a text label.

**Android app (Kotlin, Jetpack Compose)**
- SQLCipher-encrypted Room database, passphrase protected by an Android Keystore key; old plaintext DB migrated; a real Room migration drops Aadhaar.
- `allowBackup="false"` and backup / data-extraction rules that exclude everything.
- On-device de-identification (port of the Python version) before every cloud call; names restored only on the phone.
- OkHttp cloud client; cloud first when online, labelled offline fallback otherwise; a header switch forces offline for demos.
- Cognito sign-in or Demo mode; WorkManager sync of centre counts every 12 hours for worker accounts.
- Home priorities computed from WHO flags and observation gaps; de-identified CSV export with z-scores; real text-to-speech for parent messages.

**Data**
- `data/generate_synthetic.py` makes every demo record (web roster, Android roster, dashboard aggregates) from a fixed seed, so reruns produce identical files.

## Tests

| Suite | Count | Covers |
|---|---|---|
| Backend pytest | 70 | WHO z-scores vs WHO reference values, de-identification, guardrail, JSON validation, handlers (Bedrock mocked), aggregates and suppression |
| Web vitest | 12 | Auth token parsing, de-identification, synthetic roster mapping |
| Android JVM (GitHub Actions) | 38 | WHO z-scores (same reference values as Python), de-identification, centre aggregates, demo seed (synthetic flag, no Aadhaar), offline parser, connect-the-dots evidence |

The Android build and tests run in GitHub Actions on every push; a `v*` tag publishes `balamitra-debug.apk` to Releases.

## AWS services used, and why

Region ap-southeast-2 (Sydney): our Free plan account only allows this region; see PRIVACY.md for why that is acceptable here.

| Service | What it does here | Why this service |
|---|---|---|
| **Amazon Bedrock** (Gemma 3 27B, Converse API) | Turns masked notes into records, finds patterns across observations, writes parent messages | A capable multilingual model (Telugu, Hindi, English) with no GPUs to run; pay per token; prompts are not stored or used for training |
| **AWS Lambda** (Python 3.12, arm64) | Five small functions: extract, parent, connect-dots, sync, dashboard | Costs nothing when idle; arm64 is cheaper; reserved concurrency caps spend |
| **Amazon API Gateway** (HTTP API) | One HTTPS API with throttling, CORS locked to our site, and JWT checks | Cheaper and simpler than REST APIs; a built-in Cognito JWT authorizer means no auth code in Lambda |
| **Amazon DynamoDB** (on-demand) | Stores monthly centre counts only | Serverless, pay per request, encrypted at rest by default; our data is a simple key-value shape (centre, month) |
| **Amazon Cognito** | Worker and supervisor accounts, groups, centre attribute in the token | Managed sign-in with groups, so the server takes the centre from the token instead of trusting the request |
| **AWS Amplify Hosting** | Serves the React web app over HTTPS | One command deploys a static site with a CDN and HTTPS |
| **Amazon CloudWatch** | Access logs (request id, route, status, latency only) and error alarms | Lets us run the system without ever logging children's data |
| **Amazon SNS** | Sends alarm notifications | Standard alarm target, encrypted with KMS |
| **AWS CloudFormation / SAM** | Everything above is defined in one template | Repeatable deploy and one-command teardown |

## Known limits

- Secondary suppression covers one group at a time, not subtraction across rows or months.
- Name masking depends on the roster and known patterns.
- Speech recognition uses the platform recogniser, which may use a cloud service when online.
- The Telugu and Hindi texts need review by native speakers who work with Anganwadis.
- Not tested with real workers; not connected to Poshan Tracker.

## Licences and sources

- Our code: MIT (see `LICENSE`). The imported Android code comes from the original Balamitra repository by Alle Nithya Hasini and team, used with the team's agreement.
- WHO LMS tables: from the WHO `anthro` R package (GPL-3), see `data/who/README.md`. They are reference data files kept unchanged in their own folders.
- NFHS-5 and NFHS-6 figures: Ministry of Health and Family Welfare / IIPS fact sheets.
