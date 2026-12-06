#!/usr/bin/env python3
"""Compare lint issue multiplicities against the exact unmodified upstream."""
import argparse
from collections import Counter
from pathlib import Path
import xml.etree.ElementTree as ET
import json
import sys


def fingerprints(report, project):
    root = ET.parse(report).getroot()
    if root.tag != "issues":
        raise ValueError(f"Unexpected lint report: {report}")
    result = Counter()
    project = Path(project).resolve()
    for issue in root.findall("issue"):
        locations = []
        for location in issue.findall("location"):
            p = Path(location.get("file", ""))
            if p.is_absolute():
                try:
                    p = p.relative_to(project)
                except ValueError:
                    pass
            # lint reports may use an absolute or module-relative path
            locations.append(str(p))
        # Line positions can change without introducing a new issue.
        key = (issue.attrib["id"], issue.attrib["severity"],
               issue.attrib["message"].replace(str(project), "<project>"), tuple(locations))
        result[key] += 1
    return result


def rows(counter):
    return [{"id": k[0], "severity": k[1], "message": k[2],
             "locations": list(k[3]), "count": count}
            for k, count in sorted(counter.items())]


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--baseline", required=True)
    parser.add_argument("--patched", required=True)
    parser.add_argument("--baseline-root", default="baseline")
    parser.add_argument("--patched-root", default="upstream")
    parser.add_argument("--report", required=True)
    parser.add_argument("--known-plus", type=Path)
    args = parser.parse_args()
    baseline = fingerprints(args.baseline, args.baseline_root)
    patched = fingerprints(args.patched, args.patched_root)
    introduced = patched - baseline
    inherited = baseline & patched
    removed = baseline - patched
    documented = Counter()
    if args.known_plus:
        data = json.loads(args.known_plus.read_text(encoding="utf-8"))
        for item in data["issues"]:
            key = (item["id"], item["severity"], item["message"], tuple(item["locations"]))
            # Only exact, previously observed MissingTranslation findings may
            # be documented here; all other errors and internal errors block.
            if key[0] != "MissingTranslation" or key[1] != "Error":
                raise ValueError("Unexpected known Plus lint finding")
            documented[key] += item["count"]
    known_plus = introduced & documented
    new = introduced - known_plus
    report = {
        "baseline_count": sum(baseline.values()),
        "patched_count": sum(patched.values()),
        "inherited": rows(inherited),
        "introduced": rows(introduced),
        "known_plus": rows(known_plus),
        "new": rows(new),
        "resolved_known_plus": rows(documented - introduced),
        "removed": rows(removed),
    }
    path = Path(args.report)
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(report, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    errors = sum(c for k, c in new.items() if k[1].lower() in {"fatal", "error"})
    warnings = sum(c for k, c in new.items() if k[1].lower() == "warning")
    print(f"Lint: {sum(inherited.values())} inherited, {sum(removed.values())} removed, "
          f"{sum(introduced.values())} introduced versus upstream; {sum(known_plus.values())} documented existing Plus translation findings; "
          f"{sum(new.values())} new ({errors} errors/fatal, {warnings} warnings).")
    # New warnings are reported explicitly; new error/fatal issues block release.
    internal = sum(c for k, c in patched.items() if k[0] == "LintError") + sum(c for k, c in baseline.items() if k[0] == "LintError")
    if internal:
        print(f"Lint internal errors: {internal}; results cannot be trusted.")
    return int(errors != 0 or internal != 0)


if __name__ == "__main__":
    sys.exit(main())
