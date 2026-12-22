# Working on Hermod for Android

Keep protocol version 1 until the owner declares the freeze. Change
the apps, server and protocol together without compatibility shims.
After the freeze every incompatible wire change raises the version.

## Setting up

Clone, then run the setup script once (on Windows, in Git Bash):

```
git clone --recursive <url>
scripts/setup-dev.sh
```

It turns on the git hooks in `.githooks`, fetches the hermod-client
submodule (with its own protocol submodule), adds the Rust targets for
Android and switches to `dev`.

What the build needs:

- The Android SDK with platform 37, and NDK 30.0.16248370 (the version in
  `app/build.gradle.kts`). A JDK 17 or later; Android Studio's own will do
  (set `JAVA_HOME` to its `jbr` folder).
- Rust, as hermod-client asks, with the `aarch64-linux-android`,
  `armv7-linux-androideabi` and `x86_64-linux-android` targets, and
  [cargo-ndk](https://github.com/bbqsrc/cargo-ndk).
- Perl and make, to build SQLCipher's OpenSSL for Android. On Windows that
  is [MSYS2](https://www.msys2.org) with `pacman -S perl make`, found at
  `C:\msys64` or where `MSYS2_ROOT` says (Strawberry Perl and Git's Perl
  will not do: OpenSSL needs a Unix-style Perl with its full library).
  A prebuilt OpenSSL for each Android target, set in Cargo's own config
  (`AARCH64_LINUX_ANDROID_OPENSSL_DIR` and the like; see "Faster
  rebuilds" in hermod-client's `docs/install.md`), skips this step, and
  the build then keeps the compiler cache on.

Gradle builds the engine (`hermod-client/crates/hermod-mobile`) for
each ABI with cargo-ndk into `app/src/main/jniLibs`, and writes its Kotlin
bindings with UniFFI. `-PhermodClient=PATH` builds it from another
checkout of hermod-client, such as one you are changing.

The host tool `hermod-bindgen` uses the engine's locked UniFFI version and
reads the ARM64 library. It does not need a desktop audio stack. Gradle
reuses unchanged Kotlin bindings. Cargo still checks each native target.
For repeat checks in a temporary worktree, keep `CARGO_TARGET_DIR` at the
same build directory for that checkout and toolchain.

For the lint checks, install [gitleaks](https://github.com/gitleaks/gitleaks)
and [shellcheck](https://www.shellcheck.net) if you can; the hooks and
`scripts/check.sh` use them when they are there.

## Trying it on a phone

```
./gradlew :app:installDebug
```

Android 17 mutes audio from a service started at boot, for apps that
target it, unless the app holds `BLUETOOTH_CONNECT`. The app asks for it
after the first login and when **Start after restart** is turned on.

## License

Contributions are under the GNU General Public License, version 3 or any
later version, except contributions to the documentation in `docs/`, which are under
the Creative Commons Attribution 4.0 International license (CC BY 4.0).
Files copied from Heidrun keep their GPL-3.0-or-later notice and
copyright lines, and say they were copied. See the README.

## Branches

- `dev` is where work happens. Branch from it, and open pull requests into
  it.
- `main` only ever holds releases: `dev` is merged into it by pull request
  when it is time for one.

## Commits

Commit messages are [Conventional Commits](https://www.conventionalcommits.org):
`TYPE(SCOPE): what changed`, such as `feat(talk): hold the button to talk`
or `fix: keep the service running after an update`. Types: `feat` `fix`
`perf` `refactor` `docs` `test` `build` `ci` `chore` `style` `revert`. A
`!` after the type marks a breaking change. The commit-msg hook checks
them.

## Checks

`scripts/check.sh` runs what must pass before a push, and the pre-push
hook runs it: the unit tests (Robolectric), Android lint, and
`scripts/lint-repo.sh` (gitleaks, shellcheck). The unit tests include the
accessibility kit's rules: a dialog, switch, button or field built outside
the kit fails them, as does a string nothing uses.

CI runs the same in `.github/workflows/check.yml`, building the engine
from the `hermod-client` submodule with cargo-ndk. One Gradle invocation
runs the unit tests, lint and both builds so they share native compilation.
CI compares the generated UniFFI method names with exports in the actual
release APK on ARM64, 32-bit ARM and x86_64. The signed build repeats this
check before publication. On a disposable x86_64 emulator a Java probe
loads the shrunk bindings directly and checks the offline TalkKey start
and stop actions without installing or starting the app.

Run `python3 -B scripts/test-release.py` for the checker tests. Set
`ANDROID_HOME` to the SDK and pass an assembled APK to
`python3 -B scripts/check-release.py` to check it locally.

## Releases

Every push to `dev` publishes a signed pre-release,
`v<version>-dev.<version code>`, with the APK's SHA-256
(`.github/workflows/dev.yml`); the newest three are kept. Signing needs
these repository secrets: `KEYSTORE_BASE64` (the keystore, base64),
`KEYSTORE_PASSWORD`, `KEY_ALIAS` and `KEY_PASSWORD`; and the variable
`HERMOD_CERT_SHA256`, so nothing signed with another key is published.
The key is kept nowhere else on GitHub, with a copy safe offline: losing
it means everyone must uninstall to update.

A local release build is signed when `KEYSTORE_FILE`,
`KEYSTORE_PASSWORD`, `KEY_ALIAS` and `KEY_PASSWORD` are all set, and
unsigned when none are; some but not all stops the build.

## Dependencies

Use well-known, maintained libraries rather than writing our own, above all
for cryptography; and copy Heidrun's kit rather than writing controls
again. No proprietary platform services for push, analytics or crashes: they send
data to their vendor.

## Using AI tools

Hermod itself is written with a lot of help from AI coding tools; see the
[README](README.md#how-hermod-is-made). Contributions made with them are
welcome too, on the same terms as any other:

- Say in the pull request that you used one, and which.
- You're responsible for the change: read all of it, build it, test it, and
  be ready to explain it.
- Changes to encryption, login or what the server can see need a clear
  explanation of why they're safe, whoever or whatever wrote them.
- Coding agents: see [AGENTS.md](AGENTS.md) for the rules they most often
  need.

## Privacy and accessibility

- Nothing leaves the phone but what the desktop app sends: no analytics,
  no crash reporting service, no platform vendor services, no update checks.
- Login links and recovery words are never logged or put in the
  clipboard by the app.
- The app must work fully with Android's screen readers, and
  with a braille display and a keyboard: one focus stop per row, real
  toggle and selection semantics, headings for sections, nothing said
  twice, and every custom action also in a visible menu.
- It must also be clear to sighted people: a tidy layout, visible focus,
  and visible text for anything spoken or played as a sound.
