# Balamitra: idea brief

**Team:** Sharan Tangalapally, Alle Nithya Hasini (VNR VJIET)
**Team ID:** TM-7BFF72E32EA
**Event:** Techfest 2026-27, Campus to Cloud Hackathon sponsored by AWS
**Live demo:** https://main.d2h4jjnb2ynnns.amplifyapp.com (synthetic data only)

<p class="lead">An Anganwadi worker speaks one sentence about a child. Balamitra turns it into a checked record, a WHO growth check, one next step and a short message for the parent. The child's name never leaves the phone.</p>

<!-- pdf
<div class="stats">
  <div><b>13.31 lakh</b><span>Anganwadi workers in India [3]</span></div>
  <div><b>8.94 crore</b><span>people served by Anganwadis [3]</span></div>
  <div><b>29.3%</b><span>of children under 5 are stunted [1]</span></div>
  <div><b>19.0%</b><span>of children under 5 are wasted [1]</span></div>
</div>
-->

## The problem

Anganwadi workers look after children from birth to six. They weigh and measure them, serve meals, run play activities and talk to parents. Most of this is written in registers or typed into long app forms.

The records exist, but nobody joins them up over time. A child who is slowly falling behind looks fine on any single day, so the warning signs are easy to miss.

When we visited an Anganwadi centre in Bachupally, near Hyderabad, the workers told us the same thing: collecting information is not the hard part. Recording it, remembering it and connecting it over time is.

The need is still large. India is improving, but about 3 in 10 children under five are stunted and nearly 1 in 3 is underweight.

| Children under 5 in India | NFHS-5 (2019-21) | NFHS-6 (2023-24) |
|---|---|---|
| Stunted (too short for their age) | 35.5% | 29.3% |
| Wasted (too thin for their height) | 19.3% | 19.0% |
| Underweight (too light for their age) | 32.1% | 31.8% |

Source: National Family Health Survey fact sheets [1] [2].

## How it works

<!-- pdf
<ol class="flow">
  <li><b>Speak</b><span>One sentence in Telugu, Hindi or English</span></li>
  <li><b>Mask</b><span>Names and phone numbers removed on the phone</span></li>
  <li><b>Record</b><span>Amazon Bedrock turns the note into a record</span></li>
  <li><b>Check</b><span>Growth scored against WHO standards</span></li>
  <li><b>Act</b><span>One next step, and a message for the parent</span></li>
</ol>
-->

- **Speak and mask.** The worker says what the child ate, what they did, and any weight or height. Before anything is sent, the phone swaps names for `<CHILD>` or `<PERSON>` and removes phone and ID numbers.
- **Record.** Gemma 3 on Amazon Bedrock turns the note into a record. A measurement is kept only if it was actually said, and the worker checks everything before saving.
- **Check growth.** Growth is scored with the WHO Child Growth Standards [4] by tested code, not by the AI.
- **Connect the dots.** The AI reads the child's last few notes, points out patterns with the notes that support them, and suggests one play activity. The worker chooses to do it, change it or skip it. It never diagnoses.
- **Tell the parent.** A short message in the parent's language with one thing to try at home. A safety check blocks medical or alarming words.
- **Supervisors** see counts per centre by WHO band. Any count under 5 is shown as "<5", so no child can be picked out.

## Who it helps

| Who | What they get |
|---|---|
| Anganwadi worker | Speaks once instead of filling a form, and sees which children need attention first |
| Parent | A message in their own language with one simple thing to do at home |
| Supervisor | Which centres have more children below the WHO lines, without seeing any child's identity |

## What we expect to change

These are targets for a first pilot, and how we would measure them.

| | Today | With Balamitra | How we would measure it |
|---|---|---|---|
| Worker | Writes or types each record; growth checks need a chart | One spoken sentence becomes a checked record; growth is scored instantly | Time per record, before and after |
| Child | Slow faltering can go unnoticed between visits | Children below the WHO line, or not seen recently, move to the top of the list | Days from a low measurement to a supervisor review |
| Parent | Little feedback beyond the register | A message with one home activity | Short parent survey |
| Supervisor | Paper summaries that arrive late | Live counts by centre and WHO band | Time to spot a centre that needs help |

## Privacy

- The child's name never leaves the phone.
- The cloud receives only a random id, age in months, sex and the masked note. It saves nothing per child, only counts per centre per month.
- No Aadhaar, no photos, no location. Every record in the demo is made up.

More detail: [PRIVACY.md](PRIVACY.md).

## Works without internet

Many Anganwadis have weak networks. When the phone is offline, the app uses a simple keyword-based fallback and says so on screen. Every result shows which engine made it.

## Why AWS

Amazon Bedrock gives us a model that understands Telugu, Hindi and English without running our own GPUs. Lambda, API Gateway, DynamoDB, Cognito and Amplify keep everything serverless, so it costs almost nothing when nobody is using it. See [ARCHITECTURE.md](ARCHITECTURE.md) and [COSTS.md](COSTS.md).

## Proof you can check

| What we say | Where to check it |
|---|---|
| It is live and works end to end | Open the live demo and try it with a synthetic child |
| Growth scores match the WHO | 70 backend tests, including checks against WHO reference values (`backend/tests`) |
| Names are masked before anything is sent | Masking is tested in the backend, the web app and the Android app |
| The Android app builds and passes its tests | GitHub Actions runs the build and 38 Android tests on every push (`.github/workflows/android.yml`) |
| The cloud stores no child records | The database holds only counts per centre per month (`template.yaml`) |
| Small counts are hidden | Dashboard tests check that any count under 5 is shown as "<5" |

In total, 120 automated tests: 70 backend, 12 web and 38 Android.

## Sources

1. National Family Health Survey (NFHS-6), 2023-24, India fact sheet. Ministry of Health and Family Welfare and IIPS. [nfhsiips.in](https://www.nfhsiips.in/nfhsuser/assets/National%20Family%20Health%20Survey%20%28NFHS-6%29%202023-2024%20Fact%20Sheets.pdf)
2. National Family Health Survey (NFHS-5), 2019-21, India report. [dhsprogram.com](https://dhsprogram.com/pubs/pdf/FR375/FR375.pdf)
3. "Sashakt Nari, Sashakt Bharat" factsheet, Press Information Bureau, figures as on 31 July 2026. [pib.gov.in](https://pib.gov.in/FactsheetDetails.aspx?Id=150905)
4. WHO Child Growth Standards (2006). [who.int](https://www.who.int/tools/child-growth-standards)
