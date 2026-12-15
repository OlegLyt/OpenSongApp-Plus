"""Verify the offline bank as packaged by prepare.sh."""
import os
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parent.parent / 'upstream/app/src/main'


class InstrumentAssets(unittest.TestCase):
    def test_all_recordings_and_notices(self):
        assets = ROOT / 'assets'
        if not (assets / 'music').exists() and not os.getenv('CI'):
            self.skipTest('Prepare the upstream tree first')
        for directory, low, high in [('music/p', 21, 108), ('music/b', 40, 100),
                                     ('music/u', 60, 100), ('plus/steel', 40, 100)]:
            folder = assets / directory
            self.assertEqual({p.name for p in folder.glob('*.pcm')},
                             {f'{i}.pcm' for i in range(low, high + 1)})
            for path in folder.glob('*.pcm'):
                pcm = path.read_bytes()
                self.assertEqual(len(pcm) % 2, 0, path)
                if directory == 'music/p':
                    self.assertTrue(3 * 22050 <= len(pcm) // 2 <= 4 * 22050, path)
                    if path.name == '45.pcm':
                        # A2 must remain audible up to beat four's last eighth
                        # of a whole note at 100 BPM, beyond the old 1.75 s cap.
                        self.assertTrue(any(pcm[2 * 46305:2 * 52920]), path)
                else:
                    self.assertTrue(0 < len(pcm) <= 77174, path)
                self.assertTrue(any(pcm), path)
        for directory in ('music', 'plus/steel'):
            self.assertIn('Attribution 3.0', (assets / directory / 'NOTICE').read_text())
        self.assertFalse((assets / 'ABC/chord-piano.html').exists())
        self.assertTrue((assets / 'ABC/abc.html').is_file())
