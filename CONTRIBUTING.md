# Contributing to Find Your Shot

Thanks for helping. Every size is welcome: a scene where the pick was wrong, a typo, a fix or a
new idea. Everyone taking part is expected to follow the [code of conduct](CODE_OF_CONDUCT.md).

> [!IMPORTANT]
> **Security problems** are reported privately, as described in [SECURITY.md](SECURITY.md).
> Please never open a public issue for them.

## Without code

- **Send a wrong pick.** The [issue form](https://github.com/mdhaarishussain/find-your-shot/issues/new/choose)
  asks what you pointed at, what the app framed and what you would have framed. This is the most
  useful thing right now, because the picks have only been judged by AI so far.
- **Tell us how it runs on your phone.** In the app, open **Settings**, tap **Check this phone**,
  then **Copy**, and paste the result into an issue. It holds no pictures.

Everything on GitHub is public. Attach a photo only if it is yours, everyone in it agrees, and
you are fine with anyone seeing it. Never paste an AI key.

## With code

1. For anything bigger than a small fix, open an issue first, so nobody does the work twice.
2. Set up the project as [docs/development.md](docs/development.md) says.
3. Keep a pull request to one change, and run `./gradlew :core:test` before you open it.
4. Say what you tried it on: which phone or emulator, and which Android version.

A change to how frames are picked needs a before and after on real scenes, since a better rule
for one picture is easily a worse one for the next ten. [docs/how-it-picks.md](docs/how-it-picks.md)
explains the parts.

## What fits and what doesn't

- It has to work without an account and without internet. An AI service stays a choice.
- Nothing leaves the phone unless the person has connected a service themselves.
- New models, pictures and fonts need a licence that allows passing them on. Add them to
  [docs/licences](docs/licences).
- Words in the app are short and plain, without jargon.

By contributing, you agree that your work is published under the [GPL-3.0 license](LICENSE).
