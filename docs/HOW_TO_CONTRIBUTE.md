# How to contribute

Thanks for helping. OpenCaller stays useful only if its data is **accurate** and its code stays **offline**.

## Ground rules

1. **Never add the `INTERNET` permission** or any analytics / crash-reporting / ads SDK. `ManifestSecurityTest` fails if the merged manifest gains any new permission.
2. **Never upload or log user data.** Contacts and call log are read on the phone only; no `Log` / `println` of numbers (`SourceHygieneTest` checks).
3. **No fake data that looks real.** Example entries must use the fictional range `+91 0000x xxxxx` and `"source": "example"`.
4. **Be careful with numbers.** A wrong "scam" label can harm a real person or business.

## Suggesting a number

The full rules are in [CONTRIBUTING.md](../CONTRIBUTING.md#rules-for-number-submissions). In short:

- **Only numbers that called you** with a scam or spam call.
- **Never** personal disputes, ex-partners, debt collectors' personal numbers, politicians, journalists, or anyone targeted for who they are.
- Include the **category**, the **date range** of the calls and **what was said**. No recordings or personal details of private people.
- A number is added only after **2 or more independent reports** (or an official public advisory). Maintainers can refuse any suggestion.
- Business / government entries need an official source linked in the issue.

From the app: open the number -> *Suggest this number to community*. Your browser opens the **Suggest a spam number** form with the number filled in; tick the rules, describe the call, and submit only if you are sure.

## Removing a wrongly listed number

Owners of a wrongly listed number open a **Remove my number** issue. The entry is removed while the request is reviewed (normally within 72 hours) and only returns with clear new evidence. Details: [CONTRIBUTING.md](../CONTRIBUTING.md#removal-and-appeals).

## Data file format

`app/src/main/assets/data/*.json`:

```json
{
  "numbers": [
    {
      "number": "+91 00000 00101",
      "name": "Example loan scam",
      "category": "loan_scam",
      "reports_count": 14,
      "source": "community",
      "last_updated": 1766275200000
    }
  ]
}
```

- `number`: in the repo's data files, always E.164: `+` country code and digits, no spaces (`+919876543210`). The in-app importer also accepts other common formats.
- `name`: required, at most 80 characters, no personal names of private people.
- `category`: `loan_scam`, `kyc_scam`, `parcel_scam`, `telemarketing`, `business`, `government`.
- `source`: `example` (fictional starter data, must use the `+91 0000x xxxxx` range) or `community` (reviewed PR, must NOT use that range). `user` / `import` are set by the app only.
- `reports_count`: independent reports; community spam entries need at least 2.
- `last_updated`: epoch milliseconds.

All fields are required in the repo's data files. `DataFilesTest` (run by CI on every pull request) checks the format, categories, sources, duplicates across files and the fictional range rule:

```sh
./gradlew testDebugUnitTest --tests com.opencaller.DataFilesTest
```

The in-app importer is more lenient but still refuses files over 5 MB or 50,000 entries, unknown categories, absurd values and malformed JSON, and always asks before writing.

Users can also share lists privately as a JSON file: Settings -> Export / Import JSON.

## Code changes

1. Fork, create a branch, make your change.
2. Run `./gradlew testDebugUnitTest assembleDebug` - it must pass.
3. Add tests for new logic. Pure logic lives in plain Kotlin objects (`PhoneNumbers`, `JsonCodec`, `ReportLogic`, `ScreeningPolicy`) so it can be tested on the JVM.
4. Open a pull request explaining what and why.

## Code map

| Path | What |
|---|---|
| `screening/CallScreeningServiceImpl.kt` | Called by Android for each incoming call |
| `screening/ScreeningPolicy.kt` | Pure decision: reject / silence / notify |
| `screening/SpamNotifier.kt`, `NotificationActionReceiver.kt` | Heads-up notification and its Block / Report / Allow actions |
| `data/` | Room entities, DAOs, repository, JSON import/export, report logic, call log reader |
| `ui/` | Compose screens |
| `util/PhoneNumbers.kt` | Number normalisation |
| `util/Community.kt` | `OWNER_GITHUB` and the GitHub issue link |
| `util/SafeUrls.kt` | Allowlist for links handed to the browser |
| `util/Labels.kt` | "Reported by you / community" wording and the disclaimer |
