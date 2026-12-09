# SPDX-FileCopyrightText: 2026 klikli-dev
#
# SPDX-License-Identifier: MIT

"""
Synthesizes the procedural sound effects of Principia Magica and encodes them to Ogg Vorbis.

Stdlib-only DSP at 44100 Hz, 16-bit mono, then FFmpeg (libvorbis) for the encoding. Every event has one function, and every
function is deterministic: the noise is seeded per event and variant, so rerunning the script yields the same sounds.

Usage (from the repository root):

    python tools/sounds/generate_sounds.py                      # imbuing_trough and cylinder_seal (the default)
    python tools/sounds/generate_sounds.py scarab               # the scarab sounds, written over the committed files
    python tools/sounds/generate_sounds.py drying_slab          # the drying slab sounds, written only when named
    python tools/sounds/generate_sounds.py scarab --out-dir DIR  # write them elsewhere, e.g. to compare

Scarab and drying slab sounds are only written when named explicitly, so a plain run never overwrites committed files.

Requires `ffmpeg` on PATH. See README.md in this directory.
"""

import argparse
import math
import random
import shutil
import struct
import subprocess
import sys
import tempfile
import wave
from pathlib import Path

SAMPLE_RATE = 44100
TARGET_PEAK_DBFS = -3.0
VARIANT_COUNT = 2

REPO_ROOT = Path(__file__).resolve().parents[2]
SOUNDS_DIR = REPO_ROOT / "src" / "main" / "resources" / "assets" / "principiamagica" / "sounds"

TWO_PI = 2.0 * math.pi


# ---------------------------------------------------------------------------
# Building blocks
# ---------------------------------------------------------------------------

def seeded(event: str, variant: int) -> random.Random:
    """A random generator that depends only on the event name and the variant."""
    return random.Random(f"{event}:{variant}")


def time_axis(count: int) -> list[float]:
    return [n / SAMPLE_RATE for n in range(count)]


def bandpass(samples: list[float], center_hz: float, q: float) -> list[float]:
    """RBJ constant-0dB-peak bandpass biquad, direct form I."""
    w0 = TWO_PI * center_hz / SAMPLE_RATE
    alpha = math.sin(w0) / (2.0 * q)
    a0 = 1.0 + alpha
    b0 = alpha / a0
    b2 = -alpha / a0
    a1 = -2.0 * math.cos(w0) / a0
    a2 = (1.0 - alpha) / a0
    x1 = x2 = y1 = y2 = 0.0
    out = []
    for x in samples:
        y = b0 * x + b2 * x2 - a1 * y1 - a2 * y2
        x2, x1 = x1, x
        y2, y1 = y1, y
        out.append(y)
    return out


def whole_cycles(frequency_hz: float, loop_seconds: float) -> float:
    """Snaps a frequency to a whole number of cycles per loop, so the waveform repeats exactly at the loop point."""
    return round(frequency_hz * loop_seconds) / loop_seconds


def normalize_to_peak(samples: list[float], peak_dbfs: float) -> list[float]:
    peak = max(abs(s) for s in samples)
    if peak == 0.0:
        return samples
    gain = (10.0 ** (peak_dbfs / 20.0)) / peak
    return [s * gain for s in samples]


def to_ogg(samples: list[float], output: Path, truncate: bool = False) -> None:
    """
    Writes a temporary 16-bit mono WAV, encodes it to Ogg Vorbis with FFmpeg, and deletes the WAV.

    Samples are rounded to 16 bit, or truncated toward zero when `truncate` is set, which is what the scarab sounds were originally
    written with. The difference is at most one step, but the Vorbis encoder amplifies it, so the scarab path keeps the original.
    """
    ffmpeg = shutil.which("ffmpeg")
    if ffmpeg is None:
        raise SystemExit("ffmpeg was not found on PATH. Install FFmpeg and rerun this script.")

    clipped = [max(-1.0, min(1.0, s)) for s in samples]
    quantize = int if truncate else round
    frames = struct.pack("<%dh" % len(clipped), *[quantize(s * 32767) for s in clipped])

    output.parent.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory() as temp_dir:
        wav_path = Path(temp_dir) / (output.stem + ".wav")
        with wave.open(str(wav_path), "wb") as wav:
            wav.setnchannels(1)
            wav.setsampwidth(2)
            wav.setframerate(SAMPLE_RATE)
            wav.writeframes(frames)
        subprocess.run(
            [ffmpeg, "-y", "-loglevel", "error", "-i", str(wav_path),
             "-c:a", "libvorbis", "-q:a", "5", "-ar", "44100", "-ac", "1", str(output)],
            check=True,
        )
    print(f"wrote {output} ({len(samples) / SAMPLE_RATE:.3f} s)")


