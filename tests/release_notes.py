#!/usr/bin/env python3
"""Generate the bilingual release body from the maintainer-authored changelogs."""

import argparse
from dataclasses import dataclass
from datetime import date
from pathlib import Path
import re

VERSION = r"[0-9]+\.[0-9]+\.[0-9]+-(?:plus|custom)\.[0-9]+"
ROW = re.compile(
    rf"^\|\s*({VERSION})\s*\|\s*([0-9]+)\s*\|\s*"
    r"([0-9]{4}-[0-9]{2}-[0-9]{2})\s*\|\s*(.+?)\s*\|\s*$"
)
MAX_BLOCK_BYTES = 30 * 1024
MAX_BODY_BYTES = 60 * 1024


@dataclass(frozen=True)
class Entry:
    version: str
    build: int
    published: date
    changes: str


def parse_table(markdown: str) -> list[Entry]:
    entries = []
    for line in markdown.splitlines():
        if not re.match(r"^\|\s*[0-9]+\.[0-9]+\.", line):
            continue
        match = ROW.fullmatch(line)
        if match is None:
            raise ValueError("Malformed changelog version row")
        version, build, published, changes = match.groups()
        if not changes.strip() or "<!--" in changes:
            raise ValueError("Empty changelog description or reserved comment")
        entries.append(Entry(version, int(build), date.fromisoformat(published), changes))
    if not entries:
        raise ValueError("No changelog entries")
    if len({entry.version for entry in entries}) != len(entries):
        raise ValueError("Duplicate changelog version")
    if len({entry.build for entry in entries}) != len(entries):
        raise ValueError("Duplicate changelog build")
    if entries != sorted(entries, key=lambda entry: entry.build, reverse=True):
        raise ValueError("Changelog must be in descending build order")
    return entries


def notes_block(entries: list[Entry], locale: str) -> str:
    lines = [f"<!-- plus-notes:{locale} -->"]
    for entry in entries:
        if "-plus." not in entry.version:
            # Earlier Custom builds used a different application ID.
            continue
        lines.extend(("", f"### {entry.version}", ""))
        for change in re.split(r";\s+", entry.changes):
            lines.append(f"- {change.strip()}")
    lines.extend(("", "<!-- /plus-notes -->"))
    block = "\n".join(lines)
    if len(block.encode("utf-8")) > MAX_BLOCK_BYTES:
        raise ValueError(f"Release notes exceed the {locale} block size limit")
    return block


def render(version: str, english: str, ukrainian: str) -> str:
    if re.fullmatch(r"[0-9]+\.[0-9]+\.[0-9]+-plus\.[0-9]+", version) is None:
        raise ValueError("Expected a Plus release version")
    en_entries = parse_table(english)
    uk_entries = parse_table(ukrainian)
    en_identity = [(e.version, e.build, e.published) for e in en_entries]
    uk_identity = [(e.version, e.build, e.published) for e in uk_entries]
    if en_identity != uk_identity:
        raise ValueError("English and Ukrainian changelog versions/builds/dates differ")
    if en_entries[0].version != version:
        raise ValueError("Current release version is not the first changelog row")

    text = (
        f"OpenSongApp Plus {version} — unofficial GPL-3.0 modification.\n\n"
        "The signed APK, corresponding modified source archive and SHA-256 checksums "
        "are attached to this release.\n\n"
        "## Changes (including previous Plus releases)\n\n"
        + notes_block(en_entries, "en")
        + "\n\n## Зміни (включно з попередніми версіями Plus)\n\n"
        + notes_block(uk_entries, "uk")
        + "\n"
    )
    if len(text.encode("utf-8")) > MAX_BODY_BYTES:
        raise ValueError("Release notes exceed the body size limit")
    return text


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("version")
    parser.add_argument("--english", type=Path, required=True)
    parser.add_argument("--ukrainian", type=Path, required=True)
    parser.add_argument("--output", type=Path, required=True)
    args = parser.parse_args()
    args.output.write_text(
        render(
            args.version,
            args.english.read_text(encoding="utf-8"),
            args.ukrainian.read_text(encoding="utf-8"),
        ),
        encoding="utf-8",
    )


if __name__ == "__main__":
    main()
