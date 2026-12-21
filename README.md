# OpenCaller - Local Caller ID

A 100% local, offline, open-source caller ID and spam blocker for Android.

- **No server, no API, no analytics, no ads, no login.**
- The app does **not** have the `INTERNET` permission, so it physically cannot upload anything. (The two "opens your browser" actions hand a link to your browser only when you tap them.)
- Your contacts and call log are never copied, stored or sent anywhere.
- Backups are excluded from Google cloud backup and device transfer.

## What it does

| Screen | What you get |
|---|---|
| Home | Protection ON/OFF, spam blocked today, search bar, latest calls |
| Recents | Your call log with spam / business labels. Tap a row for actions, long-press to copy the number |
| Search | Paste a number (spaces, dashes, +91, leading 0 all fine): see its label, or "Not in local database" |
| Block list | Block by number or by category (loan, KYC, parcel scams, telemarketing), allowed numbers, blocked log |
| Settings | Caller ID on/off, spam blocking on/off, silence unknown callers, import/export JSON, stats |

While the phone rings, OpenCaller looks the number up in its local Room database (a primary-key lookup, a few ms):

- **Spam** -> heads-up notification "Suspected Spam - <category> - N reports", saying where the label came from (*Reported by you* / *Reported by community* / *From a list you imported*), with **Block / Report Spam / Not spam**.
- **Business / government** -> "<name> - Verified Business" (only for reviewed data; imported lists show "not verified").
- **Unknown** -> nothing.
- **Blocked number or blocked category** -> rejected silently (it still shows in your call log, no missed-call notification) and written to the Blocked Log.
- **Silence unknown callers** (off by default) -> the phone does not ring, but the call is *not* rejected. "Unknown" = not in the local database (or flagged spam) **and** you have never called or answered that number according to your call log.

Reporting a number is local only (`reports_count + 1`). After more than 3 reports the app offers to auto-block it.

## Permissions and why

| Permission | Why | Asked when |
|---|---|---|
| Call screening role (`RoleManager.ROLE_CALL_SCREENING`) | Lets Android ask OpenCaller about each incoming call, to show the caller label and reject numbers you blocked. Not a runtime permission: Android shows its own confirm dialog. | You tap "Turn on protection" |
| `POST_NOTIFICATIONS` (Android 13+) | To show the caller name / spam warning while the phone rings. | After protection is turned on |
| `READ_CALL_LOG` | Recents screen, and to recognise people you have already talked to for "Silence unknown callers". Read on the phone only. | You open Recents / tap "Allow" |

Each is explained in the app before Android's dialog: *"We need this to show caller name. We never upload your data."*

Not used: `INTERNET`, `READ_CONTACTS`, `READ_PHONE_STATE`, `SYSTEM_ALERT_WINDOW`, storage permissions (import/export uses the Storage Access Framework file picker).

## About the starter data (important)

The bundled `app/src/main/assets/data/spam_numbers.json` and `business_numbers.json` contain **example entries only**:

- Every number is in the range `+91 0000x xxxxx`. Indian numbers never start with `0` after `+91`, so these cannot be dialled and cannot belong to a real person.
- Every entry has `"source": "example"`; business names are fictional ("Example Bank (fictional)").

Labelling a real person's number as a scam can hurt them, so no real numbers are shipped. **Real entries come from your own reports on your phone, from JSON files you import yourself, or from reviewed community pull requests** (see [docs/HOW_TO_CONTRIBUTE.md](docs/HOW_TO_CONTRIBUTE.md)). You can test the app with the Search screen, e.g. `+91 00000 00201`.

## Build

Requirements: JDK 21, Android SDK (compileSdk 37 platform installed), internet for the first Gradle dependency download.

```sh
# point Gradle at your SDK once
echo "sdk.dir=/path/to/Android/sdk" > local.properties
export JAVA_HOME=/path/to/jdk-21

./gradlew testDebugUnitTest assembleDebug
```

The APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

Project facts: Kotlin, Jetpack Compose, Material 3 (dark first), Room, minSdk 26, targetSdk 34, package `com.opencaller`.

## Install the APK

1. Copy `app-debug.apk` to the phone (USB, or `adb install -r app/build/outputs/apk/debug/app-debug.apk`).
2. On the phone, open the file and allow "Install unknown apps" for your file manager when asked.
3. Open OpenCaller -> **Turn on protection** -> choose OpenCaller as the caller ID & spam app.
4. Allow notifications so the caller label can appear.

Debug builds are signed with the local Android debug key. For a real release, create your own signing key.

## Limitations

- **Android 10+ needed for screening.** `RoleManager.ROLE_CALL_SCREENING` and silencing exist from Android 10 (API 29). On Android 8-9 the app installs and Search / Block list / import work, but Android does not call it during calls.
- **Contacts are not screened.** Android only passes calls from numbers that are *not* in your contacts to a call-screening app (unless it is also the default dialer). That is fine for spam blocking, and it is why OpenCaller does not need contacts access.
- **Notification, not overlay.** Caller info is a heads-up notification. Some phones show it only as a small banner over the incoming-call screen. A draw-over-apps overlay was deliberately not added (extra sensitive permission).
- **Silence unknown** uses the call log; if you did not allow call log access, every number not in the local database counts as unknown.
- **Number matching** is tuned for Indian numbers (`+91`, `0`, `0091`, spaces, dashes). Other countries work when the number arrives with `+<country code>`.
- **Google Play**: Play restricts `READ_CALL_LOG` to approved app types. Publishing there may need a declaration or dropping Recents.

## Number actions

Tapping a number in Recents, the Blocked Log, Search or the block list opens a sheet with: **Copy number**, **Search** (local database), **Report spam**, **Block / Unblock**, **Not spam / wrong label** (ignores the label on this phone, whatever the shared list says), **Allow**, and two browser actions:

- **Search on the web** - opens your browser with a Google search for the number. *The number goes to Google.* This is the only action that sends anything out, and only when you tap it.
- **Suggest this number to community** - see below.

## Community suggestions

"Suggest this number to community" opens the **Suggest a spam number** issue form on GitHub in your browser, with the number filled in. Nothing is sent unless you tick the rules and press Submit there. Read the [rules for number submissions](CONTRIBUTING.md#rules-for-number-submissions) first. Set your GitHub account once in `app/src/main/java/com/opencaller/util/Community.kt` (`OWNER_GITHUB`); forks should change it to their own account.

## Safety & responsible use

- **Labels can be wrong. Never threaten or harass a caller.** The app shows this next to every spam label.
- Every label says where it came from: *Reported by you*, *Reported by community*, *From a list you imported* or *Example data*.
- **Not spam / wrong label** ignores a label on your phone. Imported lists can never undo that, never overwrite numbers you reported yourself, and never pretend to be "Reported by you".
- Imports are checked (size, number format, known categories, sane values) and the app **asks before writing anything**. Only import files from people you trust.
- Community numbers are added only for numbers that called the reporter with a scam/spam, after **2+ independent reports**; no personal disputes, ex-partners, debt collectors' personal numbers, politicians or journalists. See [CONTRIBUTING.md](CONTRIBUTING.md).
- **Is your number wrongly listed?** Open a *Remove my number* issue: the entry is removed while it is reviewed.
- Security problems: report privately, see [SECURITY.md](SECURITY.md). Community rules: [CODE_OF_CONDUCT.md](CODE_OF_CONDUCT.md).
- Built to stay private: no `INTERNET` permission (tests fail if any library adds one), no logging of numbers, no backup, release builds minified and not debuggable, links only to Google search and this repo.

## License

MIT - see [LICENSE](LICENSE).
