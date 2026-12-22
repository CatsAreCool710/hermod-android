"""Run without a phone, SDK, signing key or network access."""
from pathlib import Path
import unittest
import zipfile
import tempfile

ROOT = Path(__file__).resolve().parents[1]


class Release(unittest.TestCase):
    def test_check_and_signed_jobs_validate_their_own_release(self):
        checks = (ROOT / ".github/workflows/check.yml").read_text()
        signed = (ROOT / ".github/workflows/apk.yml").read_text()
        for job in (checks, signed):
            self.assertIn(":app:assembleRelease", job)
            self.assertIn("scripts/check-release.py", job)
        self.assertIn("scripts/test-bindings.sh", checks)
        self.assertNotIn("matrix.name", checks)
        self.assertEqual(checks.count("run: ./gradlew "), 1)

    def test_bindings_use_the_host_tool_and_track_their_inputs(self):
        build = (ROOT / "app/build.gradle.kts").read_text(encoding="utf-8")
        task = build.split("val generateBindings =", 1)[1].split('tasks.named("preBuild")', 1)[0]
        self.assertIn('"hermod-bindgen"', task)
        self.assertNotIn('"-p", "hermod-mobile"', task)
        self.assertIn('"--locked"', task)
        self.assertIn("dependsOn(buildEngineTasks)", task)
        self.assertIn("inputs.file(library)", task)
        self.assertIn('"Cargo.lock"', task)
        self.assertIn('"crates/hermod-bindgen"', task)
        self.assertIn("uniffi.toml", task)
        self.assertIn("outputs.dir(bindingsDir)", task)

    def test_every_abi_must_have_both_libraries(self):
        from release_bindings import libraries
        with tempfile.TemporaryDirectory() as tmp:
            path = Path(tmp) / "partial.apk"
            with zipfile.ZipFile(path, "w") as apk:
                for arch in ("x86_64", "armeabi-v7a"):
                    for name in ("libhermod_mobile.so", "libjnidispatch.so"):
                        apk.writestr(f"lib/{arch}/{name}", b"fixture")
            with zipfile.ZipFile(path) as apk, self.assertRaisesRegex(ValueError, "arm64-v8a"):
                libraries(apk)

    def test_a_missing_symbol_or_wrong_machine_fails(self):
        from release_bindings import check_symbols
        elf = "  Machine: AArch64\n  2: 01234 56 FUNC GLOBAL DEFAULT 12 uniffi_hermod_mobile_fn_test\n"
        symbols = {"uniffi_hermod_mobile_fn_test"}
        check_symbols(elf, "arm64-v8a", symbols)
        with self.assertRaisesRegex(ValueError, "x86_64"):
            check_symbols(elf, "x86_64", symbols)
        for missing in (elf.replace(" 12 ", " UND "), elf.replace("GLOBAL", "LOCAL"), elf.splitlines()[0]):
            with self.assertRaisesRegex(ValueError, "fn_test"):
                check_symbols(missing, "arm64-v8a", symbols)


if __name__ == "__main__":
    unittest.main()
