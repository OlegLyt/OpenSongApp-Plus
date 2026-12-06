#!/usr/bin/env python3
"""Compare Android resources with the pinned upstream and detect known secret formats.

Reports omit credential values and XML contents. This is not a proof of absence
of secrets or of linguistic correctness, nor a replacement for Android Lint.
"""
import argparse
from collections import Counter
import hashlib
import json
import os
from pathlib import Path, PurePosixPath
import re
import subprocess
import sys
import xml.etree.ElementTree as ET
import zipfile

PIN = "4d70eb02d7210218ab3f939b557c59429ed5cb59"
APP_ID = "com.garethevans.church.opensongtablet.plus"
# These arrays contain capability identifiers or public certificate material,
# rather than translatable text.
NON_LANGUAGE_ARRAYS = {
    "android_wear_capabilities",
    "com_google_android_gms_fonts_certs_dev",
    "com_google_android_gms_fonts_certs_prod",
}
TEXT_TYPES = {"string", "string-array", "plurals"}
# Android uses Java Formatter placeholders. Literal percentages are not tokens.
FORMAT = re.compile(r"%(?:(\d+)\$)?([-#+ 0,(<]*)(?:\d+)?(?:\.\d+)?([tT]?)([a-zA-Z%])")
VALID_CONVERSIONS = set("bBhHsScCdoxXeEfgGaA%n")
ESCAPES = re.compile(r"\\(?:\\|n|t|u[0-9a-fA-F]{4})")
# Only known credential shapes, never print their matches. A generic secret
# scanner cannot conclusively recognize every possible password/key.
SECRET_PATTERNS = {
    "google-key": re.compile(rb"\bAIza[0-9A-Za-z_-]{35}\b"),
    "private-key": re.compile(rb"-----BEGIN (?:[A-Z0-9]+ )*PRIVATE KEY-----"),
    "github-token": re.compile(rb"\b(?:gh[pousr]_[A-Za-z0-9]{36,255}|github_pat_[A-Za-z0-9_]{40,255})\b"),
    "aws-access-id": re.compile(rb"\b(?:AKIA|ASIA)[0-9A-Z]{16}\b"),
}
FORBIDDEN_FILENAMES = {"local.properties", ".env"}
PRIVATE_SUFFIXES = {".jks", ".keystore", ".p12", ".pfx"}


def text_of(element):
    return "".join(element.itertext())


def format_signature(value):
    """Account for explicit indexing, relative reuse, and ordered arguments."""
    result = Counter()
    next_index = 1
    previous_index = None
    for match in FORMAT.finditer(value):
        position, flags, time_prefix, conversion = match.groups()
        if conversion in {"%", "n"} and not time_prefix:
            result[(0, conversion)] += 1
            continue
        if not time_prefix and conversion not in VALID_CONVERSIONS:
            continue
        # A bare percentage followed by spaces is commonly ordinary prose.
        if not position and flags.startswith(" ") and (
            conversion not in "doxXeEfgGaA" or
            (match.end() < len(value) and value[match.end()].isalpha())
        ):
            continue
        if "<" in flags:
            index = previous_index
        elif position:
            index = int(position)
        else:
            index = next_index
            next_index += 1
        previous_index = index
        result[(index, time_prefix + conversion)] += 1
    return result


def resource_values(element):
    if element.tag == "string":
        return {"": element}
    if element.tag == "plurals":
        return {item.get("quantity"): item for item in element.findall("item")}
    return {str(i): item for i, item in enumerate(element.findall("item"))}


def tracked_files(root, include_untracked=False):
    options = ["git", "-C", str(root), "ls-files", "-z", "--cached"]
    if include_untracked:
        options.extend(["--others", "--exclude-standard"])
    data = subprocess.check_output(options)
    return sorted({s.decode("utf-8") for s in data.split(b"\0") if s})


