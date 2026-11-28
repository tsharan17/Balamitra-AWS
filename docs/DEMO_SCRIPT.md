# Demo video script (2:50, limit 3:00)

Record the screen at 1080p. Use the live web app for most of it (it works on any laptop) and a phone screen recording for the Android parts. Speak slowly; captions help.

| Time | On screen | Say |
|---|---|---|
| 0:00-0:15 | Title card: Balamitra, team names, "Synthetic data only" | "One in three children under five in India is stunted (NFHS-5). Anganwadi workers see these children every day, but their notes are never connected over time. Balamitra helps them do that, without the child's identity ever leaving the phone." |
| 0:15-0:40 | Web app, Worker tab. Pick a child. Tap the mic or a sample note in Telugu. | "The worker speaks one sentence in Telugu, Hindi or English. Before anything is sent, the phone replaces the child's name and other names with tags. You can see exactly what goes to the cloud here." (point at the masked text panel) |
| 0:40-1:05 | Structured record appears with the engine label and timing. | "A cloud LLM on Amazon Bedrock, Gemma 3 27B, turns the note into a record: foods, measurements and observations. A weight is only kept if it was actually said. The worker checks every field before saving." |
| 1:05-1:25 | Growth panel with WAZ / HAZ / WHZ gauges. | "Growth is checked against the WHO Child Growth Standards. These are real z-scores from the WHO LMS tables, tested against WHO reference values." |
| 1:25-1:55 | Connect the dots: patterns with evidence numbers, then DO / CHANGE / SKIP. | "Connect the dots reads the last few observations and says what pattern it sees, citing which notes support it. It suggests one play activity with things found in an Anganwadi. The worker decides: do it, change it, or skip it. It never diagnoses." |
| 1:55-2:10 | Parent message in Telugu, then the read-aloud button on Android. | "For parents: a short, warm message in their language with one home tip. A guardrail blocks diagnostic or alarming words." |
| 2:10-2:30 | Android: toggle "forced offline", make a record again; show the "Offline rule-based fallback" label. | "No network? The app keeps working with an offline rule-based fallback, and it says so. Records stay in an encrypted database on the phone." |
| 2:30-2:40 | Dashboard tab, signed in as the demo supervisor. Hover a "<5" cell. | "Supervisors see only centre and mandal counts by WHO band. Any count under five is hidden, so no child can be singled out." |
| 2:40-2:50 | Architecture diagram from ARCHITECTURE.md, AWS logos. | "Almost every Indian family passes through an Anganwadi. Built on Bedrock, Lambda, API Gateway, DynamoDB, Cognito and Amplify: serverless, and private by design. Thank you." |

The guidelines ask the video to cover: the problem, who it helps, how it works, the impact, and why most people should care. The rows above cover each in that order; keep the final cut under 3:00 (aim for 2:50).

## Before recording

- Sign in to the Dashboard tab with the demo supervisor account (credentials are only in your terminal, from `scripts/create-demo-users.sh`).
- Do one extract call first so Lambda is warm.
- On Android, open "Demo mode" once so the synthetic roster is loaded.
- Make sure no real names, phone numbers or browser tabs with personal data are visible.
