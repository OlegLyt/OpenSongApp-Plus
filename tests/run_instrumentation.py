#!/usr/bin/env python3
"""Run every instrumented test in a distinct, bounded Gradle invocation."""
import os
from pathlib import Path
import re
import shutil
import signal
import subprocess
import sys
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parent.parent
UPSTREAM = ROOT / "upstream"
RESULTS = UPSTREAM / "app/build/outputs/androidTest-results/connected"
REPORTS = ROOT / "reports/instrumentation"
APP = "com.garethevans.church.opensongtablet.plus"
PER_TEST_SECONDS = 240


def discover_tests(source):
    cases = []
    for path in sorted(source.rglob("*")):
        if path.suffix not in (".java", ".kt"):
            continue
        text = path.read_text(encoding="utf-8")
        package = re.search(r"^\s*package\s+([\w.]+)", text, re.M)
        classname = (package.group(1) + "." if package else "") + path.stem
        methods = re.findall(r"@Test(?:\([^\n]*\))?\s+(?:public\s+)?(?:void|fun)\s+(\w+)\s*\(", text)
        # Fail closed if test annotation is not understood rather than silently omitting it.
        if len(methods) != len(re.findall(r"@Test\b", text)):
            raise ValueError(f"Unsupported test declaration: {path}")
        cases.extend((classname, name) for name in methods)
    if not cases or len(cases) != len(set(cases)):
        raise ValueError("No tests or duplicate test identifiers")
    return cases


def report_matches(directory, case):
    classname, name = case
    tests = [test for path in directory.rglob("TEST-*.xml")
             for test in ET.parse(path).getroot().iter("testcase")]
    return (len(tests) == 1 and tests[0].get("classname") == classname
            and tests[0].get("name") == name
            and not any(child.tag in ("failure", "error", "skipped") for child in tests[0]))


def run_bounded(command, timeout, cwd=None, output=None):
    process = subprocess.Popen(command, cwd=cwd, stdout=output,
                               stderr=subprocess.STDOUT if output else None, start_new_session=True)
    try:
        return process.wait(timeout=timeout)
    except subprocess.TimeoutExpired:
        print(f"::error::Command exceeded {timeout}s", flush=True)
        os.killpg(process.pid, signal.SIGTERM)
        try:
            process.wait(timeout=10)
        except subprocess.TimeoutExpired:
            os.killpg(process.pid, signal.SIGKILL)
            process.wait()
        return 124


def main():
    cases = discover_tests(UPSTREAM / "app/src/androidTest")
    REPORTS.mkdir(parents=True, exist_ok=True)
    print(f"Discovered {len(cases)} mandatory instrumented methods", flush=True)
    for classname, name in cases:
        print(f"  {classname}#{name}", flush=True)
    # Compile once, outside the per-test deadline.
    gradle = ["bash", "gradlew", "--daemon", "--no-configuration-cache", "--console=plain"]
    if run_bounded(gradle + [":app:assembleDebug", ":app:assembleDebugAndroidTest"], 600, UPSTREAM):
        return 1
    failed = []
    for index, case in enumerate(cases, 1):
        classname, name = case
        test_id = f"{classname}#{name}"
        destination = REPORTS / f"{index:02d}-{name}"
        destination.mkdir(parents=True, exist_ok=True)
        print(f"::group::[{index}/{len(cases)}] {test_id}", flush=True)
        # Clear only generated test reports so a previous success cannot mask a failure.
        if RESULTS.exists():
            shutil.rmtree(RESULTS)
        for package in (APP + ".test", APP):
            run_bounded(["adb", "shell", "am", "force-stop", package], 15)
        run_bounded(["adb", "logcat", "-c"], 15)
        # Live runner progress and the outer watchdog expose hangs even before JUnit starts.
        log_path = destination / "device.log"
        with log_path.open("w") as log:
            logger = subprocess.Popen(["adb", "logcat", "-v", "threadtime", "-s",
                                       "TestRunner:V", "AndroidJUnitRunner:V", "AndroidRuntime:E",
                                       "ActivityTaskManager:W", "GuitarStrumPlaybackTest:I",
                                       "MusicEngine:V", "AccPlaybackTest:I",
                                       "AudioTrack:W", "AudioFlinger:W", "Choreographer:I"], stdout=log, stderr=subprocess.STDOUT)
            try:
                result = run_bounded(gradle + [":app:connectedDebugAndroidTest",
                    f"-Pandroid.testInstrumentationRunnerArguments.class={test_id}",
                    "-Pandroid.testInstrumentationRunnerArguments.timeout_msec=120000"],
                    PER_TEST_SECONDS, UPSTREAM)
            finally:
                logger.terminate()
                try:
                    logger.wait(timeout=10)
                except subprocess.TimeoutExpired:
                    logger.kill()
                    logger.wait()
        # Preserve actual Gradle XML before the next invocation overwrites it.
        if RESULTS.exists():
            shutil.copytree(RESULTS, destination / "xml", dirs_exist_ok=True)
        passed = result == 0 and report_matches(destination, case)
        print(f"{'PASS' if passed else 'FAIL'} {test_id}: exit={result}", flush=True)
        for line in log_path.read_text(errors="replace").splitlines():
            if "GuitarStrumPlaybackTest" in line or "AccPlaybackTest" in line:
                print(line, flush=True)
        if not passed:
            failed.append(test_id)
            print(f"::error::{test_id} failed, timed out, or produced no matching result", flush=True)
            print(log_path.read_text(errors="replace")[-12000:], flush=True)
            run_bounded(gradle + ["--stop"], 30, UPSTREAM)
        print("::endgroup::", flush=True)
    print(f"Executed {len(cases)} mandatory methods; {len(failed)} failed: {failed}", flush=True)
    return int(bool(failed))


if __name__ == "__main__":
    sys.exit(main())
