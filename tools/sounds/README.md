<!--
SPDX-FileCopyrightText: 2026 klikli-dev

SPDX-License-Identifier: MIT
-->

# Procedural sounds

`generate_sounds.py` synthesizes the procedural sound effects of the mod with the Python standard library only, and encodes them to
Ogg Vorbis with FFmpeg. It writes into `src/main/resources/assets/principiamagica/sounds/`:

| Event | Files | Length | Notes |
| --- | --- | --- | --- |
| `imbuing_trough.work` | `imbuing_trough/work{1,2}.ogg` | 3.0 s | Seamless loop, see below. |
| `cylinder_seal.impress` | `cylinder_seal/impress{1,2}.ogg` | 0.62 s | One-shot, a stone cylinder rolling over clay with a stone tick at the end. |

## Usage

From the repository root:

```
python tools/sounds/generate_sounds.py
```

Requires `ffmpeg` on `PATH`. The script stops with a message if it cannot find it. Output is deterministic: all noise is seeded from the
event name and the variant. The temporary WAV is written to a temporary directory and deleted afterwards.

After regenerating, run `./gradlew runData` so the sound definitions stay in sync.

## Design

- Synthesis at 44100 Hz, 16-bit mono. Every file is normalized to a peak of -3 dBFS.
- Each event has one function (`imbuing_trough_work`, `cylinder_seal_impress`). Variants differ in base frequency and seeded noise.
- Encoding: `ffmpeg -c:a libvorbis -q:a 5 -ar 44100 -ac 1`.

### Loop (`imbuing_trough.work`)

- The loop length is exactly 3 seconds, and every sine has a frequency that is a whole number of cycles per loop, so `x(T) = x(0)`.
  Bubbles are placed by their start time modulo the loop length, so they wrap around the seam.
- Two variants are kept, because a variant is picked once per sound instance and never switches mid-loop. The loop is static (not
  streamed, the default `stream: false`), so OpenAL loops the buffer sample-accurately.
- Known limit: Vorbis is lossy, and the encoded file's edge samples differ from the source by a few hundred of 16-bit steps (about 1.5 % of
  the peak). Higher `-q:a` values (6, 8, 10) did not reliably reduce this, so the setting stays at 5. Minecraft does not read Vorbis
  loop tags, so the file cannot be trimmed around the edges.

### Seal impression (`cylinder_seal.impress`)

- Roll: seeded white noise, band-passed around 2.3 to 2.6 kHz, with a soft attack and a long decay. A `|sin|` ripple at 18 to 20 Hz,
  with a random gain per cycle, gives the rhythm of the roll.
- Tick: starts at about 0.4 s, with a stone partial and its 2.41× inharmonic overtone, decaying in about 60 ms.