# ---------------------------------------------------------------------------
# imbuing_trough.work: a seamless loop
# ---------------------------------------------------------------------------

IMBUING_LOOP_SECONDS = 3.0
IMBUING_LOOP_ROOTS_HZ = (65.33, 68.0)  # variant 1 and 2: C2 and a slightly sharper root


def imbuing_trough_work(variant: int) -> list[float]:
    """
    A soft liquid and arcane hum of exactly one loop length.

    Every component is a sine whose frequency is a whole number of cycles per loop, or a bubble that wraps around the loop
    point. The signal therefore satisfies x(T) == x(0) analytically, and the loop has no seam to click at.
    - drone: root, fifth (1.5x), and octave (2x), with a slow tremolo of one cycle per loop;
    - shimmer: a faint partial at 4x that flutters at 2 Hz, and a small cluster of high partials;
    - bubbles: short rising plops scattered over the loop, wrapped modulo the loop length.
    """
    rng = seeded("imbuing_trough.work", variant)
    count = round(SAMPLE_RATE * IMBUING_LOOP_SECONDS)
    t_axis = time_axis(count)
    root = whole_cycles(IMBUING_LOOP_ROOTS_HZ[variant - 1], IMBUING_LOOP_SECONDS)
    fifth = whole_cycles(root * 1.5, IMBUING_LOOP_SECONDS)
    octave = whole_cycles(root * 2.0, IMBUING_LOOP_SECONDS)
    shimmer_root = whole_cycles(root * 4.0, IMBUING_LOOP_SECONDS)

    # Shimmer cluster: random partials in the 1.5 to 3.5 kHz band, each with its own slow one-cycle-per-loop beating.
    cluster = []
    for _ in range(12):
        frequency = whole_cycles(rng.uniform(1500.0, 3500.0), IMBUING_LOOP_SECONDS)
        cluster.append((frequency, rng.uniform(0.006, 0.014), rng.uniform(0.0, TWO_PI), rng.choice((1, 2, 3))))

    # Bubbles: rising plops with a closed-form glide, phase-wrapped to the loop.
    bubbles = []
    for _ in range(16):
        bubbles.append((
            rng.uniform(0.0, IMBUING_LOOP_SECONDS),   # start time in the loop
            rng.uniform(0.03, 0.07),                  # amplitude
            rng.uniform(300.0, 500.0),                # start frequency
            rng.uniform(900.0, 1300.0),               # end frequency
            rng.uniform(25.0, 45.0),                  # glide rate
            rng.uniform(40.0, 70.0),                  # decay rate
        ))
    bubble_window = 0.3

    out = [0.0] * count
    for n, t in enumerate(t_axis):
        tremolo = 0.8 + 0.2 * math.sin(TWO_PI * t / IMBUING_LOOP_SECONDS)
        drone = (0.55 * math.sin(TWO_PI * root * t)
                 + 0.30 * math.sin(TWO_PI * fifth * t + 0.7)
                 + 0.15 * math.sin(TWO_PI * octave * t + 1.3)) * tremolo

        flutter = 0.5 + 0.5 * math.sin(TWO_PI * 2.0 * t + 0.4)  # 2 Hz, six cycles per loop
        shimmer = 0.035 * flutter * math.sin(TWO_PI * shimmer_root * t)
        for frequency, amplitude, phase, cycles in cluster:
            shimmer += amplitude * math.sin(TWO_PI * frequency * t + phase) \
                       * (0.5 + 0.5 * math.sin(TWO_PI * cycles * t / IMBUING_LOOP_SECONDS))

        bubble_sum = 0.0
        for start, amplitude, f_start, f_end, glide, decay in bubbles:
            dt = (t - start) % IMBUING_LOOP_SECONDS
            if dt >= bubble_window:
                continue
            phase = TWO_PI * (f_end * dt + (f_start - f_end) * (1.0 - math.exp(-glide * dt)) / glide)
            envelope = (1.0 - math.exp(-dt * 2000.0)) * math.exp(-dt * decay)
            bubble_sum += amplitude * envelope * math.sin(phase)

        out[n] = drone + shimmer + bubble_sum

    return normalize_to_peak(out, TARGET_PEAK_DBFS)


