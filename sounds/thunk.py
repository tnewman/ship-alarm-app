#!/usr/bin/env python3
"""Build out/thunk.wav: one thunk, padded to the original spacing so it loops.

The recording repeats the same thunk sample about every 0.751 s. Everything else
is unrelated to that timing, so a weighted average over all the repeats keeps
the thunk and largely cancels the rest:

1. Find every repeat by correlating the first hit against the whole recording.
2. Average the repeats, giving the noisier ones less weight.
3. Filter out the noise that is left, then trim the hit and add the silence that
   follows it.
"""
import numpy as np
from scipy import ndimage, signal

from audio import (EPSILON, SAMPLE_RATE, butterworth, load_recording, normalize,
                   save_wav)

# Finding the repeats
FIRST_HIT_S = 0.248  # where the first hit of the opening is
PRE_HIT_S = 0.04  # audio kept before the start of a hit
HIT_LENGTH_S = 0.42  # length of each repeat that is taken, including PRE_HIT_S
MATCH_BAND_HZ = [400, 900]  # band used to recognize the thunk
MIN_SIMILARITY = 0.55  # correlation needed to count as a repeat
MIN_SPACING_S = 0.4  # repeats cannot be closer together than this
FADE_OUT_START_S = 46  # the recording fades out after this

# Cleaning up the average
RUMBLE_CUTOFF_HZ = 300  # everything below this is removed
WEIGHTING_PASSES = 4
WIENER_STFT = dict(fs=SAMPLE_RATE, nperseg=1024, noverlap=896)
NOISE_OVERSUBTRACTION = 3  # higher removes more noise and more of the thunk
MIN_GAIN = 0.03  # floor for the Wiener filter, which avoids artifacts
# The thunk has little above this; what is there is hiss and alarm residue.
TREBLE_CUTOFF_HZ = 1800

# Envelope applied to the finished hit
RISE_S = 0.012  # fade-in, ending where the hit starts
HOLD_S = 0.11  # full level
FALL_S = 0.24  # fade-out


def remove_rumble(samples, axis=0):
    return butterworth(samples, 4, RUMBLE_CUTOFF_HZ, "highpass", axis=axis)


def find_repeats(stereo):
    """Find every copy of the opening hit.

    Returns the start of each copy, in samples, and how similar each one is to
    the first hit (at most 1). The spacing is not perfectly regular, so each
    copy is located individually.
    """
    key = butterworth(stereo.mean(axis=1), 4, MATCH_BAND_HZ, "bandpass")
    length = int(HIT_LENGTH_S * SAMPLE_RATE)
    first = int(FIRST_HIT_S * SAMPLE_RATE) - int(PRE_HIT_S * SAMPLE_RATE)
    reference = key[first:first + length]

    # normalized cross-correlation of the reference with every position
    correlation = signal.fftconvolve(key, reference[::-1], "valid")
    window_power = signal.fftconvolve(key ** 2, np.ones(length), "valid")
    window_norm = np.sqrt(np.maximum(window_power, 1e-9))
    similarity = correlation / (window_norm * np.linalg.norm(reference))

    starts, _ = signal.find_peaks(similarity, height=MIN_SIMILARITY,
                                  distance=int(MIN_SPACING_S * SAMPLE_RATE))
    starts = starts[starts < FADE_OUT_START_S * SAMPLE_RATE]
    return starts, similarity[starts]


def weighted_average(takes):
    """Average the takes, giving noisy ones (alarm or ringing on top) less weight.

    `takes` has shape (takes, samples, channels). Each pass measures how far
    every take is from the current average and reweights it to match.
    """
    weights = np.ones(len(takes))
    for _ in range(WEIGHTING_PASSES):
        mean = np.average(takes, axis=0, weights=weights)
        residual = remove_rumble(takes - mean, axis=1)
        weights = 1 / ((residual ** 2).mean(axis=(1, 2)) + 1e-12)
    return np.average(takes, axis=0, weights=weights)


def estimate_noise(takes):
    """Estimate the noise left in an average of the takes.

    The even and odd takes are averaged separately. Both halves contain the
    thunk, so what they disagree on is noise.
    """
    difference = weighted_average(takes[0::2]) - weighted_average(takes[1::2])
    return remove_rumble(difference / 2)


def signal_to_noise_db(takes):
    """How far the thunk stands above the leftover noise, in dB."""
    even = weighted_average(takes[0::2])
    odd = weighted_average(takes[1::2])
    noise = remove_rumble((even - odd) / 2)
    thunk = remove_rumble((even + odd) / 2)
    return 10 * np.log10((thunk ** 2).sum() / (noise ** 2).sum())


def reduce_noise(hit, noise):
    """Wiener filter the hit using the spectrum of the noise estimate.

    Returns (samples, channels), possibly slightly longer than the input.
    """
    _, _, noise_stft = signal.stft(noise.T, **WIENER_STFT)
    _, _, hit_stft = signal.stft(hit.T, **WIENER_STFT)
    # filter sizes are (channel, frequency, time)
    noise_power = (np.abs(noise_stft) ** 2).mean(axis=-1, keepdims=True)
    hit_power = ndimage.uniform_filter(np.abs(hit_stft) ** 2, size=(1, 3, 5))
    gain = np.clip(
        1 - NOISE_OVERSUBTRACTION * noise_power / (hit_power + EPSILON),
        MIN_GAIN, 1)
    gain = ndimage.uniform_filter(gain, size=(1, 3, 3))
    _, cleaned = signal.istft(hit_stft * gain, **WIENER_STFT)
    return cleaned.T


def shape_envelope(hit):
    """Fade in just before the hit and fade out after it, silencing the rest."""
    rise = int(RISE_S * SAMPLE_RATE)
    hold = int(HOLD_S * SAMPLE_RATE)
    fall = int(FALL_S * SAMPLE_RATE)
    curve = np.r_[np.linspace(0, 1, rise),
                  np.ones(hold),
                  np.cos(np.linspace(0, np.pi / 2, fall)) ** 2]
    start = int(PRE_HIT_S * SAMPLE_RATE) - rise
    envelope = np.zeros(len(hit))
    envelope[start:start + len(curve)] = curve
    return hit * envelope[:, None]


def pad_to_period(hit, period):
    """Follow the hit with silence until the next one is due."""
    padded = np.zeros((int(round(period)), 2))
    padded[:len(hit)] = hit
    return padded


def main():
    stereo = load_recording()
    length = int(HIT_LENGTH_S * SAMPLE_RATE)

    starts, similarity = find_repeats(stereo)
    takes = np.array([stereo[start:start + length] for start in starts])
    period = np.median(np.diff(starts))  # samples
    print(f"{len(takes)} repeats, median similarity {np.median(similarity):.2f}, "
          f"spacing {period / SAMPLE_RATE:.4f} s")
    print(f"hit-to-leftover-noise: "
          f"opening 5 hits {signal_to_noise_db(takes[:5]):.1f} dB, "
          f"all {len(takes)} hits {signal_to_noise_db(takes):.1f} dB")

    hit = remove_rumble(weighted_average(takes))
    hit = reduce_noise(hit, estimate_noise(takes))
    hit = butterworth(hit[:length], 6, TREBLE_CUTOFF_HZ, "lowpass")
    hit = normalize(shape_envelope(hit))
    save_wav("thunk.wav", pad_to_period(hit, period))


if __name__ == "__main__":
    main()
