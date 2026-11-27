# Balamitra on AWS

A privacy-first assistant for Anganwadi workers: speak an observation about a child in Telugu, Hindi or English and get a structured record, a play activity and a message for the parent. The child's identity never leaves the phone.

Built for the Techfest 2026-27 Campus to Cloud Hackathon (sponsored by AWS) by **Sharan Tangalapally** and **Alle Nithya Hasini** (VNR VJIET).

- **Live demo:** https://main.d2h4jjnb2ynnns.amplifyapp.com (synthetic data only)
- **API:** `https://a300xnr3u7.execute-api.ap-southeast-2.amazonaws.com`

> Work in progress for the 30 Nov 2026 submission. This README describes only what is built and deployed today.

## What works today

| Part | Status |
|---|---|
| `POST /v1/observations/extract`: de-identified note → structured record via Amazon Bedrock (Gemma 3 27B), JSON validated, measurements kept only if actually spoken, 503 → offline fallback | Live |
| `POST /v1/explanations/parent`: record → parent message + home tip, non-diagnostic guardrail (en/te/hi) | Live |
| Web worker flow on AWS Amplify Hosting, with on-device masking shown live | Live |
| WHO growth z-scores, supervisor dashboard, Cognito, aggregates, Android cloud client | In progress |

## Repository layout

```
android/   Original Balamitra Android app (Kotlin/Compose), being updated
backend/   SAM template, Lambda handlers, shared libs (deidentify, guardrail, llm), pytest tests
web/       React + Vite + TypeScript web app
scripts/   deploy.sh (backend), deploy-web.sh (Amplify)
```

## Run the tests

```bash
cd backend && python -m pytest -q
cd web && npm install && npm test
```

## Deploy

Requires AWS CLI v2 signed in with `aws login` (short-lived credentials) and AWS SAM CLI.

```bash
bash scripts/deploy.sh                 # backend (API Gateway, Lambda, alarms)
bash scripts/deploy-web.sh             # web app to Amplify Hosting
```

The region defaults to `ap-southeast-2` (Sydney), because the AWS Free plan places India-based accounts there. Set `REGION=ap-south-1` to deploy to Mumbai on an account that allows it.

## License

MIT, see [LICENSE](LICENSE).

## Credits

This project builds on the original **Balamitra** Android app by Alle Nithya Hasini and team: https://github.com/nithyahasinialle-rgb/Balamitra. The Android code in `android/` was imported from that repository and is being corrected and extended here.