# ---------------------------------------------------------------------------
# cylinder_seal.impress: a one-shot roll over clay, ending in a stone tick
# ---------------------------------------------------------------------------

CYLINDER_DURATION = 0.62
CYLINDER_ROLL_CENTERS_HZ = (2600.0, 2300.0)
CYLINDER_RIPPLE_RATES_HZ = (20.0, 18.0)
CYLINDER_TICK_START_S = (0.40, 0.42)
CYLINDER_TICK_FREQS_HZ = (1650.0, 1800.0)


def cylinder_seal_impress(variant: int) -> list[float]:
    """
    A stone cylinder rolling once over damp clay: band-limited grit whose level pulses at the rate of the roll, followed by a
    faint, resonant stone tick at the moment the impression completes. The tick's second partial sits at 2.41x, which keeps it
    stony rather than bell-like.
    """
    event = "cylinder_seal.impress"
    rng = seeded(event, variant)
    count = round(SAMPLE_RATE * CYLINDER_DURATION)
    t_axis = time_axis(count)
    index = variant - 1

    noise = [rng.uniform(-1.0, 1.0) for _ in range(count)]
    grit = bandpass(noise, CYLINDER_ROLL_CENTERS_HZ[index], 1.1)

    # Each ripple cycle of the roll gets its own gain, so the rhythm is not a perfectly regular machine tick.
    rate = CYLINDER_RIPPLE_RATES_HZ[index]
    cycle_gains = [rng.uniform(0.75, 1.0) for _ in range(int(CYLINDER_DURATION * rate) + 3)]

    tick_start = CYLINDER_TICK_START_S[index]
    tick_f = CYLINDER_TICK_FREQS_HZ[index]

    out = [0.0] * count
    for n, t in enumerate(t_axis):
        # Roll: soft attack, long decay, and a |sin| ripple at the roll rate.
        roll_env = (1.0 - math.exp(-t * 400.0)) * math.exp(-t * 6.0)
        cycle_phase = t * rate
        ripple = 0.55 + 0.45 * abs(math.sin(math.pi * cycle_phase)) * cycle_gains[int(cycle_phase)]
        roll = 0.5 * grit[n] * roll_env * ripple

        # Tick: the impression completes, a stone partial and its inharmonic 2.41x overtone.
        tick = 0.0
        tau = t - tick_start
        if tau >= 0.0:
            tick_env = 1.0 - math.exp(-tau * 3000.0)
            tick = tick_env * (math.sin(TWO_PI * tick_f * tau) * math.exp(-tau * 16.0)
                               + 0.4 * math.sin(TWO_PI * 2.41 * tick_f * tau) * math.exp(-tau * 28.0))
            tick *= 0.22

        out[n] = roll + tick

    # Short taper on the end so the file stops without a click.
    taper = round(SAMPLE_RATE * 0.015)
    for k in range(taper):
        out[count - 1 - k] *= k / taper

    return normalize_to_peak(out, TARGET_PEAK_DBFS)


# ---------------------------------------------------------------------------
# Scarab (Seeking Scarab). Ported from gen_scarab_assets.py. The DSP and the quantization are unchanged, with these deviations:
# - each event and variant has its own seed. The original drew all noise from one global seed of 42, so its noise depended on the
#   order of the calls. Per-event seeds let a single event be regenerated on its own, but its noise (switch and fail only) differs from
#   the committed files;
# - no peak normalization: the original levels are the raw amplitudes, and the committed files keep them.
# ---------------------------------------------------------------------------

def scarab_switch(variant: int) -> list[float]:
    rng = seeded("scarab.switch", variant)
    sr = SAMPLE_RATE
    dur = 0.085
    n = int(sr * dur)
    f0 = 1950.0 if variant == 1 else 2120.0
    samples = []
    for t in time_axis(n):
        env = math.exp(-t * 55.0)
        click = math.sin(2 * math.pi * f0 * t) * 0.55 + math.sin(2 * math.pi * f0 * 2.41 * t) * 0.35
        snap = (rng.uniform(-1, 1) * math.exp(-t * 180.0)) * 0.3
        samples.append((click * env + snap) * 0.75)
    return samples


