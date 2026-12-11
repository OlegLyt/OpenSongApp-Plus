import unittest

from release_notes import MAX_BLOCK_BYTES, parse_table, render


def table(first, second="Another change.", third="Old version."):
    return (
        "| Version | Build | Date | Changes |\n"
        "|---|---:|---|---|\n"
        f"| 7.0.5-plus.27 | 537 | 2026-12-11 | {first} |\n"
        f"| 7.0.5-plus.26 | 536 | 2026-12-07 | {second} |\n"
        f"| 7.0.5-custom.5 | 515 | 2026-12-05 | {third} |\n"
    )


class ReleaseNotesTests(unittest.TestCase):
    def test_bilingual_structured_history(self):
        result = render(
            "7.0.5-plus.27",
            table("Upgrade screen; cancel download.", "Capo color."),
            table("Екран оновлення; скасування завантаження.", "Колір каподастра."),
        )
        self.assertIn("<!-- plus-notes:en -->", result)
        self.assertIn("<!-- plus-notes:uk -->", result)
        self.assertEqual(2, result.count("<!-- /plus-notes -->"))
        self.assertEqual(2, result.count("### 7.0.5-plus.27"))
        self.assertIn("- Upgrade screen\n- cancel download.", result)
        self.assertIn("- Екран оновлення\n- скасування завантаження.", result)
        self.assertIn("### 7.0.5-plus.26\n\n- Capo color.", result)
        self.assertIn("### 7.0.5-plus.26\n\n- Колір каподастра.", result)
        self.assertNotIn("### 7.0.5-custom.5", result)
        self.assertLess(
            result.index("### 7.0.5-plus.27"), result.index("### 7.0.5-plus.26")
        )

    def test_locale_identity_mismatch(self):
        with self.assertRaisesRegex(ValueError, "differ"):
            render(
                "7.0.5-plus.27",
                table("Valid"),
                table("Дійсний").replace("2026-12-07", "2026-12-08"),
            )

    def test_stale_changelog(self):
        with self.assertRaisesRegex(ValueError, "first changelog row"):
            render("7.0.5-plus.28", table("Valid"), table("Дійсний"))

    def test_duplicate_or_malformed_rows(self):
        source = table("Valid")
        with self.assertRaisesRegex(ValueError, "Duplicate"):
            parse_table(source + source)
        with self.assertRaisesRegex(ValueError, "Malformed"):
            parse_table(source.replace("537", "incorrect"))

    def test_reject_empty_or_reserved_notes(self):
        for notes in ("   ", "<!-- /plus-notes -->"):
            with self.subTest(notes=notes):
                with self.assertRaises(ValueError):
                    parse_table(table(notes))

    def test_utf8_size_bound(self):
        with self.assertRaisesRegex(ValueError, "size limit"):
            render(
                "7.0.5-plus.27",
                table("Valid"),
                table("Ю" * MAX_BLOCK_BYTES),
            )


if __name__ == "__main__":
    unittest.main()
