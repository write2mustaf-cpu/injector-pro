#!/usr/bin/env python3
"""Source policy gate: fails on the markers this project forbids in shipped code."""

from __future__ import annotations

import re
import sys
from pathlib import Path

ROOTS = ["app", "core", "engine", "payload"]
SUFFIXES = {".kt", ".java"}

FORBIDDEN = [
    (re.compile(r"\b(TODO|FIXME|XXX)\b"), "TODO/FIXME/XXX marker"),
    (re.compile(r"printStackTrace|System\.(out|err)\.print"), "console output"),
    (re.compile(r"WebView", re.IGNORECASE), "WebView usage (the UI must stay native)"),
]

# A swallowed exception is the one empty block this project never accepts.
EMPTY_CATCH = re.compile(r"catch\s*\([^)]*\)\s*\{\s*\}")


def sources() -> list[Path]:
    found: list[Path] = []
    for root in ROOTS:
        base = Path(root)
        if not base.is_dir():
            continue
        for path in base.rglob("*"):
            if path.suffix in SUFFIXES and "/src/" in path.as_posix():
                found.append(path)
    return sorted(found)


def main() -> int:
    files = sources()
    failures: list[str] = []

    for path in files:
        text = path.read_text(encoding="utf-8", errors="replace")
        for line_no, line in enumerate(text.splitlines(), start=1):
            for pattern, label in FORBIDDEN:
                if pattern.search(line):
                    failures.append(f"{path}:{line_no}: {label}: {line.strip()[:120]}")
        for match in EMPTY_CATCH.finditer(text):
            line_no = text.count("\n", 0, match.start()) + 1
            snippet = " ".join(match.group(0).split())[:120]
            failures.append(f"{path}:{line_no}: swallowed exception: {snippet}")

    if failures:
        print("✖ source policy failed")
        for failure in failures:
            print(f"    {failure}")
        return 1

    print(f"✔ source policy passed ({len(files)} files)")
    return 0


if __name__ == "__main__":
    sys.exit(main())
