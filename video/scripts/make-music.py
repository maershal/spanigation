"""Composes and synthesises the soundtrack: python scripts/make-music.py (needs numpy and ffmpeg).

Everything is generated here, without samples or borrowed melodies. 120 BPM means 15 video frames per beat,
so the cuts in src/timeline.ts and the scenes fall on beats. Section starts, in beats: 0, 6, 20, 50, 80, 100, end 120.
"""
import subprocess
from pathlib import Path

import numpy as np

RATE = 44100
BEAT = RATE // 2
BEATS = 120
rng = np.random.default_rng(7)
dry = np.zeros((BEATS * BEAT + RATE, 2))
wet = np.zeros_like(dry)

NOTES = {name: i for i, name in enumerate(['C', 'C#', 'D', 'D#', 'E', 'F', 'F#', 'G', 'G#', 'A', 'A#', 'B'])}


def hz(note):
    return 440 * 2 ** ((NOTES[note[:-1]] + 12 * (int(note[-1]) + 1) - 69) / 12)


def put(sound, beat, gain=1.0, pan=0.0, room=0.2):
    start = int(beat * BEAT)
    sound = sound[: len(dry) - start]
    sides = np.array([np.cos((pan + 1) * np.pi / 4), np.sin((pan + 1) * np.pi / 4)])
    part = sound[:, None] * sides * gain
    dry[start:start + len(sound)] += part
    wet[start:start + len(sound)] += part * room


def noise(seconds, low, high):
    n = int(seconds * RATE)
    spectrum = np.fft.rfft(rng.standard_normal(n))
    f = np.fft.rfftfreq(n, 1 / RATE)
    spectrum[(f < low) | (f > high)] = 0
    out = np.fft.irfft(spectrum, n)
    return out / np.abs(out).max()


def pluck(note, seconds=1.2, bright=0.6, damp=0.996):
    """A nylon string: a burst of noise circling in a delay line (Karplus-Strong)."""
    period = RATE / hz(note)
    size = int(period) - 1
    n = int(seconds * RATE)
    burst = rng.uniform(-1, 1, size + 3)
    for _ in range(int((1 - bright) * 8)):
        burst = (burst + np.roll(burst, 1)) / 2
    out = np.zeros(n + size + 3)
    out[: size + 3] = burst - burst.mean()
    # A small low-pass in the loop makes high partials die first; the second factor tunes the fraction of a sample.
    taps = np.convolve([0.1, 0.8, 0.1], [1 - (period % 1), period % 1])
    for start in range(size + 3, len(out), size):
        end = min(start + size, len(out))
        i = np.arange(start, end)
        out[i] = damp * sum(tap * out[i - size - k] for k, tap in enumerate(taps))
    out = out[:n] / np.abs(out[:n]).max()
    return out * np.minimum(1, np.linspace(seconds * 25, 0, n))


def decay(seconds, speed):
    return np.exp(-np.arange(int(seconds * RATE)) / RATE * speed)


def clap(high=True):
    out = np.zeros(int(0.2 * RATE))
    band = (1100, 5200) if high else (600, 2400)
    for delay in (0, 0.008, 0.017):
        i = int(delay * RATE)
        hit = noise(0.15, *band) * decay(0.15, 45)
        out[i:i + len(hit)] += hit[: len(out) - i]
    return out


def cajon():
    t = np.arange(int(0.3 * RATE)) / RATE
    return np.sin(2 * np.pi * (58 * t + 6 * (1 - np.exp(-t * 28)))) * np.exp(-t * 13) + 0.2 * noise(0.3, 200, 1800) * np.exp(-t * 60)


def slap():
    return noise(0.16, 900, 6500) * decay(0.16, 38)


def bass(note, beats):
    t = np.arange(int(beats * BEAT)) / RATE
    f = hz(note)
    tone = sum(np.sin(2 * np.pi * f * k * t) / k ** 1.6 for k in (1, 2, 3, 4))
    return 0.5 * tone * np.exp(-t * 2.5) * np.minimum(1, (t[-1] - t) * 60) * np.minimum(1, t * 300)


CHORDS = {
    'Am': ['A2', 'E3', 'A3', 'C4', 'E4'], 'G': ['G2', 'D3', 'G3', 'B3', 'G4'], 'F': ['F2', 'C3', 'F3', 'A3', 'F4'],
    'E': ['E2', 'B2', 'E3', 'G#3', 'B3', 'E4'], 'A': ['A2', 'E3', 'A3', 'C#4', 'E4', 'A4'], 'D': ['D3', 'A3', 'D4', 'F#4'],
}


def strum(chord, beat, gain=0.3, seconds=1.0, up=False, spread=0.012):
    strings = CHORDS[chord][::-1] if up else CHORDS[chord]
    for i, note in enumerate(strings):
        put(pluck(note, seconds, 0.7), beat + i * spread * 2, gain, -0.25 + 0.1 * i, 0.3)


def hit(chord, beat, gain=0.42):
    """A stab of the whole band."""
    strum(chord, beat, gain, 1.8)
    put(cajon(), beat, 0.95)
    put(clap(), beat, 0.45, 0.2, 0.4)
    put(bass(CHORDS[chord][0], 1.5), beat, 0.4)


