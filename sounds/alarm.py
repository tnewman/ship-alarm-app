#!/usr/bin/env python3
"""Build out/alarm.wav: one alarm pulse and its gap, with the thunk removed.

The pulse is taken from before the ringing starts, so only the thunk has to be
filtered out:

1. Subtract the thunk's spectrum, measured where the alarm is not sounding.
2. In the low frequencies, keep only the alarm's harmonics.
3. High-pass what is left.
4. Find where the pulses start, and loop from one start to the next.
"""
import numpy as np
from scipy import ndimage, signal

from audio import (EPSILON, SAMPLE_RATE, butterworth, cut, load_recording,
                   make_loop, normalize, save_wav)

# Subtracting the thunk
STFT = dict(fs=SAMPLE_RATE, nperseg=2048, noverlap=1536)
THUNK_ONLY_S = (37.4, 46)  # thunks without the alarm
THUNK_PERCENTILE = 90  # of the power in each frequency bin over that stretch
THUNK_OVERSUBTRACTION = 2  # higher removes more thunk and more alarm
MIN_GAIN = 0.02  # floor for the subtraction, which avoids artifacts

# Keeping the alarm's harmonics
HARMONIC_STFT = dict(fs=SAMPLE_RATE, nperseg=8192, noverlap=7168)
FUNDAMENTAL_HZ = 117.3  # the alarm's harmonics are multiples of this
HARMONIC_HALF_WIDTH_HZ = 12  # kept either side of each harmonic
HARMONIC_LIMIT_HZ = 1000  # only filtered below this
BETWEEN_HARMONICS_GAIN = 0.08
HIGHPASS_HZ = 520

# Finding the pulses
ONSET_CUTOFF_HZ = 1800  # onsets are detected above this
ENVELOPE_WINDOW_S = 0.01
LEVEL_REFERENCE_S = (3.7, 7.5)  # alarm used to set the loudness threshold
ONSET_THRESHOLD = 0.3  # fraction of the 90th percentile level there
ONSET_SEARCH_S = (3.3, 7.2)
QUIET_BEFORE_ONSET_S = 0.1  # a pulse only starts after this much quiet
LEAD_IN_S = 0.01  # audio kept before an onset
LOOP_FADE_S = 0.01


def subtract_thunk(samples):
    """Turn down each part of the spectrum by how loud the thunk is there."""
    _, _, thunk_stft = signal.stft(cut(samples, *THUNK_ONLY_S), **STFT)
    thunk_power = np.percentile(np.abs(thunk_stft) ** 2, THUNK_PERCENTILE,
                                axis=1, keepdims=True)
    _, _, stft = signal.stft(samples, **STFT)
    gain = np.clip(
        1 - THUNK_OVERSUBTRACTION * thunk_power
        / (np.abs(stft) ** 2 + EPSILON),
        MIN_GAIN, 1)
    gain = ndimage.uniform_filter(gain, size=(3, 3))
    _, cleaned = signal.istft(stft * gain, **STFT)
    return cleaned[:len(samples)]


def keep_alarm_harmonics(samples):
    """Turn down low frequencies that fall between the alarm's harmonics."""
    freqs, _, stft = signal.stft(samples, **HARMONIC_STFT)
    nearest_harmonic = FUNDAMENTAL_HZ * np.round(freqs / FUNDAMENTAL_HZ)
    off_harmonic = np.abs(freqs - nearest_harmonic) > HARMONIC_HALF_WIDTH_HZ
    stft[(freqs < HARMONIC_LIMIT_HZ) & off_harmonic] *= BETWEEN_HARMONICS_GAIN
    _, cleaned = signal.istft(stft, **HARMONIC_STFT)
    return cleaned[:len(samples)]


def find_pulse_onsets(mono):
    """Return the sample positions where alarm pulses start."""
    treble = butterworth(mono, 8, ONSET_CUTOFF_HZ, "highpass")
    envelope = ndimage.uniform_filter1d(
        np.abs(treble), int(ENVELOPE_WINDOW_S * SAMPLE_RATE))
    reference = np.percentile(cut(envelope, *LEVEL_REFERENCE_S), 90)
    loud = envelope > ONSET_THRESHOLD * reference

    rising_edges = np.flatnonzero(loud[1:] & ~loud[:-1]) + 1
    first, last = (t * SAMPLE_RATE for t in ONSET_SEARCH_S)
    quiet = int(QUIET_BEFORE_ONSET_S * SAMPLE_RATE)
    return [i for i in rising_edges
            if first < i < last and not loud[i - quiet:i].any()]


def clean_channel(samples):
    """Remove the thunk from one channel of the recording."""
    cleaned = keep_alarm_harmonics(subtract_thunk(samples))
    return butterworth(cleaned, 8, HIGHPASS_HZ, "highpass")


def main():
    stereo = load_recording()
    mono = stereo.mean(axis=1)  # both channels are cut at the same points
    cleaned = np.column_stack([clean_channel(channel) for channel in stereo.T])

    # loop from the second pulse to the third, plus the crossfade
    onsets = find_pulse_onsets(mono)
    lead_in = int(LEAD_IN_S * SAMPLE_RATE)
    fade_length = int(LOOP_FADE_S * SAMPLE_RATE)
    start, end = onsets[1] - lead_in, onsets[2] - lead_in
    pulse = cleaned[start:end + fade_length]
    save_wav("alarm.wav", normalize(make_loop(pulse, fade_length)))


if __name__ == "__main__":
    main()
