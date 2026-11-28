# Balamitra: idea brief

**Team:** Sharan Tangalapally, Alle Nithya Hasini (VNR VJIET)
**Event:** Techfest 2026-27, Campus to Cloud Hackathon (AWS)
**Live demo:** https://main.d2h4jjnb2ynnns.amplifyapp.com (synthetic data only)

## The problem

India's Anganwadi workers look after children aged 0 to 6. They weigh and measure them, serve meals, run play-based learning and talk to parents, and they record most of it by hand or in long government app forms. The records exist, but nobody connects them over time, so slow changes in a child's growth or development are easy to miss.

The need is large. In NFHS-5 (2019-21), among children under five:

| | India | Telangana |
|---|---|---|
| Stunted (height-for-age below -2 SD) | 35.5% | 33.1% |
| Wasted (weight-for-height below -2 SD) | 19.3% | 21.7% |
| Underweight (weight-for-age below -2 SD) | 32.1% | 31.8% |

Sources: NFHS-5 India and Telangana fact sheets, Ministry of Health and Family Welfare / IIPS (https://dhsprogram.com/pubs/pdf/OF43/OF43.TG.pdf).

## What Balamitra does

1. **Speak, don't type.** The worker says one sentence in Telugu, Hindi or English: what the child ate, what they did, and a weight or height if measured.
2. **Structured record.** A cloud LLM on Amazon Bedrock turns the note into foods, measurements and development observations. The app only keeps measurements that were actually said, and the worker checks and edits everything before saving.
3. **WHO growth check.** Weight-for-age, height-for-age and weight-for-height z-scores are computed with the WHO Child Growth Standards (2006) LMS tables, on the phone and in the backend, with tests against WHO reference values.
4. **Connect the dots.** The LLM reads the child's last observations and points out patterns, citing which numbered observations support each one. It then suggests one play activity using things found in an Anganwadi, and the worker chooses to do it, change it or skip it.
5. **Talk to the parent.** A short, warm, non-diagnostic message in the parent's language, with one home tip. A guardrail blocks diagnostic or alarming words.
6. **Supervisor view.** A dashboard shows centre and mandal level counts by WHO band. Any count under 5 is shown as "<5" so no child can be singled out.

## Who it is for

- **Anganwadi workers** (nearly 14 lakh centres across India, per the Ministry of Women and Child Development), who record growth, meals and activities for 0 to 6 year olds, often on a basic Android phone with patchy internet, in Telugu, Hindi or English.
- **Parents**, who get a short message in their own language with one thing to try at home.
- **Supervisors**, who need to see which centres have more children below the WHO lines, without seeing any child's identity.

## Impact

What changes for each person, and how we would measure it in a pilot. These are targets, not results: the prototype has not been used by real workers yet.

| For | Today | With Balamitra | How we would measure it |
|---|---|---|---|
| Worker | Types or writes each record; growth checks need a chart | One spoken sentence becomes a checked record; WHO z-scores are calculated instantly | Time per record (stopwatch, before vs after); share of children with a measurement each month |
| Child | Slow faltering can go unnoticed between visits | Children below -2 SD, and children not observed recently, come to the top of the worker's list | Days from a measurement below -2 SD to a supervisor review |
| Parent | Little feedback beyond the register | A message in their language with one home activity | Parent recall survey; worker-reported follow-up |
| Supervisor | Paper summaries, late | Centre and mandal counts by WHO band, with small counts hidden | How often centres are reviewed; time to spot a high-risk centre |

**Why most people should care:** every Indian family with a young child, or that has had one, goes through an Anganwadi. Better records there mean problems are caught while they can still be fixed, and the same privacy pattern (identity stays on the phone, only counts reach the cloud) can be reused for any public service that handles children's data.

## Privacy is the design, not an add-on

- The child's name never leaves the phone. Names of the child, other children and parents are replaced with `<CHILD>` / `<PERSON>` on the device, and phone and ID numbers are removed, before anything is sent.
- The cloud gets only a random id, age in months, sex and masked text. It stores nothing per child, only centre-level counts.
- No Aadhaar, no photos, no location. All data in this demo is synthetic.

See [PRIVACY.md](PRIVACY.md).

## Works offline

Anganwadis often have weak networks. When the phone is offline, or the model is unavailable, the app uses a keyword rule-based fallback and labels the result as such. Every result shows which engine made it.

## Why AWS

Amazon Bedrock gives us a capable multilingual model (Gemma 3 27B) without running GPUs. Lambda, API Gateway, DynamoDB, Cognito and Amplify Hosting keep the whole system serverless, so it costs almost nothing when idle. See [ARCHITECTURE.md](ARCHITECTURE.md) and [COSTS.md](COSTS.md).

## What this is not

It is a hackathon prototype. It does not diagnose, is not connected to Poshan Tracker or any government system, and has not been tested with real workers yet. The Telugu and Hindi wording needs review by native speakers who work with Anganwadis.

## Credits

Built on the original Balamitra Android app by Alle Nithya Hasini and team: https://github.com/nithyahasinialle-rgb/Balamitra.
