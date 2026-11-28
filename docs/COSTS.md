# Costs

Everything is serverless and pay-per-use, so the system costs close to nothing when nobody is using it. The figures below are estimates from public list prices, not a bill.

## Per observation

A measured extract call on the live API (28 Nov 2026, one-sentence note) used 377 input and 79 output tokens. To stay on the safe side we budget 600 input and 250 output tokens per call below; connect-the-dots and parent messages are similar or a little larger.

Gemma 3 27B on Amazon Bedrock is listed at **$0.23 per million input tokens and $0.38 per million output tokens** (on-demand, US East list price on https://aws.amazon.com/bedrock/pricing/; the Sydney price may differ slightly, check the page).

- One extract: 600 x 0.23/1M + 250 x 0.38/1M ≈ **$0.00023**
- One worker doing 30 observations, 5 connect-the-dots and 5 parent messages a day ≈ **$0.01 a day**

## Monthly, for the demo

| Service | What we use | Expected cost |
|---|---|---|
| Amazon Bedrock | A few hundred demo calls | Under $1 |
| AWS Lambda | 5 functions, arm64, 512 MB | Within free tier |
| API Gateway HTTP API | A few thousand requests | Within free tier or cents |
| DynamoDB on-demand | A few hundred items | Within free tier |
| Cognito | 2 demo users | Within free tier |
| Amplify Hosting | One static React site | Within free tier or cents |
| CloudWatch | Short logs (14 days), 3 alarms | Within free tier or cents |

## Limits that stop runaway cost

- Reserved concurrency 3 on each LLM Lambda.
- API throttling: 5 requests per second, burst 10.
- `maxTokens` 400 on every Bedrock call.
- Log retention 14 days.
- Everything is tagged `project=balamitra`, so it can be filtered in Cost Explorer.
- `scripts/teardown.sh` deletes the whole stack and the Amplify app.

## At scale (rough)

For 1,000 workers doing the daily load above: about 40,000 Bedrock calls a day ≈ **$10 a day** for the model, plus Lambda and API Gateway at a few dollars a day. Batching connect-the-dots overnight or using a smaller model would cut this further.
