#!/usr/bin/env python3
"""Build out/alarm.wav: one alarm pulse and its gap, with only the buzzer left.

The pulse is taken from before the ringing starts, so what has to go is the
thunk, the recording's own clicks and the unevenness after the pulse:

1. Subtract the thunk's spectrum, measured where the alarm is not sounding.
2. Find where the pulses start, and loop one pulse period. The ends are joined
   in the quiet gap, away from the next attack, so the join is not heard.
3. After the pulse, keep only the buzzer's main tone and make it die away
   steadily.
4. Turn down ticks: very short bursts outside the main tone.
5. High-pass what is left, which removes the rest of the thunk.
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

# Finding the pulses
ONSET_CUTOFF_HZ = 1800  # onsets are detected above this
ENVELOPE_WINDOW_S = 0.01
LEVEL_REFERENCE_S = (3.7, 7.5)  # alarm used to set the loudness threshold
ONSET_THRESHOLD = 0.3  # fraction of the 90th percentile level there
ONSET_SEARCH_S = (3.3, 7.2)
QUIET_BEFORE_ONSET_S = 0.1  # a pulse only starts after this much quiet
JOIN_BEFORE_ONSET_S = 0.1  # the loop is joined this long before an onset
LEAD_IN_S = 0.01  # audio kept before the onset at the start of the file
LOOP_FADE_S = 0.08

# Smoothing the decay; times are from the start of the file
TONE_BAND_HZ = (2000, 3000)  # the buzzer's main tone
DECAY_S = (1.13, 1.545)  # from the end of the pulse to just before the next one
DECAY_END_DB = -45  # level the decay reaches, for a peak of PEAK_DB
TONE_FADE_S = 0.035  # to switch over to the main tone alone
TONE_RETURN_S = 0.02  # to switch back, ahead of the next attack
PULSE_LEVEL_S = (1.0, 1.13)  # the decay starts from the median level here
LEVEL_WINDOW_S = 0.02
DECAY_GAIN_RANGE_DB = (-30, 15)
DECAY_GAIN_SMOOTHING_S = 0.005
# the thunk left in the decay is capped at the median level around it
CAP_STFT = dict(fs=SAMPLE_RATE, nperseg=1024, noverlap=896)
CAP_MEDIAN_FRAMES = 67  # about 180 ms
CAP_START_S = 1.215
CAP_FADE_S = 0.02

# Removing ticks, in the bands either side of the main tone (None is no limit)
TICK_BANDS_HZ = ((1000, 2000), (2900, 4000), (4000, 7000), (7000, None))
TICK_POWER_WINDOW_S = 0.001
TICK_MEDIAN_WINDOW_S = 0.06  # the surroundings a tick is compared with
TICK_MEDIAN_STEP = 24  # samples; the median is only taken this often
TICK_LIMIT = 1.6  # times the median power; anything above is turned down
TICK_MARGIN_S = 0.0015  # the turned down stretch is widened by this
TICK_SMOOTHING_S = 0.0005

HIGHPASS_HZ = 1100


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


def filter_loop(loop, cutoff_hz, kind, order):
    """Filter a loop so that its end runs on into its start."""
    tiled = butterworth(np.tile(loop, (3, 1)), order, cutoff_hz, kind)
    return tiled[len(loop):2 * len(loop)]


def cap_bursts(loop):
    """Turn down, in each frequency, whatever only briefly rises in level."""
    _, _, stft = signal.stft(np.tile(loop, (3, 1)).T, **CAP_STFT)
    size = np.abs(stft)  # (channel, frequency, time)
    median = ndimage.median_filter(size, size=(1, 1, CAP_MEDIAN_FRAMES))
    _, capped = signal.istft(
        stft * np.minimum(1, median / (size + EPSILON)), **CAP_STFT)
    return capped.T[len(loop):2 * len(loop)]


def smooth_decay(loop):
    """Make the gap after the pulse a steady fade of the buzzer's main tone."""
    times = np.arange(len(loop)) / SAMPLE_RATE
    start, end = DECAY_S

    blend = np.interp(
        times, [CAP_START_S, CAP_START_S + CAP_FADE_S, end,
                end + TONE_RETURN_S],
        [0, 1, 1, 0])[:, None]
    loop = loop * (1 - blend) + cap_bursts(loop) * blend

    tone = filter_loop(loop, TONE_BAND_HZ, "bandpass", 4)
    blend = np.interp(
        times, [start, start + TONE_FADE_S, end, end + TONE_RETURN_S],
        [0, 1, 1, 0])[:, None]
    loop = loop * (1 - blend) + tone * blend

    power = ndimage.uniform_filter1d(
        (loop ** 2).mean(axis=1), int(LEVEL_WINDOW_S * SAMPLE_RATE),
        mode="wrap")
    level = 10 * np.log10(power + EPSILON)
    pulse_level = np.median(cut(level, *PULSE_LEVEL_S))
    target = np.interp(times, DECAY_S, [pulse_level, DECAY_END_DB])
    gain = np.clip(target - level, *DECAY_GAIN_RANGE_DB)
    gain *= np.interp(
        times, [start - 0.01, start + 0.02, end + 0.005, end + TONE_RETURN_S],
        [0, 1, 1, 0])
    gain = ndimage.gaussian_filter1d(
        gain, DECAY_GAIN_SMOOTHING_S * SAMPLE_RATE)
    return loop * 10 ** (gain[:, None] / 20)