def palmas(start, end, gain=0.24):
    """Two pairs of hands: one on the beat, the other between."""
    for eighth in range(int(start * 2), int(end * 2)):
        off = eighth % 2
        put(clap(bool(off)), eighth / 2, gain * (1.0 if off else 0.7), 0.5 if off else -0.5, 0.35)


def groove(start, chord, beats):
    root = CHORDS[chord][0]
    for b in range(beats):
        beat = start + b
        put(cajon(), beat, 0.8 if b % 2 == 0 else 0.35)
        if b % 2:
            put(slap(), beat, 0.32, 0.1)
        put(slap(), beat + 0.75, 0.13, -0.2)
        put(bass(root, 0.5), beat, 0.38)
        put(bass(root, 0.4), beat + 0.5, 0.24)
        strum(chord, beat, 0.17, 0.35)
        strum(chord, beat + 0.5, 0.13, 0.25, up=True)
        strum(chord, beat + 0.75, 0.10, 0.2)


def melody(start, line, gain=0.6):
    for offset, note, length in line:
        put(pluck(note, max(0.35, length * 0.8), 0.9), start + offset, gain, 0.25, 0.45)


# 0–6, hook: a hit for each word, then a run up into the icon.
for beat in (0, 0.5, 1):
    hit('E', beat, 0.3)
hit('F', 2, 0.42)
for i, note in enumerate(['E4', 'F4', 'G#4', 'A4', 'B4', 'C5', 'D5', 'E5']):
    put(pluck(note, 0.5, 0.9), 3 + i * 0.125, 0.4, 0.2, 0.4)
hit('E', 4)
rise = noise(1.0, 500, 9000) * np.linspace(0, 1, RATE) ** 3
put(rise, 4, 0.3)
for i in range(4):
    put(clap(), 5 + i / 4, 0.2 + i * 0.07, 0, 0.3)

# 6–20, problem: three hits for three forms, then a nervous ostinato on E and F.
for beat, chord in ((6, 'E'), (7, 'F'), (8, 'E')):
    hit(chord, beat)
for i in range(16, 40):
    beat = i / 2
    if beat >= 10:
        put(pluck('E3' if i % 2 == 0 else ('F3' if i % 4 == 1 else 'G#3'), 0.3, 0.8), beat, 0.4, -0.2)
        put(pluck('E4' if i % 4 else 'F4', 0.2, 0.9), beat + 0.25, 0.25, 0.3)
        put(bass('E2', 0.4), beat, 0.32)
        put(cajon(), beat, 0.55 if i % 2 == 0 else 0.25)
hit('F', 11)
palmas(10, 19)
hit('E', 15)
hit('F', 16)
hit('E', 17)
for i in range(8):
    put(slap(), 19 + i / 8, 0.1 + i * 0.04, (-1) ** i * 0.3)

# 20–50, the app: the Andalusian cadence with a melody of its own.
beat = 20
for chord, beats in (('Am', 4), ('G', 4), ('F', 4), ('E', 4), ('Am', 4), ('G', 4), ('F', 4), ('E', 2)):
    groove(beat, chord, beats)
    beat += beats
palmas(20, 49.5, 0.17)
FIRST = [(0, 'E4', 1), (1, 'A4', .5), (1.5, 'B4', .5), (2, 'C5', 1.5), (3.5, 'B4', .5),
         (4, 'D5', 1), (5, 'B4', .5), (5.5, 'G4', .5), (6, 'B4', 2),
         (8, 'C5', 1), (9, 'A4', .5), (9.5, 'F4', .5), (10, 'A4', 1.5), (11.5, 'G#4', .5),
         (12, 'B4', .5), (12.5, 'A4', .5), (13, 'G#4', 1), (14, 'E4', 2)]
SECOND = [(0, 'A4', .5), (.5, 'C5', .5), (1, 'E5', 1.5), (2.5, 'D5', .5), (3, 'C5', 1),
          (4, 'B4', .5), (4.5, 'D5', .5), (5, 'G5', 1), (6, 'D5', 1), (7, 'B4', 1),
          (8, 'A4', .5), (8.5, 'C5', .5), (9, 'F5', 1), (10, 'E5', .5), (10.5, 'D5', .5), (11, 'C5', 1),
          (12, 'B4', .5), (12.5, 'C5', .25), (12.75, 'B4', .25), (13, 'G#4', 1)]
melody(20, FIRST)
melody(36, SECOND)

# 50–80, minigames and the rest of the app. Cuts at 50, 53, 58, 62, 66, 70, 73 and 76.
hit('E', 50)
hit('F', 50.75, 0.3)
hit('E', 51.5, 0.3)
for i, note in enumerate(['B3', 'C4', 'D4', 'E4', 'F4', 'G#4', 'B4', 'D5']):
    put(pluck(note, 0.4, 0.9), 52 + i * 0.125, 0.45, -0.2 + i * 0.06, 0.4)
