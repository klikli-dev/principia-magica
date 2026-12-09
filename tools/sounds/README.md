<!--
SPDX-FileCopyrightText: 2026 klikli-dev

SPDX-License-Identifier: MIT
-->

# Procedural sounds

`generate_sounds.py` synthesizes the procedural sound effects of the mod with the Python standard library only, and encodes them to
Ogg Vorbis with FFmpeg. It writes into `src/main/resources/assets/principiamagica/sounds/`:

| Event group | Files | Length | Notes |
| --- | --- | --- | --- |
| `imbuing_trough` | `imbuing_trough/work{1,2}.ogg` | 3.0 s | `imbuing_trough.work`, a seamless loop, see below. |
| `cylinder_seal` | `cylinder_seal/impress{1,2}.ogg` | 0.62 s | `cylinder_seal.impress`, a stone cylinder rolling over clay with a stone tick at the end. |
| `scarab` | `scarab/{switch,launch,dissolve,fail}{1,2}.ogg` | 0.08 to 0.65 s | The Seeking Scarab sounds, ported from the original scarab script. |
| `drying_slab` | `drying_slab/{shimmer,chime}{1,2}.ogg` | 1.1 s and 1.6 s | `drying_slab.shimmer` is the soft cue while an item dries. `drying_slab.dried` is the chime when it is done. |

## Usage

From the repository root:

```
python tools/sounds/generate_sounds.py                        # imbuing_trough and cylinder_seal (the default)
python tools/sounds/generate_sounds.py cylinder_seal          # only the named event groups
python tools/sounds/generate_sounds.py scarab --out-dir DIR   # scarab sounds, written to DIR instead of the mod
python tools/sounds/generate_sounds.py drying_slab             # drying slab sounds only
```

- The default run never writes the scarab or drying slab sounds. A scarab run overwrites the committed `scarab/*.ogg` files unless
  `--out-dir` is given, so name `scarab` explicitly and check the diff before committing. A `drying_slab` run writes only the four
  `drying_slab` files.
- `--out-dir` takes the directory that receives the `imbuing_trough`, `cylinder_seal`, and `scarab` folders.

Requires `ffmpeg` on `PATH`. The script stops with a message if it cannot find it. The decoded audio is deterministic for a given event and
variant: all noise is seeded from the event name and the variant. The Ogg file bytes are not: FFmpeg's Ogg muxer writes a random stream
serial, so two runs give different file hashes with identical audio. Compare decoded audio, not hashes. The temporary WAV is written to a
temporary directory and deleted afterwards.

After regenerating files in the mod, run `./gradlew runData` so the sound definitions stay in sync.

## Design

- Synthesis at 44100 Hz, 16-bit mono.
- Each event has one function. Variants differ in base frequency and seeded noise.
- Imbuing trough and cylinder seal sounds are normalized to a peak of -3 dBFS. Scarab sounds are not normalized: their levels are the
  raw amplitudes of the original script, which is why their peaks differ.
- Encoding: `ffmpeg -c:a libvorbis -q:a 5 -ar 44100 -ac 1`.

### Seeding and the scarab port

- The original scarab script drew all its noise from one global `random.seed(42)`, so the noise of a sound depended on the order in which
  the sounds were generated. Here each event and variant has its own seed, so a single event can be regenerated on its own.
- Consequence: a regenerated scarab sound may differ slightly from the committed one. Only `switch` (the click snap) and `fail` (the dust)
  use noise, so only those two can differ. `launch` and `dissolve` have no noise and are identical to the committed files.
- Port checks: the DSP was compared sample by sample against the original, with the same noise stream, and matches exactly. Launch and
  dissolve decode identically to the committed files. Switch and fail differ in their noise only.
- Scarab samples are truncated to 16 bit, as the original script did. The other events round. The Vorbis encoder amplifies a one-step
  difference, so this matters for an exact match.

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

### Drying slab (`drying_slab.shimmer`, `drying_slab.dried`)

- Shimmer: three glassy notes of a major triad (E for variant 1, D for variant 2), 85 ms apart, each a sine with a faint octave that dies
  early. Breathy band-passed noise at 6 kHz sits under them, and the whole sound trembles at 7 Hz. It is played client-side by
  `LibationEffects#tickDrying` about once every 4 seconds while the slab dries, and it has no subtitle.
- Chime: three struck glass bells in a rising arpeggio (C then G then C for variant 1, D then A then D for variant 2), 120 ms apart. Each
  bell has an inharmonic 2.76× partial and a 4× overtone that dies first. It plays on the server when an item finishes drying, which
  includes an unwrapped relic.
- Both are normalized to −3 dBFS like the other sounds of the mod. Measured peaks are −2.8 to −3.4 dBFS, with RMS between −17.6 and
  −19.2 dBFS. The imbuing loop is louder (RMS about −12 dBFS), so the slab sits well below it in the mix.
