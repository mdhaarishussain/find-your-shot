# Releasing

Releases are made by the **Release** workflow, and only when a maintainer starts it.

## Once: the signing phrase

Android installs an update only if it is signed with the same key as the version before. The key is made from one phrase.

1. Let a password manager make a random phrase of 40 characters or more, and save it there. The way the key is made from it
   is public, so a phrase someone could guess is not safe, however long it is.
2. In the repository, open **Settings**, then **Secrets and variables**, then **Actions**, and tap **New repository secret**.
3. Name it `SIGNING_PHRASE` and paste the phrase.

Anyone who has the phrase can sign an app as this one, so keep it to yourself. If it is lost, people have to remove the app before they can install the next version.

## Each time

1. Raise `versionName` and `versionCode` in `app/build.gradle.kts`.
2. Write the notes in `.github/release-notes/<version>.md`.
3. Push to `main` and wait until **Build and try** is green.
4. Open **Actions**, then **Release**, and tap **Run workflow**.

It checks the tests, builds, signs and publishes. If something is missing, it stops and says what, and nothing is published. Tick **Only rehearse** to try all of that without publishing.