def resource_audit(root):
    problems = Counter()
    resources = {"values": {}, "values-uk": {}}
    resource_files = 0
    for path in sorted(root.glob("*/src/main/res/**/*.xml")):
        resource_files += 1
        rel = path.relative_to(root).as_posix()
        try:
            document = ET.parse(path)
        except ET.ParseError:
            problems[("xml-invalid", rel)] += 1
            continue
        if path.parent.name not in resources:
            continue
        if path.relative_to(root).parts[0] != "app":
            continue
        for element in document.getroot():
            name = element.get("name")
            if element.tag not in TEXT_TYPES or not name:
                continue
            key = (element.tag, name)
            directory = path.parent.name
            if key in resources[directory]:
                problems[("duplicate-resource", f"{directory}/{element.tag}/{name}")] += 1
            resources[directory][key] = element

    for path in sorted(root.glob("*/src/main/AndroidManifest.xml")):
        resource_files += 1
        try:
            ET.parse(path)
        except ET.ParseError:
            problems[("xml-invalid", path.relative_to(root).as_posix())] += 1

    default = {
        key: element for key, element in resources["values"].items()
        if element.get("translatable") != "false" and key[1] not in NON_LANGUAGE_ARRAYS
    }
    ukrainian = resources["values-uk"]
    for key in sorted(default.keys() - ukrainian.keys()):
        problems[("uk-missing", "/".join(key))] += 1
    for key in sorted(ukrainian.keys() - resources["values"].keys()):
        problems[("uk-orphan", "/".join(key))] += 1
    for key in sorted(default.keys() & ukrainian.keys()):
        original = resource_values(default[key])
        translated = resource_values(ukrainian[key])
        if key[0] == "string-array" and original.keys() != translated.keys():
            problems[("uk-array-size", "/".join(key))] += 1
        if key[0] == "plurals" and "other" not in translated:
            problems[("uk-plural-other-missing", "/".join(key))] += 1
        # Ukrainian plural quantities can differ from English. Compare to
        # matching default quantity, or use its 'other' template.
        for slot, dst in translated.items():
            src = original.get(slot)
            if src is None and key[0] == "plurals":
                src = original.get("other")
            if src is None:
                continue
            location = "/".join((*key, slot)).rstrip("/")
            original_text, translated_text = text_of(src), text_of(dst)
            if default[key].get("formatted") != "false":
                src_signature = format_signature(original_text)
                dst_signature = format_signature(translated_text)
                for direction, delta in (("missing", src_signature - dst_signature),
                                         ("extra", dst_signature - src_signature)):
                    for (index, conversion), count in delta.items():
                        key_location = f"{location} ({direction} {index}:{conversion})"
                        problems[("uk-format-placeholder", key_location)] += count
            src_escapes = Counter(ESCAPES.findall(original_text))
            dst_escapes = Counter(ESCAPES.findall(translated_text))
            for direction, delta in (("missing", src_escapes - dst_escapes),
                                     ("extra", dst_escapes - src_escapes)):
                for escape, count in delta.items():
                    key_location = f"{location} ({direction} {escape})"
                    problems[("uk-special-escape", key_location)] += count
            if not translated_text.strip() and original_text.strip():
                problems[("uk-empty", location)] += 1
    return problems, {
        "xml_files": resource_files,
        "translatable_resources": len(default),
        "uk_translated_resources": len(default.keys() & ukrainian.keys()),
    }


def digest(data):
    # Used only privately for comparison; never emitted to reports or stdout.
    return hashlib.sha256(data).hexdigest()


def scan_entries(entries, exact_secrets=None):
    findings = Counter()
    exact_secrets = exact_secrets or {}
    for filename, data in entries:
        for key, secret in exact_secrets.items():
            count = data.count(secret)
            if count:
                findings[(f"configured-secret-{key}", filename, digest(secret))] += count
        name = PurePosixPath(filename).name.lower()
        if name in FORBIDDEN_FILENAMES or PurePosixPath(name).suffix in PRIVATE_SUFFIXES:
            findings[("private-file", filename, digest(data))] += 1
        if b"\0" in data[:4096]:
            continue
        for rule, pattern in SECRET_PATTERNS.items():
            for match in pattern.finditer(data):
                # Private key delimiters are universal; include whole file hash
                # to avoid allowing a replacement key in the same file.
                evidence = data if rule == "private-key" else match.group()
                findings[(rule, filename, digest(evidence))] += 1
    return findings


def file_entries(root, include_untracked=False):
    for name in tracked_files(root, include_untracked):
        path = root / name
        if path.is_file() and not path.is_symlink():
            yield name, path.read_bytes()


def zip_entries(path):
    with zipfile.ZipFile(path) as archive:
        for entry in archive.infolist():
            if not entry.is_dir():
                name = entry.filename
                prefix = "OpenSongApp-Plus/"
                name = name[len(prefix):] if name.startswith(prefix) else name
                yield name, archive.read(entry)


def redacted_findings(findings):
    report = Counter()
    for (rule, path, _fingerprint), count in findings.items():
        report[(rule, path)] += count
    return describe(report)


def describe(issues):
    return [
        {"rule": rule, "location": location, "count": count}
        for (rule, location), count in sorted(issues.items())
    ]


def version_audit(upstream, repo):
    problems = Counter()
    gradle = (upstream / "app/build.gradle").read_text(encoding="utf-8")
    readme = (repo / "README.md").read_text(encoding="utf-8")
    def one(pattern, content):
        matches = re.findall(pattern, content, flags=re.MULTILINE)
        if len(matches) != 1:
            raise ValueError("expected exactly one identity field")
        return matches[0]
    ident = {}
    try:
        ident["applicationId"] = one(r'^\s*applicationId\s*=\s*[\'"]([^\'"]+)', gradle)
        ident["versionName"] = one(r'^\s*versionName\s*=\s*[\'"]([^\'"]+)', gradle)
        ident["versionCode"] = int(one(r'^\s*versionCode\s*=\s*(\d+)', gradle))
        # Avoid including arbitrary identity values in reports if malformed.
        version = re.fullmatch(r"7\.0\.5-plus\.([1-9][0-9]*)", ident["versionName"])
        if not version or ident["versionCode"] != 510 + int(version[1]):
            problems[("version-name-code-mismatch", "app/build.gradle")] += 1
        if ident["applicationId"] != APP_ID:
            problems[("application-id-mismatch", "app/build.gradle")] += 1
        documentation = re.search(r"Current version: \*\*([^ ]+) \(build (\d+)\)\*\*", readme)
        if not documentation or (documentation[1], int(documentation[2])) != (
            ident["versionName"], ident["versionCode"]
        ):
            problems[("readme-version-mismatch", "README.md")] += 1
    except ValueError:
        problems[("version-fields-invalid", "app/build.gradle")] += 1
    return problems


