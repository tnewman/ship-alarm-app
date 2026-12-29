#!/usr/bin/env python3
"""Build out/ring.wav: the ringing with the alarm and thunk removed.

The alarm is an exact digital loop, so a clean copy of it from before the
ringing starts can be aligned with each later repeat and subtracted:

1. High-pass the recording, which removes the thunk.
2. For each repeat of the alarm, align the clean copy to a fraction of a sample,
   match its level in each frequency bin and subtract it.
3. Join what is left of the repeats into one long stretch of ringing.
4. The ringing is continuous, so cut a short, even piece of it and loop that.
"""
from dataclasses import dataclass

import numpy as np
from scipy import signal

from audio import (EPSILON, SAMPLE_RATE, butterworth, cut, fade_in_ramp,
                   load_recording, make_loop, normalize, save_wav)

STFT = dict(fs=SAMPLE_RATE, nperseg=2048, noverlap=1536)
HOP = STFT["nperseg"] - STFT["noverlap"]  # samples between STFT frames

# Removing the alarm
THUNK_CUTOFF_HZ = 1000  # removes the thunk; little ringing lives below this
CLEAN_ALARM_S = (3.65, 7.5)  # alarm with no ringing over it
REPEAT_OFFSETS_S = (6.039, 12.079, 18.118, 24.464)  # later repeats, after that
SEARCH_MARGIN = 480  # samples searched either side of the expected position
MAX_GAIN_ERROR = 0.5  # fitted gains further than this from 1 are not trusted
RESIDUE_SUPPRESSION = 0.1  # how strongly leftover alarm is turned down
MIN_GAIN = 0.2  # floor for that suppression
EDGE_TRIM_S = 0.1  # trimmed from both ends of each repeat
CROSSFADE_S = 0.1  # used to join the repeats and to close the loop

# Measuring the ringing's flutter, a regular wobble in its level
FLUTTER_CUTOFF_HZ = 9000  # the flutter is measured above this
FLUTTER_RANGE_HZ = (27, 33)  # expected flutter rate
ENVELOPE_DECIMATION = 48  # keep every 48th sample of the envelope (1 kHz)

# Choosing the loop
LOOP_BEATS = range(55, 66)  # candidate lengths in flutter cycles, 1.8 to 2.2 s
START_STEP = 480  # samples between candidate start positions
BAND_BINS = range(48, 560, 32)  # STFT bin where each 32-bin band starts
UNEVENNESS_PENALTY = 0.25


@dataclass
class LoopCandidate:
    """A stretch of the ringing that could be looped."""
    start: int  # samples
    length: int  # samples, not counting the crossfade
    end_match: float  # similarity of the two ends that get crossfaded
    unevenness: float  # how much the level varies, in dB

    @property
    def score(self):
        return self.end_match - UNEVENNESS_PENALTY * self.unevenness


def level_db(samples):
    return 10 * np.log10(np.mean(samples ** 2) + EPSILON)


def subsample_peak_offset(before, peak, after):
    """Locate a peak between samples by fitting a parabola to three values.

    Returns the offset from the middle value, in samples.
    """
    return 0.5 * (before - after) / (before - 2 * peak + after)


def delay_samples(samples, delay):
    """Delay a signal by a fraction of a sample, using its spectrum."""
    pad = 64  # keeps the ends from wrapping into each other
    size = len(samples) + 2 * pad
    spectrum = np.fft.rfft(np.pad(samples, (pad, pad)))
    spectrum *= np.exp(-2j * np.pi * np.fft.rfftfreq(size) * delay)
    return np.fft.irfft(spectrum, size)[pad:-pad]


def align_alarm(recording, template, expected_start):
    """Find a repeat of the alarm near `expected_start` in a mono recording.

    Returns where the best match starts, plus the fraction of a sample by which
    the repeat is later than that.
    """
    search_start = expected_start - SEARCH_MARGIN
    search_end = expected_start + len(template) + SEARCH_MARGIN
    score = signal.correlate(recording[search_start:search_end], template,
                             "valid")
    best = int(np.argmax(score))
    fraction = subsample_peak_offset(*score[best - 1:best + 2])
    return search_start + best, fraction


def subtract_alarm(mixed, alarm):
    """Remove the aligned alarm from a stretch of the recording."""
    _, _, mixed_stft = signal.stft(mixed, **STFT)
    _, _, alarm_stft = signal.stft(alarm, **STFT)

    # fit one complex gain per frequency bin over the whole stretch
    cross_power = (mixed_stft * alarm_stft.conj()).sum(1)
    alarm_power = (np.abs(alarm_stft) ** 2).sum(1)
    gain = cross_power / (alarm_power + EPSILON)
    gain = np.where(np.abs(gain - 1) < MAX_GAIN_ERROR, gain, 1)[:, None]
    rest = mixed_stft - gain * alarm_stft

    # soften whatever alarm residue is left, using the alarm as a guide
    residue_ratio = np.abs(alarm_stft) ** 2 / (np.abs(rest) ** 2 + EPSILON)
    keep = np.clip(1 - RESIDUE_SUPPRESSION * residue_ratio, MIN_GAIN, 1)

    _, cleaned = signal.istft(rest * keep, **STFT)
    return cleaned[:len(mixed)]


