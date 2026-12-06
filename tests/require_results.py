#!/usr/bin/env python3
"""Fail if Gradle succeeded without executing the test suite."""
import pathlib
import sys
import xml.etree.ElementTree as ET

root = pathlib.Path(sys.argv[1])
tests = failures = errors = skipped = 0
for path in root.rglob("TEST-*.xml"):
    report = ET.parse(path).getroot()
    if report.tag == "testsuite":
        suites = [report]
    elif report.tag == "testsuites":
        suites = list(report.findall("testsuite"))
    else:
        raise SystemExit(f"Unrecognized test report XML: {path.name}")
    for suite in suites:
        tests += int(suite.get("tests", 0))
        failures += int(suite.get("failures", 0))
        errors += int(suite.get("errors", 0))
        skipped += int(suite.get("skipped", 0))
print(f"Tests: {tests}, passed: {tests-failures-errors-skipped}, failures: {failures}, errors: {errors}, skipped: {skipped}")
if tests == 0 or skipped or failures or errors:
    raise SystemExit("Required tests did not complete successfully")
