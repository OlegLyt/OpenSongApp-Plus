#!/usr/bin/env python3
"""Prepare the pinned FluidR3_GM steel-guitar bank for offline Android playback.

Run from the Plus repository root. The vendored MIDI.js bank is parsed as
strict text; no JavaScript engine, network access, or executable bank content
is used. The 61 required PCM files are derived build artifacts, not source.

Upstream: paulrosen/midi-js-soundfonts, FluidR3_GM, commit
cbd6b6f6d1af89ebfb69402860741288f08ff8b7.
"""

import argparse
import base64
import binascii
import hashlib
from pathlib import Path
import re
import shutil
import subprocess
import tempfile

BANK_SHA256 = "cb3caa60a5dfe49734c07f8c069df48ab2d0ddca4b38260d8562d8af477db456"
RATE = 22_050
FIRST_MIDI = 40  # E2; lowest standard guitar string
LAST_MIDI = 100  # E7; highest standard string plus 36 supported frets
MAX_FRAMES = RATE * 7 // 4  # at most 1.75 s (floor to a whole frame)
MAX_BYTES = MAX_FRAMES * 2  # signed 16-bit mono PCM
NOTE_NAMES = ("C", "Db", "D", "Eb", "E", "F", "Gb", "G", "Ab", "A", "Bb", "B")
PREFIX = (
    "\nif (typeof(MIDI) === 'undefined') var MIDI = {};\n"
    "if (typeof(MIDI.Soundfont) === 'undefined') MIDI.Soundfont = {};\n"
    "MIDI.Soundfont.acoustic_guitar_steel = {\n"
)
SUFFIX = "\n}\n"
NOTE_LINE = re.compile(r'"([A-G]b?[0-8])": "data:audio/mp3;base64,([A-Za-z0-9+/=]+)",')


def name_for_midi(midi):
    return NOTE_NAMES[midi % 12] + str(midi // 12 - 1)


def parse_bank(path, instrument="acoustic_guitar_steel", sha256=BANK_SHA256):
    raw = path.read_bytes()
    digest = hashlib.sha256(raw).hexdigest()
    if digest != sha256:
        raise ValueError(f"{instrument} bank SHA-256 mismatch: expected {sha256}, got {digest}")
    text = raw.decode("ascii")
    prefix = PREFIX.replace("acoustic_guitar_steel", instrument)
    if not text.startswith(prefix) or not text.endswith(SUFFIX):
        raise ValueError("unexpected bank wrapper")
    notes = {}
    for line in text[len(prefix):-len(SUFFIX)].splitlines():
        match = NOTE_LINE.fullmatch(line)
        if not match:
            raise ValueError(f"unexpected note entry in {instrument} bank")
        name, encoded = match.groups()
        if name in notes:
            raise ValueError(f"duplicate bank note: {name}")
        try:
            audio = base64.b64decode(encoded, validate=True)
        except binascii.Error as exc:
            raise ValueError(f"invalid base64 for bank note {name}") from exc
        if not audio:
            raise ValueError(f"empty MP3 data for bank note {name}")
        notes[name] = audio
    expected = {name_for_midi(midi) for midi in range(21, 109)}
    if set(notes) != expected:
        raise ValueError(
            f"invalid bank notes: missing {sorted(expected - set(notes))}, "
            f"unexpected {sorted(set(notes) - expected)}"
        )
    return notes


def decode_pcm(ffmpeg, name, audio, *, codec="mp3", filters=(), keep_full=False):
    # Decode all input with explicit format and fatal error handling; only
    # after successful decoding truncate to a whole-frame duration limit.
    command = [
        ffmpeg, "-hide_banner", "-loglevel", "error", "-xerror", "-nostdin",
        "-f", codec, "-err_detect", "explode", "-i", "pipe:0",
        "-map", "0:a:0", *filters, "-threads", "1", "-ac", "1", "-ar", str(RATE),
        "-c:a", "pcm_s16le", "-f", "s16le", "pipe:1",
    ]
    try:
        process = subprocess.run(command, input=audio, capture_output=True, check=True, timeout=30)
    except subprocess.CalledProcessError as exc:
        detail = exc.stderr.decode("utf-8", errors="replace").strip()
        raise ValueError(f"ffmpeg failed to decode {name} (exit {exc.returncode}): {detail}") from exc
    except subprocess.TimeoutExpired as exc:
        raise ValueError(f"ffmpeg timed out decoding {name}") from exc
    pcm = process.stdout
    if not pcm or len(pcm) % 2:
        raise ValueError(f"ffmpeg returned empty or incomplete PCM frames for {name}")
    if not keep_full:
        pcm = pcm[:MAX_BYTES]
    if not any(pcm):
        raise ValueError(f"decoded PCM note is silent: {name}")
    return pcm


def prepare(bank, notice, output):
    notes = parse_bank(bank)
    attribution = notice.read_bytes()
    if not attribution.decode("utf-8").strip():
        raise ValueError("attribution NOTICE is empty")
    ffmpeg = shutil.which("ffmpeg")
    if ffmpeg is None:
        raise ValueError("ffmpeg not found in PATH")
    names = {f"{midi}.pcm" for midi in range(FIRST_MIDI, LAST_MIDI + 1)} | {"NOTICE"}
    if output.is_symlink():
        raise ValueError(f"output must be a real generated-asset directory: {output}")
    if output.exists():
        if not output.is_dir():
            raise ValueError(f"output is not a directory: {output}")
        for entry in output.iterdir():
            if entry.name not in names or not entry.is_file() or entry.is_symlink():
                raise ValueError(f"refusing to overwrite unexpected output entry: {entry}")
    output.parent.mkdir(parents=True, exist_ok=True)
    # Stage every sample and attribution first; a failed decode must not
    # publish partial assets. Existing generated files can be rebuilt.
    with tempfile.TemporaryDirectory(prefix=".steel-", dir=output.parent) as staging:
        stage = Path(staging)
        sizes = []
        for midi in range(FIRST_MIDI, LAST_MIDI + 1):
            name = name_for_midi(midi)
            pcm = decode_pcm(ffmpeg, name, notes[name])
            (stage / f"{midi}.pcm").write_bytes(pcm)
            sizes.append(len(pcm))
        (stage / "NOTICE").write_bytes(attribution)
        if not output.exists():
            stage.replace(output)
        else:
            for name in sorted(names):
                (stage / name).replace(output / name)
    print(
        f"Prepared {len(sizes)} notes ({FIRST_MIDI}..{LAST_MIDI}), "
        f"{RATE} Hz mono signed 16-bit little-endian, "
        f"{sum(sizes)} PCM bytes, {min(sizes)//2}..{max(sizes)//2} frames per note, "
        f"NOTICE copied; bank SHA-256 {BANK_SHA256}"
    )


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--bank", type=Path, default=Path("third_party/steel-guitar/acoustic_guitar_steel-mp3.js"))
    parser.add_argument("--notice", type=Path, default=Path("third_party/steel-guitar/NOTICE"))
    parser.add_argument("--output", type=Path, default=Path("upstream/app/src/main/assets/plus/steel"))
    args = parser.parse_args()
    try:
        prepare(args.bank, args.notice, args.output)
    except (OSError, ValueError) as exc:
        parser.exit(1, f"steel sample preparation failed: {exc}\n")


if __name__ == "__main__":
    main()
