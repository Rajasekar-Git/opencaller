# Contributing to OpenCaller

Thanks for helping people get fewer scam calls. Please read this first: a wrong "scam" label can hurt a real person, so number submissions have strict rules.

By taking part you agree to the [Code of Conduct](CODE_OF_CONDUCT.md). Security problems go to private reporting, see [SECURITY.md](SECURITY.md).

## Rules for number submissions

Suggest a number only with the **Suggest a spam number** issue form (or the app's *Suggest this number to community* button, which opens it).

**Allowed**

- Numbers that **called you** with a scam or spam call (loan scam, KYC scam, parcel / courier scam, telemarketing).

**Not allowed** (these are refused and may get you blocked from the project)

- Personal disputes: ex-partners, family, neighbours, landlords, colleagues, people who owe you money.
- Personal numbers of debt collectors or recovery agents. (Report the agency to your regulator instead.)
- Politicians, journalists, activists, lawyers, police or anyone else because of who they are or what they said.
- Numbers you only saw online and that never called you.
- Call recordings, screenshots of chats, names, addresses or any other personal details of private people.

**Every suggestion must include**

- The **category** (`loan_scam`, `kyc_scam`, `parcel_scam`, `telemarketing`).
- The **date range** of the calls (first and last call you got).
- **What was said** on the call, in your own words (for example "said my KYC expires today, asked for an OTP"). No recordings of private people.

**Before a number is added**

- It needs **2 or more independent reports** (different people, different issues) for the same number and category. Maintainers can also accept an official public source, such as a government or bank advisory.
- Business and government entries need an official source (the organisation's own website or official listing).
- Maintainers can **refuse any suggestion** without giving a detailed reason. When in doubt, a number is left out.
- The data files are checked by CI: valid `+<country><number>` format, allowed categories only, no duplicates, required fields, `source` present, and community spam entries with `reports_count` of at least 2.

## Removal and appeals

If your number is wrongly listed:

1. Open a **Remove my number** issue (no account details or ID documents needed, and never post private information).
2. A maintainer **removes the entry while the request is reviewed**, normally within 72 hours.
3. The entry only comes back if there is clear new evidence from independent reporters, and you can reply on the issue at any time.

Anyone using the app can also tap **Not spam / wrong label** on a number: the label is then ignored on their phone, whatever the shared list says.

If you are not comfortable posting publicly, use the private route in [SECURITY.md](SECURITY.md) and start the title with "Remove my number".

## Data file format

See [docs/HOW_TO_CONTRIBUTE.md](docs/HOW_TO_CONTRIBUTE.md#data-file-format).

## Code changes

1. Fork, branch, change.
2. Run `./gradlew testDebugUnitTest assembleDebug`; everything must pass (CI runs the same on every pull request).
3. Add tests for new logic.
4. Never add the `INTERNET` permission, analytics, ads, crash reporting or any SDK that talks to a server. A test fails if the merged manifest gains a new permission.
5. Never log phone numbers or call data (`Log`, `println`): a test fails on that too.
6. Fill in the pull request checklist.