def extract_ringing(recording):
    """Subtract the alarm from each of its repeats and return what is left.

    Both channels are aligned using the mono mix, so they stay in step.
    """
    mono = recording.mean(axis=1)
    template = cut(recording, *CLEAN_ALARM_S)
    mono_template = template.mean(axis=1)
    trim = int(EDGE_TRIM_S * SAMPLE_RATE)
    pieces = []
    for offset_s in REPEAT_OFFSETS_S:
        start_s = CLEAN_ALARM_S[0] + offset_s
        expected = round(start_s * SAMPLE_RATE)
        start, fraction = align_alarm(mono, mono_template, expected)
        mixed = recording[start:start + len(template)]
        cleaned = np.column_stack([
            subtract_alarm(mixed_channel,
                           delay_samples(template_channel, fraction))
            for mixed_channel, template_channel in zip(mixed.T, template.T)])
        lag = start - expected + fraction
        print(f"  repeat at {start_s:5.2f} s: "
              f"lag {lag / SAMPLE_RATE * 1000:+.2f} ms, "
              f"level removed {level_db(mixed) - level_db(cleaned):.1f} dB")
        pieces.append(cleaned[trim:-trim])
    return pieces


def crossfade_join(pieces, fade_length):
    """Concatenate the pieces, crossfading each into the next."""
    ramp = fade_in_ramp(fade_length)
    joined = pieces[0]
    for piece in pieces[1:]:
        seam = (joined[-fade_length:] * ramp[::-1]
                + piece[:fade_length] * ramp)
        joined = np.concatenate(
            [joined[:-fade_length], seam, piece[fade_length:]])
    return joined


def measure_flutter_period(ringing):
    """Return the length of one flutter cycle, in samples."""
    treble = butterworth(ringing, 4, FLUTTER_CUTOFF_HZ, "highpass")
    envelope = np.abs(signal.hilbert(treble))[::ENVELOPE_DECIMATION]
    freqs, power = signal.welch(envelope - envelope.mean(),
                                SAMPLE_RATE // ENVELOPE_DECIMATION,
                                nperseg=4096, nfft=65536)
    low, high = FLUTTER_RANGE_HZ
    near = (freqs > low) & (freqs < high)
    return SAMPLE_RATE / freqs[near][np.argmax(power[near])]


def band_levels(samples):
    """Level of each frequency band in each STFT frame, in dB."""
    _, _, stft = signal.stft(samples, **STFT)
    power = np.array([(np.abs(stft[low:low + BAND_BINS.step]) ** 2).sum(0)
                      for low in BAND_BINS])
    return 10 * np.log10(power + EPSILON)


def choose_loop(ringing, flutter_period, fade_length):
    """Pick the most even stretch of ringing whose ends match best.

    Candidate lengths are whole numbers of flutter cycles, so the flutter stays
    in rhythm across the loop point.
    """
    levels = band_levels(ringing)
    best = None
    for beats in LOOP_BEATS:
        length = round(beats * flutter_period)
        last_start = len(ringing) - length - fade_length
        for start in range(0, last_start, START_STEP):
            head = ringing[start:start + fade_length]
            tail = ringing[start + length:start + length + fade_length]
            frames = levels[:, start // HOP:(start + length) // HOP]
            candidate = LoopCandidate(
                start=start,
                length=length,
                end_match=(np.dot(head, tail)
                           / (np.linalg.norm(head) * np.linalg.norm(tail))),
                unevenness=frames.std(axis=1).mean(),
            )
            if best is None or candidate.score > best.score:
                best = candidate
    return best


def main():
    recording = butterworth(load_recording(), 8, THUNK_CUTOFF_HZ, "highpass")
    fade_length = int(CROSSFADE_S * SAMPLE_RATE)

    ringing = crossfade_join(extract_ringing(recording), fade_length)
    mono = ringing.mean(axis=1)
    loop = choose_loop(mono, measure_flutter_period(mono), fade_length)
    print(f"  cut at {loop.start / SAMPLE_RATE:.2f} s, "
          f"{loop.length / SAMPLE_RATE:.3f} s long, "
          f"end match {loop.end_match:.2f}")

    stretch = ringing[loop.start:loop.start + loop.length + fade_length]
    save_wav("ring.wav", normalize(make_loop(stretch, fade_length)))


if __name__ == "__main__":
    main()
