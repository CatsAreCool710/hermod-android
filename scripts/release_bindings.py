"""Check the packaged engine against the generated UniFFI interface."""
from pathlib import Path
import re
import subprocess
import tempfile
import zipfile


MACHINES = {"arm64-v8a": "AArch64", "armeabi-v7a": "ARM", "x86_64": "Advanced Micro Devices X86-64"}


def libraries(apk):
    entries = {}
    for abi in MACHINES:
        for library in ("libhermod_mobile.so", "libjnidispatch.so"):
            name = f"lib/{abi}/{library}"
            if apk.namelist().count(name) != 1 or not apk.getinfo(name).file_size:
                raise ValueError(f"missing, duplicate or empty {name}")
            entries[name] = abi
    return entries


def check_symbols(elf, abi, expected):
    machine = re.search(r"^\s*Machine:\s+(.+?)\s*$", elf, re.M)
    if not machine or machine[1] != MACHINES[abi]:
        raise ValueError(f"wrong ELF machine for {abi}")
    exported = set()
    for line in elf.splitlines():
        fields = line.split()
        if len(fields) >= 8 and fields[3:6] == ["FUNC", "GLOBAL", "DEFAULT"] and fields[6] != "UND":
            exported.add(fields[7].split("@")[0])
    missing = expected - exported
    if missing:
        raise ValueError(f"{abi} missing exports: {', '.join(sorted(missing))}")


def verify(path, bindings, readelf):
    expected = set(re.findall(r"\bexternal fun (\w+)\(", bindings.read_text(encoding="utf-8")))
    if not {"ffi_hermod_mobile_uniffi_contract_version", "uniffi_hermod_mobile_fn_constructor_talkkey_new"} <= expected:
        raise ValueError("incomplete generated UniFFI interface")
    with zipfile.ZipFile(path) as apk, tempfile.TemporaryDirectory() as tmp:
        for name, abi in libraries(apk).items():
            lib = Path(tmp) / "native.so"
            lib.write_bytes(apk.read(name))
            elf = subprocess.check_output([readelf, "-h", "--dyn-syms", "--wide", lib], text=True)
            check_symbols(elf, abi, expected if name.endswith("libhermod_mobile.so") else {"JNI_OnLoad"})
            print(f"Verified {name}")
    print(f"{len(expected)} native methods checked per ABI")
