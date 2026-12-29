#!/usr/bin/env python3
"""Build out/thunk.wav: one thunk, padded to the original spacing so it loops.

The same sample repeats about every 0.751 s. Everything else is unrelated to
that timing, so a weighted average over all repeats cancels it.
"""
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
x = np.frombuffer(pcm, np.float32).astype(float).reshape(-1, 2)


def filt(y, cut, kind="bandpass"):
    return signal.sosfiltfilt(signal.butter(4, cut, kind, fs=SR, output="sos"), y, axis=0)


key = filt(x.mean(1), [400, 900])
PRE, LEN = int(0.04 * SR), int(0.42 * SR)
first = int(0.248 * SR) - PRE                 # first hit in the opening
period = 0.751 * SR
ref = key[first:first + LEN]

# find every copy of the opening hit (the spacing is not perfectly regular)
corr = signal.fftconvolve(key, ref[::-1], "valid")
energy = np.sqrt(np.maximum(signal.fftconvolve(key ** 2, np.ones(LEN), "valid"), 1e-9))
similarity = corr / (energy * np.linalg.norm(ref))
found, _ = signal.find_peaks(similarity, height=0.55, distance=int(0.4 * SR))
found = found[found < 46 * SR]                # the recording fades out after this
takes = np.array([x[i:i + LEN] for i in found])
scores = similarity[found]
period = np.median(np.diff(found))
print(f"{len(takes)} repeats, median similarity {np.median(scores):.2f}, spacing {period / SR:.4f} s")


def combine(t):
    """Average, giving noisy takes (alarm, ringing on top) less weight."""
    weight = np.ones(len(t))
    for _ in range(4):
        mean = np.average(t, axis=0, weights=weight)
        weight = 1 / ((filt_takes(t - mean) ** 2).mean(axis=(1, 2)) + 1e-12)
    return np.average(t, axis=0, weights=weight)


def filt_takes(t):
    return signal.sosfiltfilt(signal.butter(4, 300, "highpass", fs=SR, output="sos"), t, axis=1)


def noise_left(t):
    """Two independent halves: what they disagree on is leftover noise."""
    a, b = combine(t[0::2]), combine(t[1::2])
    diff = filt((a - b) / 2, 300, "highpass")
    whole = filt((a + b) / 2, 300, "highpass")
    return 10 * np.log10((whole ** 2).sum() / (diff ** 2).sum())


print(f"hit-to-leftover-noise: opening 5 hits {noise_left(takes[:5]):.1f} dB, "
      f"all {len(takes)} hits {noise_left(takes):.1f} dB")
hit = filt(combine(takes), 300, "highpass")

# Wiener filter on what noise is left, estimated from two independent halves
STFT = dict(fs=SR, nperseg=1024, noverlap=896)
diff = filt((combine(takes[0::2]) - combine(takes[1::2])) / 2, 300, "highpass")
_, _, N = signal.stft(diff.T, **STFT)
_, _, H = signal.stft(hit.T, **STFT)
noise = (np.abs(N) ** 2).mean(axis=-1, keepdims=True)
power = ndimage.uniform_filter(np.abs(H) ** 2, size=(1, 3, 5))
gain = np.clip(1 - 3 * noise / (power + 1e-20), 0.03, 1)
_, hit = signal.istft(H * ndimage.uniform_filter(gain, size=(1, 3, 3)), **STFT)
# the thunk has little above 1.8 kHz; what is there is hiss and alarm residue
hit = signal.sosfiltfilt(signal.butter(6, 1800, "lowpass", fs=SR, output="sos"), hit.T[:LEN], axis=0)

shape = np.zeros(LEN)
rise, hold, fall = int(0.012 * SR), int(0.11 * SR), int(0.24 * SR)
curve = np.r_[np.linspace(0, 1, rise), np.ones(hold), np.cos(np.linspace(0, np.pi / 2, fall)) ** 2]
shape[PRE - rise:PRE - rise + len(curve)] = curve
hit *= shape[:, None]
hit *= 10 ** (-3 / 20) / np.abs(hit).max()

once = np.zeros((int(round(period)), 2))   # the hit, then silence until the next
once[:LEN] = hit
wavfile.write(OUT / "thunk.wav", SR, np.round(once * 32767).astype(np.int16))
print(f"wrote out/thunk.wav  {len(once) / SR:.2f} s")
