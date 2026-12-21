# Security policy

OpenCaller runs on people's phones while their phone rings. Please help keep it safe.

## Supported versions

Only the latest release gets security fixes. Please update before reporting.

| Version | Supported |
|---|---|
| 0.3.x (latest) | Yes |
| < 0.3 | No |

## Reporting a vulnerability

**Please do not open a public issue for security problems.**

Report privately through GitHub's private vulnerability reporting:

1. Go to the repository's **Security** tab.
2. Click **Report a vulnerability**.
3. Describe the problem, the affected version, and steps to reproduce.

Only the maintainers can see the report. You will get a reply as soon as possible, normally within 7 days. We will keep you updated while we work on a fix and credit you in the release notes if you want.

Please do not include real phone numbers or call logs of other people in a report; use the fictional range `+91 0000x xxxxx`.

## What counts as a security problem

- The app sending any data off the phone (it has no `INTERNET` permission and must stay that way).
- Another app being able to read OpenCaller's data, trigger its actions, or change its labels.
- An imported JSON file that crashes the app, hangs it, or changes data without the user confirming.
- A link from the app opening anything other than a Google search or this repository on GitHub.
- A build or CI step that could leak secrets or publish something without review.

## Wrong labels are not security reports

If your own number is wrongly listed as spam, open a **Remove my number** issue instead (see [CONTRIBUTING.md](CONTRIBUTING.md#removal-and-appeals)). It is handled quickly and the entry is removed while it is reviewed.