def remove_ticks(loop):
    """Turn down bursts that stand out from the sound around them."""
    tiled = np.tile(loop, (3, 1))
    result = tiled.copy()
    median_size = int(TICK_MEDIAN_WINDOW_S * SAMPLE_RATE / TICK_MEDIAN_STEP) + 1
    for low, high in TICK_BANDS_HZ:
        if high is None:
            band = butterworth(tiled, 4, low, "highpass")
        else:
            band = butterworth(tiled, 4, (low, high), "bandpass")
        power = ndimage.uniform_filter1d(
            (band ** 2).mean(axis=1), int(TICK_POWER_WINDOW_S * SAMPLE_RATE))
        median = ndimage.median_filter(
            power[::TICK_MEDIAN_STEP], median_size).repeat(TICK_MEDIAN_STEP)
        median = median[:len(power)]
        gain = np.minimum(
            1, np.sqrt(TICK_LIMIT * median / (power + EPSILON)))
        gain = ndimage.minimum_filter1d(
            gain, int(TICK_MARGIN_S * SAMPLE_RATE) + 1)
        gain = ndimage.gaussian_filter1d(gain, TICK_SMOOTHING_S * SAMPLE_RATE)
        result -= band * (1 - gain)[:, None]
    return result[len(loop):2 * len(loop)]


def main():
    stereo = load_recording()
    mono = stereo.mean(axis=1)  # both channels are cut at the same points
    cleaned = np.column_stack(
        [subtract_thunk(channel) for channel in stereo.T])

    # loop from the gap before the second pulse to the gap before the third
    onsets = find_pulse_onsets(mono)
    join = int(JOIN_BEFORE_ONSET_S * SAMPLE_RATE)
    lead_in = int(LEAD_IN_S * SAMPLE_RATE)
    fade_length = int(LOOP_FADE_S * SAMPLE_RATE)
    start, end = onsets[1] - join, onsets[2] - join
    pulse = cleaned[start:end + fade_length]
    loop = make_loop(pulse, fade_length)
    # a loop can start anywhere: start the file just before the attack
    loop = np.roll(loop, -(join - lead_in), axis=0)
    loop = smooth_decay(normalize(loop))
    loop = filter_loop(remove_ticks(loop), HIGHPASS_HZ, "highpass", 8)
    save_wav("alarm.wav", normalize(loop))


if __name__ == "__main__":
    main()
