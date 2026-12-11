"""Unit tests for the static checker itself (stdlib; no Android SDK needed)."""
from pathlib import Path
import tempfile
import unittest
import zipfile

import check_static as checker


class StaticCheckerTest(unittest.TestCase):
    def test_format_tokens_reorder_by_position(self):
        self.assertEqual(
            checker.format_signature("%1$s has %2$d files"),
            checker.format_signature("%2$d файлів має %1$s"),
        )

    def test_format_changed_type_is_detected(self):
        self.assertNotEqual(checker.format_signature("%1$d"), checker.format_signature("%1$s"))

    def test_format_changed_datetime_is_detected(self):
        self.assertNotEqual(checker.format_signature("%1$tY"), checker.format_signature("%1$ty"))

    def test_format_implicit_order_matters(self):
        self.assertNotEqual(checker.format_signature("%d %s"), checker.format_signature("%s %d"))

    def test_format_relative_reuse(self):
        self.assertEqual(checker.format_signature("%s %<s"), checker.format_signature("%1$s %1$s"))

    def test_format_literal_percentage(self):
        self.assertEqual(checker.format_signature("100% larger"), checker.format_signature("100% більше"))

    def test_format_literal_escape(self):
        self.assertNotEqual(checker.format_signature("%2$d %%"), checker.format_signature("%2$d"))

    def test_secret_findings_redacted(self):
        # Synthetic test-only value, broken across literals to avoid a source
        # scanner mistaking the fixture itself for a credential.
        sample = b"AI" + b"za" + b"0" * 35
        findings = checker.scan_entries([("sample.java", sample)])
        self.assertTrue(findings)
        self.assertNotIn(sample.decode(), str(checker.redacted_findings(findings)))
        self.assertEqual(checker.redacted_findings(findings),
                         [{"rule": "google-key", "location": "sample.java", "count": 1}])

    def test_exact_configured_secret_is_redacted(self):
        secret = b"test value not matching a known format"
        outcomes = checker.scan_entries([("build.log", secret)], {"FIXTURE": secret})
        self.assertEqual(checker.redacted_findings(outcomes),
                         [{"rule": "configured-secret-FIXTURE", "location": "build.log", "count": 1}])
        self.assertNotIn(secret.decode(), str(checker.redacted_findings(outcomes)))

    def test_private_material_file_and_archive(self):
        with tempfile.TemporaryDirectory() as directory:
            archive = Path(directory) / "source.zip"
            with zipfile.ZipFile(archive, "w") as handle:
                handle.writestr("OpenSongApp-Plus/local.properties", "some property")
            report = checker.redacted_findings(checker.scan_entries(checker.zip_entries(archive)))
            self.assertEqual(report, [{"rule": "private-file", "location": "local.properties", "count": 1}])

    def test_new_secret_at_different_path_detected(self):
        fixture = b"AI" + b"za" + b"X" * 35
        original = checker.scan_entries([("original.java", fixture)])
        modified = checker.scan_entries([("original.java", fixture), ("new.java", fixture)])
        self.assertEqual(checker.redacted_findings(modified - original),
                         [{"rule": "google-key", "location": "new.java", "count": 1}])

    def test_xml_and_localization(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            res = root / "app/src/main/res"
            default = res / "values"
            uk = res / "values-uk"
            default.mkdir(parents=True)
            uk.mkdir(parents=True)
            (default / "strings.xml").write_text(
                '<resources><string name="a">%1$d</string>'
                '<string name="b" translatable="false">excluded</string>'
                '<string name="c">Line\\nBreak</string>'
                '<string name="d">Translate</string></resources>', encoding="utf-8")
            (uk / "strings.xml").write_text(
                '<resources><string name="a">%1$s</string>'
                '<string name="c">Line Break</string></resources>', encoding="utf-8")
            (uk / "invalid.xml").write_text("<resources>", encoding="utf-8")
            issues, counts = checker.resource_audit(root)
            self.assertEqual(counts["translatable_resources"], 3)
            self.assertEqual(counts["uk_translated_resources"], 2)
            self.assertEqual(issues[("uk-format-placeholder", "string/a (missing 1:d)")], 1)
            self.assertEqual(issues[("uk-format-placeholder", "string/a (extra 1:s)")], 1)
            self.assertEqual(issues[("uk-special-escape", r"string/c (missing \n)")], 1)
            self.assertEqual(issues[("uk-missing", "string/d")], 1)
            self.assertEqual(issues[("xml-invalid", "app/src/main/res/values-uk/invalid.xml")], 1)

    def test_version_identity_and_mismatch(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            (root / "app").mkdir()
            (root / "README.md").write_text("Current version: **7.0.6-plus.29 (build 539)**")
            gradle = root / "app/build.gradle"
            gradle.write_text('applicationId = "' + checker.APP_ID + '"\n'
                              "versionName = '7.0.6-plus.29'\nversionCode = 539\n")
            self.assertEqual(checker.version_audit(root, root), {})
            gradle.write_text(gradle.read_text().replace("539", "999"))
            self.assertTrue(checker.version_audit(root, root))


if __name__ == "__main__":
    unittest.main()
