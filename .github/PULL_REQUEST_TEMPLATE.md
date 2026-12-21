## What and why

<!-- Short description. Link the issue(s), e.g. "Closes #12". -->

## Checklist for number / data changes

<!-- Delete this section if the PR does not touch data files. -->

- [ ] Every number called the reporter(s) with a scam or spam call.
- [ ] No personal disputes, ex-partners, family, neighbours, debt collectors' personal numbers, politicians, journalists, or anyone listed because of who they are.
- [ ] Each entry has a category, and the linked issue(s) give the date range and what was said.
- [ ] No recordings, chat screenshots, names or other personal details of private people.
- [ ] Each new spam number has **2 or more independent reports** (linked), or an official public source.
- [ ] Business / government entries link an official source.
- [ ] Numbers are E.164 (`+919876543210`), `source` is `community`, fictional `+910...` numbers are only used with `source: example`.
- [ ] No pending "Remove my number" request exists for these numbers.

## Checklist for code changes

- [ ] `./gradlew testDebugUnitTest assembleDebug` passes locally.
- [ ] Tests added or updated for new logic.
- [ ] No new permissions (especially `INTERNET`), no analytics / ads / crash-reporting SDKs.
- [ ] No logging of phone numbers or call data.
- [ ] No secrets, keystores or `local.properties` committed.

I agree to follow the [Code of Conduct](../CODE_OF_CONDUCT.md).
