# Hermod for Android

Hermod is a privacy-first push-to-talk app: channels and contacts, live
voice with talk tones, text messages and missed voice, all end-to-end
encrypted, on a server you can host yourself that cannot hear or read what
is said. This is its Android app.

**[Read the user guide](docs/index.md)**, or go straight to
[getting started](docs/getting-started.md).

## Very experimental

Hermod is very experimental. It has not been released, its encryption
and login code have not had an independent security audit, and its
protocol, database and saved files still change in ways that break what
came before: an update can mean logging in again, linking the phone again
and losing history on it. Don't rely on it yet to keep anything private or
to reach anyone when it matters. It's written with AI help; see
[How Hermod is made](#how-hermod-is-made).

## What it does

- **Talk** in channels and to contacts: hold the talk button, press once to
  start and again to stop, use a headset's button, or let voice activity
  start talking when you speak. Talk tones say when the channel is yours.
- **Hear people with the screen off**, through the speaker, earpiece or a
  headset, with each conversation's own volume, and play the voice messages
  you missed, faster if you like.
- **Text messages, replies and reactions** in every conversation, read
  aloud as they arrive if you want.
- **End-to-end encryption**: the server passes on what is said but can't
  hear or read it. Verify a contact by comparing words.
- **Log in** with a password, a login link or QR code, or through your
  server's web page with a passkey or password manager, and stay logged in.
- **Stay connected** in the background, start after the phone restarts, and
  be woken by push without the phone's built-in push service.
- **Your own sounds and vibrations**, sound packs, a Do Not Disturb choice
  for voice, and screen and camera flashes for messages.
- **Server and channel staff tools**: moderators, admins and owners, with
  reports, kicks, bans and the server's settings.

For push notifications, your home server keeps one subscription for
your saved login. It can link room watches to that login. Other servers
send wake requests to your home server and never get your push address.
Logging out removes the subscription and all its watches.

## Installing

Hermod for Android needs Android 12 or later. It isn't in an app store:
signed APKs are on this repository's releases page. Stable releases come
from `main`, and a dev build from every change to `dev`, marked
pre-release. Both are the same app, signed with the same key, so you can
move between them without uninstalling. Each release lists its APK's
SHA-256.

**Keeping up to date with [Obtainium](https://github.com/ImranR98/Obtainium):**
add this repository's address in Obtainium. For dev builds, turn on
**Include prereleases** in Hermod's settings in Obtainium.

You need an account on a Hermod server. Running a server is documented in
the hermod-server repository.

## For developers

The repository's layout:

- `app/`: the app, in Kotlin with Jetpack Compose and Material 3, for
  Android 12 and later.
  - `ui/kit/` and `ui/theme/`: the accessibility and interface kit, copied
    from Heidrun (another accessible Android app): every control is built
    from it, so each behaves the same with every screen reader, and a test
    fails on one built outside it.
- `hermod-client/`: the hermod-client repository, a git submodule. Its
  `hermod-mobile` crate is the engine every Hermod app shares,
  wrapped for Kotlin with UniFFI; the build compiles it with cargo-ndk.

### Building

Clone with `git clone --recursive`, then see
[CONTRIBUTING.md](CONTRIBUTING.md#setting-up) for the tools. Then:

```
./gradlew :app:assembleDebug
```

How releases are made is in [dev-docs/releasing.md](dev-docs/releasing.md).

## How Hermod is made

Much of Hermod's code and documentation is written with AI coding tools,
mainly Claude, directed by its maintainer, a programmer who uses a screen
reader every day. The maintainer reviews the AI's changes before they go in,
and changes are built and tested before they're committed. Security-sensitive
parts are built on established libraries (OpenMLS, SFrame, OPAQUE, SQLCipher,
Tink and others) rather than written from scratch, and AI reviews of the
design and code are run along the way, but none of that replaces an
independent audit.

AI can get things wrong in ways that aren't obvious, including in security
code. If something looks wrong, reads oddly or doesn't work with your screen
reader, please report it.

If software made with AI isn't for you, that's completely fine, and no hard
feelings.

## License

Copyright 2026 Jeremiah Ticket and the Hermod contributors.

Hermod for Android is free software under the GNU General Public
License, version 3 or any later version ([LICENSE](LICENSE)). You may use,
change and share it. If you share it or a changed version, you must offer
its source code under the same license. It comes with no warranty.

The accessibility kit and some other files are copied from Heidrun, also
under the GNU General Public License, version 3 or later; each keeps its
copyright lines and says it was copied. The engine it links,
hermod-core, is under the GNU General Public License, version 3 or
later, and the protocol crates under the MIT License or the Apache
License, version 2.0. The fonts are under the SIL Open Font License 1.1:
see `app/src/main/assets/licenses`.

The documentation in `docs/` is under the [Creative Commons Attribution 4.0 International](https://creativecommons.org/licenses/by/4.0/) license (CC BY 4.0, [docs/LICENSE](docs/LICENSE)): anyone may
share and adapt it, crediting Jeremiah Ticket and the Hermod
contributors. Code examples in the
documentation may also be used under the app's license.

## Contributing

See [CONTRIBUTING.md](CONTRIBUTING.md): setting up, the `dev` and `main`
branches, commit messages, and the checks that run before each push.
