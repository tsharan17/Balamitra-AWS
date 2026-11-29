# Demo video

Length 2:40 (limit 3:00), 1920×1080. It opens with our field visit to an Anganwadi centre in Bachupally, then shows the live app. Every app screen is a real capture of the live site with synthetic children. The supervisor dashboard screen shows the real backend code run on the same synthetic data the live table was seeded from.

| Time | On screen | Voiceover |
|---|---|---|
| 0:00 | Title card: team, event | |
| 0:03 | Field visit at the Anganwadi centre | What the workers told us: the hard part is recording, remembering and connecting information over time. |
| 0:48 | The problem in numbers (NFHS-5) | Across India, nearly fourteen lakh Anganwadi centres care for children under six. In NFHS-5, 35.5% of children under five are stunted, and 19.3% are wasted. |
| 1:05 | The live site on Amplify | So we rebuilt Balamitra on AWS: an Android app for the worker, and a live web demo that anyone can try. |
| 1:14 | Voice note and on-device masking | The worker speaks one sentence, in Telugu, Hindi or English. Before anything leaves the phone, names and phone numbers are masked. |
| 1:23 | Record from Bedrock (Gemma 3 27B, real latency) | Then Gemma 3, on Amazon Bedrock, turns the note into foods, measurements and observations. A weight is kept only if it was actually said. |
| 1:34 | WHO growth gauges | Growth is scored against WHO standards, in tested code, not by the model. |
| 1:40 | Connect the dots: evidence numbers, do / change / skip | Connect the dots names patterns with their evidence, and suggests one play activity. The worker decides: do it, change it, or skip it. It never diagnoses. |
| 1:51 | Parent message in Telugu | Parents get a warm message in their own language, with one home tip, checked by a guardrail. |
| 1:58 | Offline fallback, labelled | No network? A rule-based fallback keeps the app working, and every result shows which engine made it. |
| 2:05 | Supervisor dashboard, counts under 5 hidden | Supervisors see counts by WHO band. Any count under five is hidden, so no child can be singled out. |
| 2:14 | AWS architecture | It all runs serverless on AWS: Amplify, API Gateway, Lambda, Bedrock, DynamoDB and Cognito. |
| 2:24 | Today vs with Balamitra (targets for a pilot) | One spoken sentence replaces a form, and children who are falling behind rise to the top of the worker's list. |
| 2:32 | Closing card: team, live URL, repo | Almost every Indian family passes through an Anganwadi. Balamitra. Understand every child, and know what to do next. Thank you. |

The hackathon asks the video to cover the problem, who it helps, how it works, the impact and why it matters. The rows above cover each of these in that order.
