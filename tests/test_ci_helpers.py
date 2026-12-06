"""Regression checks for the CI report gates themselves, using synthetic XML."""
import json
from pathlib import Path
import subprocess
import sys
import tempfile
import unittest
from xml.etree import ElementTree as ET

from compare_lint import fingerprints

HERE = Path(__file__).resolve().parent


class LintGateTests(unittest.TestCase):
    def setUp(self):
        self.directory = tempfile.TemporaryDirectory()
        self.root = Path(self.directory.name)
        self.before = self.root / "before.xml"
        self.after = self.root / "after.xml"
        self.report = self.root / "result.json"

    def tearDown(self):
        self.directory.cleanup()

    def lint_xml(self, path, records, project):
        root = ET.Element("issues")
        for severity, code, number in records:
            issue = ET.SubElement(root, "issue", severity=severity,
                                  id=code, message="Example")
            ET.SubElement(issue, "location", file=str(project / "app/src/A.java"),
                          line=str(number))
        ET.ElementTree(root).write(path)

    def run_gate(self, known=None):
        return subprocess.run(
            [sys.executable, str(HERE / "compare_lint.py"),
             "--baseline", str(self.before), "--patched", str(self.after),
             "--baseline-root", str(self.root / "base"),
             "--patched-root", str(self.root / "plus"), "--report", str(self.report)] + (["--known-plus", str(known)] if known else []),
            capture_output=True, text=True)

    def test_inherited_error_line_change_is_not_new(self):
        self.lint_xml(self.before, [("Error", "Example", 1)], self.root / "base")
        self.lint_xml(self.after, [("Error", "Example", 2)], self.root / "plus")
        self.assertEqual(self.run_gate().returncode, 0)
        self.assertEqual(json.loads(self.report.read_text())["introduced"], [])

    def test_new_duplicate_error_is_counted(self):
        self.lint_xml(self.before, [("Error", "Example", 1)], self.root / "base")
        self.lint_xml(self.after, [("Error", "Example", 2), ("Error", "Example", 3)],
                      self.root / "plus")
        self.assertNotEqual(self.run_gate().returncode, 0)

    def test_new_warning_reported(self):
        self.lint_xml(self.before, [], self.root / "base")
        self.lint_xml(self.after, [("Warning", "Example", 3)], self.root / "plus")
        self.assertEqual(self.run_gate().returncode, 0)
        self.assertEqual(len(json.loads(self.report.read_text())["introduced"]), 1)

    def test_lint_internal_error_always_blocks(self):
        self.lint_xml(self.before, [("Error", "LintError", 1)], self.root / "base")
        self.lint_xml(self.after, [("Error", "LintError", 2)], self.root / "plus")
        self.assertNotEqual(self.run_gate().returncode, 0)


    def test_known_plus_translation_is_reported_and_new_duplicate_blocks(self):
        self.lint_xml(self.before, [], self.root / "base")
        self.lint_xml(self.after, [("Error", "MissingTranslation", 1)], self.root / "plus")
        known = self.root / "known.json"
        known.write_text(json.dumps({"issues": [{"id": "MissingTranslation", "severity": "Error",
                         "message": "Example", "locations": ["app/src/A.java"], "count": 1}]}))
        self.assertEqual(self.run_gate(known).returncode, 0)
        report = json.loads(self.report.read_text())
        self.assertEqual(len(report["known_plus"]), 1)
        self.assertEqual(report["new"], [])
        self.lint_xml(self.after, [("Error", "MissingTranslation", 1), ("Error", "MissingTranslation", 2)], self.root / "plus")
        self.assertNotEqual(self.run_gate(known).returncode, 0)


class TestReportGateTests(unittest.TestCase):
    def check_gate(self, tests=None, failures=0, errors=0, skipped=0):
        with tempfile.TemporaryDirectory() as directory:
            if tests is not None:
                Path(directory, "TEST-synthetic.xml").write_text(
                    f'<testsuite tests="{tests}" failures="{failures}"'
                    f' errors="{errors}" skipped="{skipped}"/>')
            return subprocess.run(
                [sys.executable, str(HERE / "require_results.py"), directory],
                capture_output=True, text=True).returncode

    def test_success(self):
        self.assertEqual(self.check_gate(2), 0)

    def test_empty(self):
        self.assertNotEqual(self.check_gate(), 0)

    def test_zero(self):
        self.assertNotEqual(self.check_gate(0), 0)

    def test_failure(self):
        self.assertNotEqual(self.check_gate(1, failures=1), 0)

    def test_error(self):
        self.assertNotEqual(self.check_gate(1, errors=1), 0)

    def test_skip(self):
        self.assertNotEqual(self.check_gate(2, skipped=1), 0)


if __name__ == "__main__":
    unittest.main()
