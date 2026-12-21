"""Check the actual release APK after shrinking, including the signed artifact."""
import os
from pathlib import Path
import re
import sys

from release_bindings import verify


app = Path(__file__).resolve().parents[1] / "app"
sdk = Path(os.environ["ANDROID_HOME"])
ndk = re.search(r'ndkVersion = "([^"]+)"', (app / "build.gradle.kts").read_text(encoding="utf-8"))[1]
tool = "llvm-readelf.exe" if os.name == "nt" else "llvm-readelf"
readelf, = (sdk / "ndk" / ndk).glob(f"toolchains/llvm/prebuilt/*/bin/{tool}")
verify(Path(sys.argv[1]), app / "build/generated/uniffi/uniffi/hermod_mobile/hermod_mobile.kt", readelf)
