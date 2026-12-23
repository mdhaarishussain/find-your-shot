# Security policy

## Supported versions

Fixes go into the newest release. Older ones are not updated.

## Reporting a problem

**Please don't open a public issue for a security problem.** Report it privately instead:
**[Report a vulnerability](https://github.com/mdhaarishussain/find-your-shot/security/advisories/new)**
(the **Security** tab, then **Report a vulnerability**).

If that page doesn't open for you, open a normal issue that only says you'd like to report
something in private, without any detail, and you'll get a private way to do it.

Please include the app's version (it is under **Settings**, at the bottom), your phone and its
Android version, what happens, and the steps to see it.

This is one person's free project, so there is no bug bounty and no promised answer time. Reports
are read and taken seriously, and you are named with the fix unless you'd rather not be.

## What counts

- The key for an AI service getting out of the phone's locked storage, or into a log.
- A picture leaving the phone without a connected service, or going anywhere but that service.
- An answer from an AI service, or a photo, that makes the app do something it shouldn't.
- The build and release workflows in `.github/workflows`.

## What doesn't

- A wrong or dull pick. Use the [issue form](https://github.com/mdhaarishussain/find-your-shot/issues/new/choose).
- What Anthropic or Google does with a picture you send with your key.
- Phones that are rooted or already taken over.
