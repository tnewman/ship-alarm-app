"""Audio helpers shared by the scripts that extract sounds from the recording.

Samples are NumPy float arrays with time on the first axis: shape (n,) for mono
and (n, 2) for stereo.
"""
import subprocess
from pathlib import Path

import numpy as np
from scipy import signal
from scipy.io import wavfile

SAMPLE_RATE = 48000  # Hz
HERE = Path(__file__).resolve().parent
SOURCE = HERE / "ship-alarm-sound.webm"
OUTPUT_DIR = HERE / "out"
PEAK_DB = -3  # peak level of the saved sounds, relative to full scale
EPSILON = 1e-20  # avoids dividing by zero and taking the log of zero


def load_recording():
    """Decode the source recording with FFmpeg into a stereo float array."""
    command = ["ffmpeg", "-v", "error", "-i", str(SOURCE), "-vn", "-ac", "2",
               "-ar", str(SAMPLE_RATE), "-f", "f32le", "-"]
    pcm = subprocess.run(command, check=True, capture_output=True).stdout
    return np.frombuffer(pcm, np.float32).reshape(-1, 2).astype(float)


def cut(samples, start_s, end_s):
    """Return the samples between two times given in seconds."""
    return samples[round(start_s * SAMPLE_RATE):round(end_s * SAMPLE_RATE)]


def butterworth(samples, order, cutoff_hz, kind, axis=0):
    """Apply a zero-phase Butterworth filter.

    `kind` is "lowpass", "highpass" or "bandpass". For a bandpass, `cutoff_hz`
    is a (low, high) pair.
    """
    sos = signal.butter(order, cutoff_hz, kind, fs=SAMPLE_RATE, output="sos")
    return signal.sosfiltfilt(sos, samples, axis=axis)


def fade_in_ramp(length):
    """Equal-power fade-in curve for stereo audio, shape (length, 1).

    Reverse it to get the matching fade-out.
    """
    return np.sin(np.linspace(0, np.pi / 2, length))[:, None]


def make_loop(samples, fade_length):
    """Crossfade the tail of a stereo sound onto its head so that it loops.

    The result is `fade_length` samples shorter than the input.
    """
    ramp = fade_in_ramp(fade_length)
    loop = samples[:-fade_length].copy()
    loop[:fade_length] = (loop[:fade_length] * ramp
                          + samples[-fade_length:] * ramp[::-1])
    return loop


def normalize(samples):
    """Scale the samples so that the loudest one is at PEAK_DB."""
    return samples * (10 ** (PEAK_DB / 20) / np.abs(samples).max())


def save_wav(name, samples):
    """Write samples in the range -1 to 1 to a 16-bit WAV file in OUTPUT_DIR."""
    OUTPUT_DIR.mkdir(exist_ok=True)
    pcm = np.round(samples * 32767).astype(np.int16)
    wavfile.write(OUTPUT_DIR / name, SAMPLE_RATE, pcm)
    print(f"wrote {OUTPUT_DIR.name}/{name}  {len(samples) / SAMPLE_RATE:.2f} s")