def verify_pin(path):
    return subprocess.check_output(["git", "-C", str(path), "rev-parse", "HEAD"], text=True).strip() == PIN


def main(argv=None):
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--upstream", type=Path, help="patched upstream tree")
    parser.add_argument("--baseline", type=Path, help="pristine pinned upstream tree")
    parser.add_argument("--repo", default=Path("."), type=Path, help="Plus repo")
    parser.add_argument("--report", required=True, type=Path)
    parser.add_argument("--archive", type=Path, help="also check pre-key source ZIP")
    parser.add_argument("--log", type=Path, action="append", default=[], help="scan a captured text log; repeatable")
    parser.add_argument("--sensitive-env", action="append", default=[],
                        help="check exact nonempty values of named environment variables, never output values")
    parser.add_argument("--logs-only", action="store_true",
                        help="scan captured logs only, never print raw contents")
    args = parser.parse_args(argv)
    secrets = {}
    for variable in args.sensitive_env:
        value = os.environ.get(variable)
        if not value:
            parser.error("a requested sensitive environment variable is missing or empty")
        secrets[variable] = value.encode()
    if args.logs_only:
        if not args.log:
            parser.error("--logs-only requires at least one --log")
        findings = scan_entries(((path.name, path.read_bytes()) for path in args.log), secrets)
        report = {"passed": not bool(findings), "secrets": {"logs": redacted_findings(findings)}}
        args.report.parent.mkdir(parents=True, exist_ok=True)
        args.report.write_text(json.dumps(report, indent=2) + "\n", encoding="utf-8")
        print("Log audit:", "passed" if not findings else "failed")
        return int(bool(findings))
    if not args.upstream or not args.baseline:
        parser.error("--upstream and --baseline are required unless --logs-only")
    before, before_counts = resource_audit(args.baseline)
    after, after_counts = resource_audit(args.upstream)
    identity = version_audit(args.upstream, args.repo)
    pristine = verify_pin(args.baseline) and not subprocess.check_output(
        ["git", "-C", str(args.baseline), "status", "--porcelain"]
    )
    fixed_head = verify_pin(args.upstream)
    baseline_secrets = scan_entries(file_entries(args.baseline), secrets)
    patched_secrets = scan_entries(file_entries(args.upstream, include_untracked=True), secrets)
    repo_secrets = scan_entries(file_entries(args.repo, include_untracked=True), secrets)
    # The baseline may contain known historical credential-shaped strings, but
    # explicitly configured secret values must never be allowed even if present
    # in upstream.
    baseline_secrets = Counter({key: value for key, value in baseline_secrets.items()
                                if not key[0].startswith("configured-secret-")})
    report = {
        "pinned_clean_baseline": bool(pristine),
        "pinned_patched_head": fixed_head,
        "resources": {
            "baseline": before_counts,
            "plus": after_counts,
            "inherited": describe(before & after),
            "resolved": describe(before - after),
            "new": describe(after - before),
        },
        "identity": describe(identity),
        "secrets": {
            "inherited": redacted_findings(baseline_secrets & patched_secrets),
            "plus_new": redacted_findings(patched_secrets - baseline_secrets),
            "repo": redacted_findings(repo_secrets),
        },
    }
    failed = (
        not pristine or not fixed_head or bool(after - before) or bool(identity)
        or bool(patched_secrets - baseline_secrets) or bool(repo_secrets)
    )
    if args.archive:
        archived_secrets = scan_entries(zip_entries(args.archive), secrets)
        report["secrets"]["archive_inherited"] = redacted_findings(archived_secrets & baseline_secrets)
        report["secrets"]["archive_new"] = redacted_findings(archived_secrets - baseline_secrets)
        failed = failed or bool(archived_secrets - baseline_secrets)
    if args.log:
        log_secrets = scan_entries(((path.name, path.read_bytes()) for path in args.log), secrets)
        report["secrets"]["logs"] = redacted_findings(log_secrets)
        failed = failed or bool(log_secrets)
    report["passed"] = not failed
    args.report.parent.mkdir(parents=True, exist_ok=True)
    args.report.write_text(json.dumps(report, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    print("Static audit:", "passed" if not failed else "failed")
    print("Report:", args.report)
    return int(failed)


if __name__ == "__main__":
    sys.exit(main())
