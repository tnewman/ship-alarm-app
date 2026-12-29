# Alarm Sounds

Scripts that extract three loopable sounds (thunk, ringing and alarm) from
`ship-alarm-sound.webm` using conventional signal processing.

## Requirements

- [uv](https://docs.astral.sh/uv/getting-started/installation/)
- Python 3.12 or later (uv can install it)
- FFmpeg, including `ffplay` for playback

## Setup

Run the commands in this document from the `sounds/` directory.

Install the locked dependencies:

```bash
uv sync
```

## Usage

To generate all three sounds:

```bash
uv run all.py
```

Each sound can also be generated individually, for example `uv run thunk.py`.

| Script | Output | Description |
|---|---|---|
| `thunk.py` | `out/thunk.wav` | A single hit, followed by silence up to the next beat |
| `ring.py` | `out/ring.wav` | About 2 seconds of continuous ringing |
| `alarm.py` | `out/alarm.wav` | A single alarm pulse and the gap after it |

## Playback

Each file is stereo and designed to loop seamlessly. Press `Ctrl+C` to stop playback.

```bash
ffplay -nodisp -loop 0 out/thunk.wav
ffplay -nodisp -loop 0 out/ring.wav
ffplay -nodisp -loop 0 out/alarm.wav
```

## How It Works

- **Thunk:** The recording repeats the same thunk sample about every 0.75 seconds.
  Averaging 61 repetitions preserves the thunk and largely cancels other sounds.
- **Ringing:** The alarm repeats every 6.04 seconds, so a clean copy from before
  the ringing starts is subtracted from later repetitions. A short, even section
  of the result is used for the loop.
- **Alarm:** One pulse is taken from before the ringing starts. The thunk and the
  recording's clicks are filtered out, and the decay after the pulse is smoothed.
  The loop is joined in the quiet gap between pulses.

## Design

Each sound has its own script, which reads the recording and writes one file to
`out/`. Shared audio code is in `audio.py`, and `all.py` runs all three.

In each script, tuning values are at the top and `main()` shows the processing
steps.

The files in `out/` are committed. After a refactor, `git status out/` should
show no changes.

## Limitations

The scripts rely on timestamps and frequencies measured from this recording and
will not work unchanged with other audio.
