# Architecture

Region: **ap-southeast-2 (Sydney)**. The AWS account's organisation policy allows only this region (see "Why Sydney" in [PRIVACY.md](PRIVACY.md)).

```mermaid
flowchart LR
    subgraph Phone["Android app / web app (worker)"]
        STT["Speech to text<br/>(Android recogniser / browser)"]
        DEID["On-device de-identification<br/>names -> &lt;CHILD&gt; / &lt;PERSON&gt;, numbers removed"]
        DB[("Encrypted local DB<br/>SQLCipher, key in Android Keystore")]
        WHO["WHO 2006 LMS z-scores"]
        OFF["Offline rule-based fallback<br/>(labelled, no AI)"]
        STT --> DEID
        DB --> WHO
    end

    subgraph AWS["AWS, ap-southeast-2"]
        APIGW["API Gateway HTTP API<br/>throttle 5 rps, burst 10<br/>CORS: Amplify origin only"]
        L1["Lambda extract"]
        L2["Lambda parent<br/>+ guardrail"]
        L3["Lambda connect-dots"]
        L4["Lambda sync aggregates"]
        L5["Lambda dashboard<br/>(&lt;5 suppression)"]
        BR["Amazon Bedrock<br/>Gemma 3 27B (Converse API)"]
        DDB[("DynamoDB<br/>centre x month counts<br/>SSE encrypted")]
        COG["Cognito user pool<br/>groups: worker, supervisor"]
        CW["CloudWatch<br/>request id, route, status, latency only<br/>+ error alarms"]
        AMP["Amplify Hosting<br/>React web app"]
    end

    DEID -- "masked text, random id, age, sex" --> APIGW
    DEID -. "offline / model down" .-> OFF
    APIGW --> L1 & L2 & L3
    L1 & L2 & L3 --> BR
    DB -- "monthly centre counts" --> L4
    APIGW -- "JWT (worker)" --> L4
    APIGW -- "JWT (supervisor)" --> L5
    L4 --> DDB
    L5 --> DDB
    COG -. "issues JWT" .-> APIGW
    APIGW --> CW
    AMP -. "serves" .-> Phone
```

## Endpoints

| Method and path | Auth | What it does |
|---|---|---|
| `POST /v1/observations/extract` | none (de-identified input only) | Masked note -> foods, weight, height, observations, domain. JSON is schema-checked; a measurement is kept only if its number appears in the note. Returns 503 when Bedrock is unavailable, and the client falls back. |
| `POST /v1/explanations/parent` | none | Record -> parent message and home tip in en/te/hi. A guardrail rejects diagnostic or alarming wording and falls back to a safe template. |
| `POST /v1/insights/connect-dots` | none | Up to 12 recent observations -> patterns, each citing evidence numbers, plus one activity and alternatives (DO / CHANGE / SKIP). |
| `POST /v1/sync/aggregates` | Cognito JWT, `worker` group | Stores one month of centre-level counts. The centre comes from the token, not the request. |
| `GET /v1/dashboard/aggregates` | Cognito JWT, `supervisor` group | Returns centre and mandal counts with small-count suppression. |

## Data flow for one observation

1. The worker speaks; the platform speech recogniser returns text.
2. On the phone, the child's name (all scripts we know), the roster's other names and parents' names are replaced; phone, Aadhaar-like and other long numbers are removed.
3. Online: the masked text plus a random id, age in months and sex go to `/extract`. Bedrock returns JSON; Lambda validates it and returns it. Nothing is stored server-side and bodies are never logged.
4. Offline or on error: the rule-based parser runs on the phone. The result is labelled "Offline rule-based fallback".
5. The app puts the name back, computes WHO z-scores, and shows the draft. The worker edits and saves into the encrypted database.
6. Every 12 hours (WorkManager, only when online and a worker is signed in) the phone sends that month's centre counts: children per WHO band per indicator, and observations per development domain.

## Components in this repo

| Path | What |
|---|---|
| `backend/template.yaml` | SAM template: HTTP API, 5 Lambdas (Python 3.12, arm64), DynamoDB, Cognito, log groups (14 days), alarms |
| `backend/src/balamitra/` | `deidentify`, `guardrail`, `llm` (Bedrock Converse), `validate`, `who_lms`, `aggregates` |
| `backend/tests/` | pytest suite |
| `web/` | React + Vite + TypeScript, deployed to Amplify Hosting |
| `android/` | Kotlin / Jetpack Compose app, Room + SQLCipher, OkHttp, WorkManager |
| `data/generate_synthetic.py` | Seeded generator for all demo data (web, Android, dashboard) |
| `scripts/` | `deploy.sh`, `deploy-web.sh`, `seed.sh`, `create-demo-users.sh`, `teardown.sh` |

## Guardrails on cost and abuse

- Each LLM Lambda has reserved concurrency 3; the API throttles at 5 requests per second (burst 10).
- Bedrock calls use `maxTokens` 400 and temperature 0.2.
- Log groups keep 14 days. Alarms fire on Lambda errors and API 5xx.
