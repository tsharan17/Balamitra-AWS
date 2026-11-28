# Privacy and data protection

> **Not legal advice.** This is how two students understand the rules that would apply, written to explain our design choices. A real deployment would need review by a lawyer and by the department that runs the Anganwadis.

## Short version

- **All data in this demo is synthetic.** It is made by `data/generate_synthetic.py` with a fixed seed. No real child, parent, worker or centre is in the repo, the app or the cloud.
- **The child's identity stays on the phone.** Before any cloud call, the phone replaces the child's name with `<CHILD>`, other names with `<PERSON>`, and removes phone, Aadhaar-like and other long numbers.
- **The cloud stores no per-child data.** It stores only monthly counts per centre, and the dashboard shows "<5" for any count below 5.
- **No Aadhaar, no photos, no location** are collected. The original app's Aadhaar field and camera feature were removed.

## What goes where

| Data | On the phone | Sent to AWS | Stored in AWS |
|---|---|---|---|
| Child name, parent names | Encrypted DB | Never | Never |
| Aadhaar | Not collected (column dropped by a DB migration) | Never | Never |
| Note text | Encrypted DB | De-identified copy, only when online | No (processed in memory, not logged) |
| Age in months, sex, random id | Encrypted DB | Yes, with the note | No |
| Weight, height | Encrypted DB | Only if said in the note | No |
| Monthly centre counts by WHO band and domain | Computed | Yes (worker account only) | DynamoDB, encrypted at rest |
| Worker username, centre, mandal | Session only | Cognito sign-in | Cognito |

## How each protection is built

| Protection | Where in the code |
|---|---|
| On-device de-identification (en/te/hi names, numbers) | `android/.../privacy/Deidentifier.kt`, `web/src/lib/deidentify.ts`, and a server-side safety pass in `backend/src/balamitra/deidentify.py`; tests in all three |
| Encrypted local database | SQLCipher via `net.zetetic:sqlcipher-android`; the passphrase is random and wrapped by an AES-GCM key in the Android Keystore (`privacy/KeystoreVault.kt`) |
| Old plaintext database migrated and deleted | `BalamitraDatabase.encryptLegacyDatabaseIfPresent` |
| No cloud backup or device transfer of app data | `android:allowBackup="false"`, `data_extraction_rules.xml`, `backup_rules.xml` exclude everything |
| Real schema migration that drops Aadhaar | `MIGRATION_5_6` in `BalamitraDatabase.kt` |
| No request bodies or transcripts in logs | API access log format has only request id, route, status, latency; Lambdas log ids, latency and status only |
| Small-count suppression | `backend/src/balamitra/aggregates.py` (threshold 5, plus one extra cell hidden in a group when only one is small) |
| Role-based access | Cognito groups `worker` (sync own centre) and `supervisor` (dashboard); the centre is taken from the token |
| Encryption in transit and at rest | HTTPS only; DynamoDB SSE (AWS managed key); SNS topic with KMS |
| Demo login is explicit | No prefilled PIN. "Demo mode" is a separate button; worker sign-in needs a Cognito account |
| ID token in memory only (web) | `web/src/lib/auth.ts` keeps the token in memory, not localStorage |

### Known limitations

- **Secondary suppression is partial.** Within one group (for example, one centre's WHO bands for one indicator) we hide one more cell when a single cell is small, so it can't be found by subtraction. We do not yet protect against subtraction across rows or across months.
- **Name masking depends on the roster.** A name that is not on the roster, and is not in a known pattern, can pass through. The server runs a second pass, but this is a real limit of rule-based masking.
- **Speech recognition** uses the phone's or browser's built-in recogniser, which may send audio to Google's service when online. A deployment should use an on-device recogniser where available.
- **Refresh token on the phone** is stored encrypted with a Keystore key so background sync works; it expires after 1 day.

## Indian law, as we understand it

### Digital Personal Data Protection Act, 2023 and DPDP Rules, 2025

- **Children's data (s.9).** Data of anyone under 18 needs verifiable consent from a parent or guardian, and tracking, behavioural monitoring or targeted advertising directed at children is not allowed. The Rules set out how verifiable consent works.
- **Legitimate uses (s.7).** The State and its bodies may process personal data without consent for providing a subsidy, benefit or service, and for State functions. A government Anganwadi programme could rely on this; a private app could not.
- **Security safeguards and breach notice (s.8).** A data fiduciary must take reasonable security safeguards and report breaches to the Data Protection Board and to affected people. The Rules list measures such as encryption, access control and keeping logs.
- **Data minimisation and purpose limitation.** We collect what the worker already records and send the cloud only what the model needs.
- **Transfers outside India (s.16).** Transfers are allowed unless the Government restricts a country. We send only de-identified text that is not stored, and keep only aggregate counts.
- **When it applies.** The Rules were notified in November 2025 and most duties start in phases after that. We designed for the full rules anyway.

**How the design maps:** no direct identifiers leave the phone; the cloud stores only aggregates; consent and the lawful basis would be handled by the programme that deploys it; there is no tracking or advertising of any kind.

### Aadhaar Act, 2016, s.29(4)

An Aadhaar number must not be published, displayed or posted publicly except as the regulations allow. The original app displayed an "Aadhaar last 4" field; we removed it from the database, the screens and the exports, and the de-identifier strips Aadhaar-like numbers from notes.

### Information Technology Act, 2000

Sections 43A (reasonable security practices for sensitive personal data) and 72A (disclosure in breach of a lawful contract) and the 2011 SPDI Rules apply until the DPDP Act fully replaces them. Health and physical condition data are "sensitive" under those Rules, which is one more reason growth data stays on the phone.

## Why Sydney (ap-southeast-2)?

Our AWS account was created under the AWS Free plan, and its organisation policy only allows ap-southeast-2. Mumbai (ap-south-1) would be the right region for a real deployment, and `scripts/deploy.sh` supports it with `REGION=ap-south-1`. Because the cloud stores only aggregate counts and processes only de-identified text in memory, there is no per-child personal data in Sydney.

Amazon Bedrock does not store prompts or outputs or use them to train models (per AWS's Bedrock data protection documentation).

## Questions a judge might ask

**Do you send any child's name to the LLM?**
No. The phone replaces names before the call. You can watch this live in the web app: the "what is sent" panel shows the masked text.

**Where is the child data stored?**
On the phone, in a SQLCipher database whose key is protected by the Android Keystore. AWS has only monthly centre counts.

**Can a supervisor identify a child from the dashboard?**
Counts under 5 are shown as "<5", and a second cell is hidden when only one is small. Cross-row subtraction is a known gap (above).

**What if the model invents a weight?**
The server drops any weight or height whose number is not in the note, and the worker reviews every field before saving.

**What if the model says something alarming to a parent?**
A guardrail rejects diagnostic or alarming words in all three languages and replaces the message with a safe template. The parent screen also says who made the message.

**Is this real data?**
No. Everything is synthetic, generated with a fixed seed, and labelled as synthetic in the apps.

**What about consent?**
In a real deployment consent or the State's lawful basis would be handled by the programme, with parents told in their language what is recorded. This prototype has no real users.
