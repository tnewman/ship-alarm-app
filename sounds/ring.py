#!/usr/bin/env python3
"""Build out/ring.wav: the ringing with the alarm and thunk removed.

The alarm is an exact digital loop, so the clean copy from 3.65-7.5 s is aligned
with each later repeat and subtracted. The ringing is continuous, so a short,
even stretch of the result is enough to loop.
"""
import subprocess
from pathlib import Path

import numpy as np
from scipy import signal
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


def db(y):
    return 10 * np.log10(np.mean(y ** 2) + 1e-20)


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


# align the clean alarm with each of its repeats and subtract it
hp = highpass(mono, 1000)  # removes the thunk; little ringing lives below this
T0, T1 = 3.65, 7.5
template = cut(hp, T0, T1)
pieces = []
for guess in (6.039, 12.079, 18.118, 24.464):  # offsets of the alarm's repeats
    start, n = round((T0 + guess) * SR), len(template)
    search = hp[start - 480:start + n + 480]
    score = signal.correlate(search, template, "valid")
    k = int(np.argmax(score))
    p, q, r = score[k - 1:k + 2]
    delay = 0.5 * (p - r) / (p - 2 * q + r)  # sub-sample part of the lag
    spectrum = np.fft.rfft(np.pad(template, (64, 64)))
    spectrum *= np.exp(-2j * np.pi * np.fft.rfftfreq(n + 128) * delay)
    alarm = np.fft.irfft(spectrum, n + 128)[64:-64]
    mixed = search[k:k + n]
    # fit one complex gain per frequency bin over the whole stretch
    _, _, M = signal.stft(mixed, **STFT)
    _, _, A = signal.stft(alarm, **STFT)
    h = (M * A.conj()).sum(1) / ((np.abs(A) ** 2).sum(1) + 1e-20)
    h = np.where(np.abs(h - 1) < 0.5, h, 1)[:, None]
    rest = M - h * A
    # soften whatever alarm residue is left, using the alarm as a guide
    keep = np.clip(1 - 0.1 * np.abs(A) ** 2 / (np.abs(rest) ** 2 + 1e-20), 0.2, 1)
    _, clean = signal.istft(rest * keep, **STFT)
    clean = clean[:n]
    print(f"  repeat at {T0 + guess:5.2f} s: lag {(k - 480 + delay) / SR * 1000:+.2f} ms, "
          f"level removed {db(mixed) - db(clean):.1f} dB")
    pieces.append(clean[SR // 10:-SR // 10])

ramp = np.sin(np.linspace(0, np.pi / 2, SR // 10))
joined = pieces[0]
for piece in pieces[1:]:
    seam = joined[-len(ramp):] * ramp[::-1] + piece[:len(ramp)] * ramp
    joined = np.concatenate([joined[:-len(ramp)], seam, piece[len(ramp):]])
# Cut a short piece that repeats unnoticeably. Its length is a whole number of the
# ringing's ~30 Hz flutter; pick the most even stretch whose ends match best.
FADE = SR // 10
envelope = np.abs(signal.hilbert(signal.sosfiltfilt(
    signal.butter(4, 9000, "highpass", fs=SR, output="sos"), joined)))[::48]
freqs, spectrum = signal.welch(envelope - envelope.mean(), 1000, nperseg=4096, nfft=65536)
near = (freqs > 27) & (freqs < 33)
beat = SR / freqs[near][np.argmax(spectrum[near])]  # samples per flutter cycle
_, _, Z = signal.stft(joined, **STFT)
levels = 10 * np.log10(np.array([(np.abs(Z[lo:lo + 32]) ** 2).sum(0)
                                 for lo in range(48, 560, 32)]) + 1e-20)  # per band, per frame
hop = STFT["nperseg"] - STFT["noverlap"]
best = None
for beats in range(55, 66):  # about 1.8 to 2.2 s
    length = round(beats * beat)
    for start in range(0, len(joined) - length - FADE, 480):
        head, tail = joined[start:start + FADE], joined[start + length:start + length + FADE]
        match = np.dot(head, tail) / (np.linalg.norm(head) * np.linalg.norm(tail))
        unevenness = levels[:, start // hop:(start + length) // hop].std(axis=1).mean()
        score = match - 0.25 * unevenness
        if best is None or score > best[0]:
            best = (score, start, length, match, unevenness)
_, start, length, match, unevenness = best
print(f"  cut at {start / SR:.2f} s, {length / SR:.3f} s long, end match {match:.2f}")
save("ring.wav", make_loop(joined[start:start + length + FADE], FADE / SR))