def scarab_launch(variant: int) -> list[float]:
    sr = SAMPLE_RATE
    dur = 0.55
    n = int(sr * dur)
    base_f = 587.33 if variant == 1 else 622.25
    samples = []
    for t in time_axis(n):
        # Metallic snap at t=0
        snap = math.sin(2 * math.pi * 1800 * t) * math.exp(-t * 90.0) * 0.35
        # Brief insectoid wing-buzz (0.04..0.28s)
        buzz_env = math.sin(math.pi * max(0.0, min(1.0, (t - 0.03) / 0.25))) if 0.03 <= t <= 0.28 else 0.0
        buzz = (math.sin(2 * math.pi * 165 * t) + 0.5 * math.sin(2 * math.pi * 330 * t)) * buzz_env * 0.28
        # Rising golden Gleam chime
        chime_env = math.exp(-max(0.0, t - 0.06) * 5.2) * (1.0 - math.exp(-t * 40.0))
        glide = base_f * (1.0 + 0.25 * min(1.0, t / 0.3))
        chime = (math.sin(2 * math.pi * glide * t) * 0.55 + math.sin(2 * math.pi * glide * 1.5 * t) * 0.3) * chime_env
        samples.append((snap + buzz + chime) * 0.75)
    return samples


def scarab_dissolve(variant: int) -> list[float]:
    sr = SAMPLE_RATE
    dur = 0.65
    n = int(sr * dur)
    f1 = 880.0 if variant == 1 else 932.33
    f2 = f1 * 1.498
    samples = []
    for t in time_axis(n):
        env = math.exp(-t * 5.8) * (1.0 - math.exp(-t * 60.0))
        tone = (
            math.sin(2 * math.pi * f1 * t) * 0.5
            + math.sin(2 * math.pi * f2 * t) * 0.32
            + math.sin(2 * math.pi * f1 * 2.0 * t) * 0.18
        )
        samples.append(tone * env * 0.7)
    return samples


def scarab_fail(variant: int) -> list[float]:
    rng = seeded("scarab.fail", variant)
    sr = SAMPLE_RATE
    dur = 0.18
    n = int(sr * dur)
    f0 = 320.0 if variant == 1 else 290.0
    samples = []
    for t in time_axis(n):
        env1 = math.exp(-t * 45.0)
        env2 = math.exp(-max(0.0, t - 0.07) * 45.0) if t >= 0.07 else 0.0
        thud = math.sin(2 * math.pi * f0 * t) * (env1 * 0.45 + env2 * 0.3)
        dust = rng.uniform(-1, 1) * math.exp(-t * 25.0) * 0.18
        samples.append((thud + dust) * 0.75)
    return samples


# ---------------------------------------------------------------------------
# drying_slab: a gentle shimmer while an item dries, and a chime when it is done. Written only when named, see README.
# ---------------------------------------------------------------------------

DRYING_SHIMMER_SECONDS = 1.1
DRYING_SHIMMER_ONSET_S = 0.085
DRYING_SHIMMER_NOTES_HZ = ((1318.5, 1975.5, 2637.0), (1174.7, 1760.0, 2349.3))  # E major and D major, rising
DRYING_CHIME_SECONDS = 1.6
DRYING_CHIME_ONSET_S = 0.12
DRYING_CHIME_NOTES_HZ = ((2093.0, 3136.0, 4186.0), (2349.3, 3520.0, 4698.6))  # C and D, rising


def drying_slab_shimmer(variant: int) -> list[float]:
    """
    A soft, airy shimmer: three glassy notes of a major triad, rising in quick succession, each a sine with a faint octave that dies
    early. A band of breathy high noise sits under them, and the whole shimmer trembles at 7 Hz, so it reads as light moving rather
    than as a tone.
    """
    rng = seeded("drying_slab.shimmer", variant)
    count = round(SAMPLE_RATE * DRYING_SHIMMER_SECONDS)
    t_axis = time_axis(count)
    notes = DRYING_SHIMMER_NOTES_HZ[variant - 1]
    air = bandpass([rng.uniform(-1.0, 1.0) for _ in range(count)], 6000.0, 1.5)

    out = [0.0] * count
    for n, t in enumerate(t_axis):
        value = 0.0
        for index, frequency in enumerate(notes):
            tau = t - index * DRYING_SHIMMER_ONSET_S
            if tau < 0.0:
                continue
            envelope = (1.0 - math.exp(-tau * 900.0)) * math.exp(-tau * 6.5)
            octave = 0.2 * math.sin(TWO_PI * 2.0 * frequency * tau) * math.exp(-tau * 9.0)
            value += 0.5 * envelope * (math.sin(TWO_PI * frequency * tau) + octave)
        tremolo = 0.85 + 0.15 * math.sin(TWO_PI * 7.0 * t)
        air_envelope = (1.0 - math.exp(-t * 40.0)) * math.exp(-t * 3.2)
        out[n] = value * tremolo + 0.12 * air[n] * air_envelope

    taper = round(SAMPLE_RATE * 0.015)
    for k in range(taper):
        out[count - 1 - k] *= k / taper

    return normalize_to_peak(out, TARGET_PEAK_DBFS)


