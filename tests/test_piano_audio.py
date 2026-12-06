"""Exercise the trusted piano player script without accessing the network."""
import os
from pathlib import Path
import subprocess
import unittest

ROOT = Path(__file__).resolve().parent.parent


class PianoAudioTests(unittest.TestCase):
    def test_piano_player_routes_and_cancels(self):
        asset = ROOT / "upstream/app/src/main/assets/ABC/chord-piano.html"
        if not asset.is_file():
            if os.environ.get("CI"):
                self.fail("Prepared piano audio asset is missing")
            self.skipTest("Prepare the pinned upstream tree before running this integration check")
        result = subprocess.run(
            ["node", str(ROOT / "tests/test-chord-piano.js"), str(asset)],
            capture_output=True, text=True, timeout=30)
        self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
        self.assertIn("Instrument chord routing:", result.stdout)
