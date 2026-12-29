#!/usr/bin/env python3
"""Build out/alarm.wav: one alarm pulse and its gap, with the thunk removed."""
import subprocess
from pathlib import Path

import numpy as np
from scipy import ndimage, signal
from scipy.io import wavfile

SR = 48000
HERE = Path(__file__).resolve().parent
SOURCE = HERE / "ship-alarm-sound.webm"
OUT = HERE / "out"
OUT.mkdir(exist_ok=True)
pcm = subprocess.run(["ffmpeg", "-v", "error", "-i", str(SOURCE), "-vn", "-ac", "2",
                      "-ar", str(SR), "-f", "f32le", "-"], check=True, capture_output=True).stdout
stereo = np.frombuffer(pcm, np.float32).reshape(-1, 2).astype(float)
mono = stereo.mean(axis=1)
STFT = dict(fs=SR, nperseg=2048, noverlap=1536)


def cut(y, a, b):
    return y[round(a * SR):round(b * SR)]


def highpass(y, hz):
    return signal.sosfiltfilt(signal.butter(8, hz, "highpass", fs=SR, output="sos"), y, axis=0)


def make_loop(y, fade):
    """Fold the tail onto the head (equal power) so the end runs into the start."""
    n = round(fade * SR)
    ramp = np.sin(np.linspace(0, np.pi / 2, n))
    if y.ndim > 1:
        ramp = ramp[:, None]
    out = y[:-n].copy()
    out[:n] = out[:n] * ramp + y[-n:] * ramp[::-1]
    return out


def save(name, y):
    y = y * 10 ** (-3 / 20) / np.abs(y).max()
    wavfile.write(OUT / name, SR, np.round(y * 32767).astype(np.int16))
    print(f"wrote out/{name}  {len(y) / SR:.2f} s")


# one whole pulse and its gap, with the thunk's spectrum subtracted
_, _, T = signal.stft(cut(mono, 37.4, 46), **STFT)
thunk_power = np.percentile(np.abs(T) ** 2, 90, axis=1, keepdims=True)
_, _, X = signal.stft(mono, **STFT)
gain = np.clip(1 - 2 * thunk_power / (np.abs(X) ** 2 + 1e-20), 0.02, 1)
gain = ndimage.uniform_filter(gain, size=(3, 3))
_, dethunked = signal.istft(X * gain, **STFT)
# Below 1 kHz, keep only the alarm's harmonics (multiples of 117.3 Hz).
f, _, D = signal.stft(dethunked[:len(mono)], SR, nperseg=8192, noverlap=7168)
between = (f < 1000) & (np.abs(f - 117.3 * np.round(f / 117.3)) > 12)
D[between] *= 0.08
_, dethunked = signal.istft(D, SR, nperseg=8192, noverlap=7168)
dethunked = highpass(dethunked[:len(mono)], 520)
env = ndimage.uniform_filter1d(np.abs(highpass(mono, 1800)), SR // 100)
loud = env > 0.3 * np.percentile(cut(env, 3.7, 7.5), 90)
onsets = [i for i in np.flatnonzero(loud[1:] & ~loud[:-1]) + 1
          if 3.3 * SR < i < 7.2 * SR and not loud[i - SR // 10:i].any()]
a, b = onsets[1] - SR // 100, onsets[2] - SR // 100
save("alarm.wav", make_loop(dethunked[a:b + SR // 100], 0.01))
