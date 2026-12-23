#!/usr/bin/env python3
"""Cuts "Powering On" by nyteryzer into two seamless menu loops.

    python3 tools/music/mix.py song.mp3 OUT_DIR

day.ogg    five 8-bar phrases (92.3 s), softer highs, at menu loudness
night.ogg  the same loop slowed a little, muffled and roomy, for the lamp-lit shelf

Needs ffmpeg and numpy. The song itself is not kept in the repository.
"""
import subprocess
import sys
from pathlib import Path

import numpy as np

SR = 48000
PHRASE = 32 * 60 / 104      # 8 bars at 104 BPM
START, PHRASES, FADE = 32.0, 5, 1.2
NIGHT_SPEED = 0.92


def ff(args, data=None):
    return subprocess.run(["ffmpeg", "-v", "error", "-y", *args], input=data, stdout=subprocess.PIPE, check=True).stdout


def decode(path):
    return np.frombuffer(ff(["-i", str(path), "-vn", "-ac", "2", "-ar", str(SR), "-f", "f32le", "-"]), np.float32).reshape(-1, 2)


def cut(song):
    """The loop: its last moments blend into what comes just before its start, so the end runs into the beginning."""
    mono = song.mean(1)
    a, n, f = int(START * SR), round(PHRASE * PHRASES * SR), int(FADE * SR)
    ref = mono[a - f:a]
    slip = max(range(-1500, 1501, 5), key=lambda d: float(ref @ mono[a + n + d - f:a + n + d]))   # line the two waves up
    n += slip
    out = song[a:a + n].copy()
    t = np.linspace(0, np.pi / 2, f)[:, None]
    out[-f:] = out[-f:] * np.cos(t) + song[a - f:a] * np.sin(t)
    return out


def treat(loop, chain, speed=1.0):
    """Runs effects over three rounds and keeps the middle one, so echoes carry across the seam."""
    raw = np.concatenate([loop] * 3).astype(np.float32).tobytes()
    pcm = np.frombuffer(ff(["-f", "f32le", "-ar", str(SR), "-ac", "2", "-i", "-", "-af", chain, "-ar", str(SR), "-f", "f32le", "-"], raw), np.float32).reshape(-1, 2)
    n = round(len(loop) / speed)
    return pcm[n:2 * n]


def level(x, lufs):
    log = subprocess.run(["ffmpeg", "-hide_banner", "-f", "f32le", "-ar", str(SR), "-ac", "2", "-i", "-", "-af", "ebur128", "-f", "null", "-"],
                         input=x.astype(np.float32).tobytes(), stderr=subprocess.PIPE, check=True).stderr.decode()
    now = float(log.rsplit("I:", 1)[1].split("LUFS")[0])
    return np.clip(x * 10 ** ((lufs - now) / 20), -.98, .98)


def save(x, path, rate, q):
    ff(["-f", "f32le", "-ar", str(SR), "-ac", "2", "-i", "-", "-ar", str(rate), "-c:a", "libvorbis", "-q:a", str(q),
        "-metadata", "title=" + path.stem, "-metadata", "artist=nyteryzer", str(path)], x.astype(np.float32).tobytes())


def main():
    out = Path(sys.argv[2]); out.mkdir(parents=True, exist_ok=True)
    loop = cut(decode(sys.argv[1]))
    day = treat(loop, "highpass=f=45,treble=g=-4:f=5000,acompressor=threshold=-20dB:ratio=2:attack=30:release=300")
    save(level(day, -20), out / "day.ogg", 44100, 0)
    night = treat(loop, f"asetrate={round(SR * NIGHT_SPEED)},aresample={SR},highpass=f=40,lowpass=f=2200,"
                        "aecho=0.8:0.7:90|170|290:0.28|0.2|0.12,extrastereo=m=1.3", NIGHT_SPEED)
    save(level(night, -22), out / "night.ogg", 32000, 0)


if __name__ == "__main__":
    main()
