import tempfile
from pathlib import Path
import unittest

from run_instrumentation import discover_tests, report_matches


class InstrumentationGateTest(unittest.TestCase):
    def test_discovery_includes_java_and_kotlin(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            (root / "Example.java").write_text("package example;\n@Test public void one() {}\n")
            (root / "Other.kt").write_text("@Test\n fun two() {}\n")
            self.assertEqual([("example.Example", "one"), ("Other", "two")], discover_tests(root))

    def test_unknown_test_declaration_fails_closed(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            (root / "Example.java").write_text("@Test somethingUnsupported")
            with self.assertRaises(ValueError):
                discover_tests(root)

    def test_gate_requires_exact_single_passing_method(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            report = root / "TEST-device.xml"
            report.write_text('<testsuite tests="1"><testcase classname="example.Example" name="one"/></testsuite>')
            self.assertTrue(report_matches(root, ("example.Example", "one")))
            self.assertFalse(report_matches(root, ("example.Example", "two")))
            report.write_text('<testsuite tests="1"><testcase classname="example.Example" name="one"><failure/></testcase></testsuite>')
            self.assertFalse(report_matches(root, ("example.Example", "one")))
            report.unlink()
            self.assertFalse(report_matches(root, ("example.Example", "one")))
