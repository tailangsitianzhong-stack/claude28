#!/usr/bin/env python3
"""Lays a piece of music under a finished video. The picture is not touched.

    python3 tools/music.py <video> <music or a video with it> <out.mp4> [how loud the music is, LUFS: -21]

Music that is a little short is slowed to the length of the video, at the same pitch; it is never slowed by more than a tenth.
"""
import re
import subprocess
import sys

import numpy as np

SR = 48000


def read(path, speed=1.0):
    raw = subprocess.run(["ffmpeg", "-v", "error", "-i", path, "-vn", "-af", f"atempo={speed:.5f}", "-f", "f32le", "-ar", str(SR), "-ac", "2", "-"], capture_output=True, check=True).stdout
    return np.frombuffer(raw, np.float32).reshape(-1, 2).astype(np.float64)


def loudness(path):
    said = subprocess.run(["ffmpeg", "-hide_banner", "-nostats", "-i", path, "-vn", "-af", "ebur128", "-f", "null", "-"], capture_output=True, text=True, check=True).stderr
    return float(re.findall(r"I:\s+(-?[\d.]+) LUFS", said)[-1])


def main():
    video, song, out = sys.argv[1:4]
    want = float(sys.argv[4]) if len(sys.argv) > 4 else -21.0
    seen = subprocess.run(["ffprobe", "-v", "error", "-select_streams", "v", "-show_entries", "stream=duration", "-of", "csv=p=0", video], capture_output=True, text=True, check=True)
    length = round(float(seen.stdout) * SR)
    effects, music = read(video), read(song)
    speed = min(1.0, len(music) / length)
    if speed < 0.9:
        raise SystemExit(f"the music is {len(music) / SR:.1f} s and the video {length / SR:.1f} s: too short")
    print(f"the music at {speed:.3f} times its speed")
    music = read(song, speed)
    music = np.pad(music, ((0, max(0, length - len(music))), (0, 0)))[:length]
    effects = np.pad(effects, ((0, max(0, length - len(effects))), (0, 0)))[:length]
    music = music * 10 ** ((want - loudness(song)) / 20)
    # the music steps back a little where something loud happens
    step = SR // 100
    levels = np.array([np.abs(effects[i:i + step]).max() for i in range(0, length, step)])
    ducked = np.zeros(len(levels))
    held = 0.0
    for i, level in enumerate(levels):
        held = max(level, held * 0.92)
        ducked[i] = 1 - 0.45 * np.clip((held - 0.2) / 0.4, 0, 1)
    music *= np.interp(np.arange(length), np.arange(len(levels)) * step, ducked)[:, None]
    end = int(0.25 * SR)
    music[-end:] *= np.linspace(1, 0, end)[:, None]
    both = (effects + music).astype(np.float32)
    subprocess.run(["ffmpeg", "-y", "-v", "error", "-i", video, "-f", "f32le", "-ar", str(SR), "-ac", "2", "-i", "-", "-map", "0:v", "-map", "1:a", "-c:v", "copy",
                    "-af", "alimiter=limit=0.84:level=false", "-c:a", "aac", "-b:a", "192k", "-movflags", "+faststart", out], input=both.tobytes(), check=True)


if __name__ == "__main__":
    main()