def drying_slab_chime(variant: int) -> list[float]:
    """
    A bright chime for a finished item: three struck glass bells in a rising arpeggio. Each bell has an inharmonic partial at 2.76x,
    which keeps it glassy rather than bell-like, and a fourth partial that dies first. The notes overlap, so the chime rings out.
    """
    rng = seeded("drying_slab.chime", variant)
    count = round(SAMPLE_RATE * DRYING_CHIME_SECONDS)
    t_axis = time_axis(count)
    notes = DRYING_CHIME_NOTES_HZ[variant - 1]
    sparkle = bandpass([rng.uniform(-1.0, 1.0) for _ in range(count)], 8000.0, 2.0)

    out = [0.0] * count
    for n, t in enumerate(t_axis):
        value = 0.0
        for index, frequency in enumerate(notes):
            tau = t - index * DRYING_CHIME_ONSET_S
            if tau < 0.0:
                continue
            attack = 1.0 - math.exp(-tau * 2500.0)
            bell = (math.sin(TWO_PI * frequency * tau) * math.exp(-tau * 3.2)
                    + 0.35 * math.sin(TWO_PI * frequency * 2.76 * tau) * math.exp(-tau * 7.0)
                    + 0.12 * math.sin(TWO_PI * frequency * 4.0 * tau) * math.exp(-tau * 14.0))
            value += 0.4 * attack * bell
        sparkle_envelope = math.exp(-t * 12.0)
        out[n] = value + 0.05 * sparkle[n] * sparkle_envelope

    taper = round(SAMPLE_RATE * 0.02)
    for k in range(taper):
        out[count - 1 - k] *= k / taper

    return normalize_to_peak(out, TARGET_PEAK_DBFS)


# ---------------------------------------------------------------------------
# Registry of everything this script writes. Each event group maps to its output names (with {v} for the variant) and its function.
# ---------------------------------------------------------------------------

EVENTS = {
    "imbuing_trough": [("imbuing_trough/work{v}", imbuing_trough_work)],
    "cylinder_seal": [("cylinder_seal/impress{v}", cylinder_seal_impress)],
    "drying_slab": [
        ("drying_slab/shimmer{v}", drying_slab_shimmer),
        ("drying_slab/chime{v}", drying_slab_chime),
    ],
    "scarab": [
        ("scarab/switch{v}", scarab_switch),
        ("scarab/launch{v}", scarab_launch),
        ("scarab/dissolve{v}", scarab_dissolve),
        ("scarab/fail{v}", scarab_fail),
    ],
}

DEFAULT_EVENTS = ("imbuing_trough", "cylinder_seal")


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description="Synthesize the procedural sounds of Principia Magica.")
    parser.add_argument("events", nargs="*", choices=sorted(EVENTS), metavar="EVENT",
                        help="event groups to generate: " + ", ".join(sorted(EVENTS)) + ". Default: " + " ".join(DEFAULT_EVENTS) + ".")
    parser.add_argument("--out-dir", type=Path, default=SOUNDS_DIR,
                        help="directory that receives the sounds folders (default: the mod's sounds directory).")
    args = parser.parse_args(argv)

    groups = args.events or list(DEFAULT_EVENTS)
    for group in groups:
        truncate = group == "scarab"
        for name, function in EVENTS[group]:
            for variant in range(1, VARIANT_COUNT + 1):
                to_ogg(function(variant), args.out_dir / (name.format(v=variant) + ".ogg"), truncate=truncate)
    return 0


if __name__ == "__main__":
    sys.exit(main())
