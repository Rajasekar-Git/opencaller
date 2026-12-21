# How to contribute

Thanks for helping. OpenCaller stays useful only if its data is **accurate** and its code stays **offline**.

## Ground rules

1. **Never add the `INTERNET` permission** or any analytics / crash-reporting / ads SDK.
2. **Never upload user data.** Contacts and call log are read on the phone only.
3. **No fake data that looks real.** Example entries must use the fictional range `+91 0000x xxxxx` and `"source": "example"`.
4. **Be careful with numbers.** A wrong "scam" label can harm a real person or business.

## Suggesting a number

From the app: open the number -> *Suggest this number to community*. Your browser opens a pre-filled GitHub issue; edit it and submit only if you are sure.

A maintainer adds it to a data file only if:

- several independent people reported it (or there is a public, reliable source such as an official advisory), and
- the issue says what happened on the call (no personal details of anyone).

Business / government entries need an official source (the organisation's own website or official listing) linked in the issue. Do not add a real company name with a number you cannot verify.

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

- `number`: any common format; it is normalised to `+91XXXXXXXXXX` on import.
- `category`: `loan_scam`, `kyc_scam`, `parcel_scam`, `telemarketing`, `business`, `government`.
- `source`: `example` (fictional starter data), `community` (reviewed PR), `user` / `import` (set by the app).
- `last_updated`: epoch milliseconds.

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