# The sniper: a held breath over ticking hands, then one shot.
put(bass('E2', 3.5), 53, 0.45)
for i in range(14):
    put(clap(True), 53 + i / 4, 0.09 + 0.012 * i, (-1) ** i * 0.6, 0.3)
for i in range(7):
    put(pluck('E4' if i % 2 else 'F4', 0.25, 0.8), 53 + i / 2, 0.32, 0.2, 0.5)
hit('E', 57, 0.6)
put(noise(0.5, 200, 7000) * decay(0.5, 14), 57, 0.4, 0, 0.7)
# The three boards: a faster hand on the same cadence, with a hit on each reveal.
for start, chord, beats in ((58, 'Am', 4), (62, 'G', 4), (66, 'F', 2), (68, 'E', 2), (70, 'Am', 3), (73, 'G', 3), (76, 'F', 2), (78, 'E', 2)):
    groove(start, chord, beats)
hit('E', 68, 0.4)
for start in (58, 62, 66, 70, 73, 76):
    put(cajon(), start, 0.5)
    put(clap(), start, 0.4, 0, 0.4)
palmas(58, 79.5, 0.22)
melody(58, [(0, 'A4', .25), (.25, 'B4', .25), (.5, 'C5', .5), (1, 'E5', .5), (1.5, 'C5', .5), (2, 'A4', .5), (2.5, 'C5', .5), (3, 'E5', 1),
            (4, 'D5', .25), (4.25, 'C5', .25), (4.5, 'B4', .5), (5, 'D5', .5), (5.5, 'B4', .5), (6, 'G4', .5), (6.5, 'B4', .5), (7, 'D5', 1),
            (8, 'C5', .5), (8.5, 'A4', .5), (9, 'F5', 1), (10, 'E5', 1), (11, 'D5', .5), (11.5, 'B4', .5),
            (12, 'C5', 1), (13, 'E5', .5), (13.5, 'A5', 1.5), (15, 'G5', 1), (16, 'D5', .5), (16.5, 'B4', 1.5),
            (18, 'C5', .5), (18.5, 'A4', .5), (19, 'F4', 1), (20, 'G#4', .5), (20.5, 'B4', .5), (21, 'E5', 1)])

# 80–100, counters: each takes five beats and one step of the cadence down.
for i, chord in enumerate(('Am', 'G', 'F', 'E')):
    start = 80 + i * 5
    hit(chord, start)
    root = CHORDS[chord]
    for k in range(8):  # the counter runs up
        put(pluck(root[1 + k % (len(root) - 1)], 0.3, 0.9), start + 0.25 + k * 0.25, 0.3, 0.3, 0.3)
    for b in range(1, 5):
        put(cajon(), start + b, 0.6)
        put(bass(root[0], 0.6), start + b, 0.32)
        strum(chord, start + b, 0.16, 0.4)
        strum(chord, start + b + 0.5, 0.12, 0.3, up=True)
    palmas(start + 1, start + 5, 0.24)
    for k in range(4):
        put(slap(), start + 4 + k / 4, 0.14 + 0.05 * k)

# 100–120, finale: home, in the major.
hit('A', 100, 0.46)
strum('A', 102, 0.2)
hit('D', 104)
groove(105, 'A', 2)
groove(107, 'D', 2)
palmas(105, 109, 0.2)
melody(105, [(0, 'E4', .5), (.5, 'A4', .5), (1, 'C#5', .5), (1.5, 'E5', .5), (2, 'F#5', 1), (3, 'E5', .5), (3.5, 'D5', .5)])
for beat, chord in ((109, 'D'), (110, 'E'), (111, 'A')):
    hit(chord, beat, 0.46)
groove(112, 'A', 4)
palmas(112, 116, 0.18)
melody(112, [(0, 'C#5', .5), (.5, 'E5', .5), (1, 'A5', 1), (2, 'G#5', .5), (2.5, 'F#5', .5), (3, 'E5', 1)])
hit('A', 116, 0.5)
put(pluck('A4', 2.5, 0.9, 0.998), 116, 0.4, 0.2, 0.5)

# A short room, a soft limiter and a fade at the very end.
n = len(dry) + RATE
size = int(1.1 * RATE)
tail = rng.standard_normal((size, 2)) * np.exp(-np.arange(size) / RATE * 6)[:, None]
tail /= np.sqrt((tail ** 2).sum(axis=0))
room = np.fft.irfft(np.fft.rfft(wet, n, axis=0) * np.fft.rfft(tail, n, axis=0), n, axis=0)[: len(dry)]
song = (dry + room)[: BEATS * BEAT]
song = np.tanh(song / np.quantile(np.abs(song), 0.999) * 1.2)
fade = RATE
song[-fade:] *= np.linspace(1, 0, fade)[:, None]

target = Path(__file__).parent.parent / 'src/assets/music.mp3'
subprocess.run(
    ['ffmpeg', '-v', 'error', '-y', '-f', 'f32le', '-ar', str(RATE), '-ac', '2', '-i', '-', '-af', 'loudnorm=I=-15:TP=-1.5:LRA=9',
     '-ar', str(RATE), '-b:a', '160k', str(target)],
    input=song.astype('<f4').tobytes(), check=True,
)
print(target)
