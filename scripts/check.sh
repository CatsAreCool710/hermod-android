#!/bin/sh
# Everything CI will check: the app's unit tests (the accessibility kit's
# rules among them), Android lint, and the repository checks. The engine is
# built and its bindings made first, as the app needs them to compile.
set -eu
cd "$(dirname "$0")/.."

case "$(uname -s)" in
    MINGW* | MSYS* | CYGWIN*) gradle=./gradlew.bat; python=python ;;
    *) gradle=./gradlew; python=python3 ;;
esac
"$python" -B scripts/test-release.py

"$gradle" --quiet :app:testDebugUnitTest :app:lintDebug
scripts/lint-repo.sh
echo "check: all passed."
