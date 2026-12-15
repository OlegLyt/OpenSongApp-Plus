#!/usr/bin/env python3
"""Build offline piano, banjo and ukulele PCM with the steel guitar decoder."""

import argparse
import hashlib
from pathlib import Path
import shutil
import tempfile

from prepare_steel_samples import RATE, decode_pcm, name_for_midi, parse_bank

# Programs 0 and 105. Retain exact individual recordings throughout both ranges.
FLUID = {
    "p": ("acoustic_grand_piano", range(21, 109),
          "00eebe0214c12ff8f32c47c2f7ac92ef352800e868ab0f883b80854486ac4ca6"),
    "b": ("banjo", range(40, 101),
          "08f49bde197e518187b17bed57d6b16e4afa1f2102e4e0a368275b57583ec355"),
}
# (sample name, SFZ tune in cents). As in the prior preview use nearest root,
# preferring the lower root for ties. FreePats sources are 48 kHz.
ROOTS = {
    60: ("C4", -5), 62: ("D4", -8), 64: ("E4", -2), 66: ("F#4", -11),
    67: ("G4", -1), 69: ("A4", 0), 71: ("B4", 0), 73: ("C#5", 0),
    75: ("D#5", 3), 77: ("F5", 4), 79: ("G5", 6), 81: ("A5", 8), 84: ("C6", 4),
}
UKULELE_MANIFEST = "b755d7befa5c03bf1ad8cbed0ee6ad210464d9777e9f728a6157b2b640313d0b"


def ukulele_sources(folder):
    manifest = (folder / "SHA256SUMS").read_bytes()
    if hashlib.sha256(manifest).hexdigest() != UKULELE_MANIFEST:
        raise ValueError("unexpected ukulele manifest")
    sources = {}
    for line in manifest.decode("ascii").splitlines():
        digest, name = line.split("  ")
        data = (folder / name).read_bytes()
        if hashlib.sha256(data).hexdigest() != digest:
            raise ValueError(f"ukulele SHA-256 mismatch: {name}")
        sources[Path(name).stem] = data
    return sources


def generate(source, stage):
    ffmpeg = shutil.which("ffmpeg")
    if not ffmpeg:
        raise ValueError("FFmpeg required")
    notice = (source / "NOTICE").read_text(encoding="utf-8")
    if not notice.strip():
        raise ValueError("empty instrument attribution")
    (stage / "NOTICE").write_text(notice, encoding="utf-8")
    for key, (instrument, pitches, digest) in FLUID.items():
        notes = parse_bank(source / f"{instrument}-mp3.js", instrument, digest)
        (stage / key).mkdir()
        for pitch in pitches:
            name = name_for_midi(pitch)
            # The full piano samples cover a whole note in 4/4 at 100 BPM.
            # Keep the decoder and Android asset buffer limits in sync.
            pcm = decode_pcm(ffmpeg, name, notes[name], keep_full=key == "p")
            if key == "p" and not 3 * RATE <= len(pcm) // 2 <= 4 * RATE:
                raise ValueError(f"unexpected piano length for {name}")
            (stage / key / f"{pitch}.pcm").write_bytes(pcm)
    sources = ukulele_sources(source / "ukulele")
    (stage / "u").mkdir()
    for pitch in range(60, 101):
        root = min(ROOTS, key=lambda n: abs(pitch - n))
        name, cents = ROOTS[root]
        rate = round(48000 * 2 ** ((pitch - root + cents / 100) / 12))
        pcm = decode_pcm(ffmpeg, name, sources[name], codec="flac",
                         filters=("-af", f"asetrate={rate}"))
        (stage / "u" / f"{pitch}.pcm").write_bytes(pcm)


def prepare(source, output):
    output.parent.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory(dir=output.parent) as tmp:
        stage = Path(tmp)
        generate(source, stage)
        if output.is_symlink() or (output.exists() and not output.is_dir()):
            raise ValueError(f"invalid output directory: {output}")
        if output.exists():
            for file in output.rglob("*"):
                expected = stage / file.relative_to(output)
                if file.is_symlink() or not expected.exists() or file.is_file() != expected.is_file():
                    raise ValueError(f"unexpected asset: {file}")
        for key in ("p", "b", "u"):
            files = list((stage / key).glob("*.pcm"))
            print(f"Offline bank {key}: {len(files)} notes, {sum(f.stat().st_size for f in files)} bytes")
        for file in stage.rglob("*"):
            if file.is_file():
                dst = output / file.relative_to(stage)
                dst.parent.mkdir(exist_ok=True, parents=True)
                file.replace(dst)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--source", type=Path, default=Path("third_party/music"))
    parser.add_argument("--output", type=Path, default=Path("upstream/app/src/main/assets/music"))
    args = parser.parse_args()
    prepare(args.source, args.output)
