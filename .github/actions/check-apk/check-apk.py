#!/usr/bin/env python3
"""Verify that the distributable is a single APK with the expected native payload."""

import argparse
import glob
from pathlib import Path, PurePosixPath
import zipfile


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("pattern")
    parser.add_argument("native", choices=("arm64-v8a", "none"))
    args = parser.parse_args()
    apks = [Path(name) for name in glob.glob(args.pattern) if Path(name).is_file()]
    if len(apks) != 1:
        parser.error(f"expected exactly one APK matching {args.pattern!r}, found {len(apks)}")
    expected = {"arm64-v8a"} if args.native == "arm64-v8a" else set()
    actual = set()
    with zipfile.ZipFile(apks[0]) as archive:
        for name in archive.namelist():
            if not name.endswith(".so"):
                continue
            library = PurePosixPath(name)
            if len(library.parts) != 3 or library.parts[0] != "lib":
                parser.error(f"unexpected native library path: {name}")
            abi = library.parts[1]
            actual.add(abi)
            if abi == "arm64-v8a":
                with archive.open(name) as source:
                    header = source.read(20)
                if header[:6] != b"\x7fELF\x02\x01" or int.from_bytes(header[18:20], "little") != 183:
                    parser.error(f"expected AArch64 ELF: {name}")
    if actual != expected:
        parser.error(f"expected native ABIs {sorted(expected)}, found {sorted(actual)}")
    print(apks[0])


if __name__ == "__main__":
    main()
