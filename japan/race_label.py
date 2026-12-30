#!/usr/bin/env python3
"""速さ比べ動画の左下の英語表示を日本語にする: race_label.py <race.mp4> <出力.mp4>

速さの数字は読み取らず、動画を作ったコード (race の Labels / Field / Script) と同じ式で時刻から計算する。
race の時刻や速さを変えたら、下の表も合わせること。出力は 1080x1920 (音はそのまま)。台本は crop [0, 656, 1080, 608]。
"""
import argparse, math, subprocess
from pathlib import Path
import numpy as np
from PIL import Image, ImageDraw, ImageFont

FPS = 60


F = np.float32                     # ゲーム側と同じ精度で計算する (大きい速さの下の桁まで合う)


def beat(n):                       # 曲の拍 → tick (1秒 = 20 tick)
    return F(4.2) + F(13.675) * F(n)


# 遅い順: 名前と速さ (m/s)
RACERS = [("ウサギ", 3.9), ("歩き", 4.3), ("ダッシュジャンプ", 7.1), ("トロッコ", 8.0),
          ("ネコ", 11.9), ("馬", 14.6), ("エリトラ+花火", 34.7), ("青氷のボート", 72.2)]
HUSH, OFF, LAP, SKY = beat(15), beat(27), beat(39), beat(43)


def passes(i):
    return 0 if i <= 0 else beat(2 * i - 1)


def smooth(a, b, t):
    p = min(1, max(0, (t - a) / (b - a)))
    return p * p * (3 - 2 * p)


def steve(t):
    if t < OFF:
        return 72.3
    p = float(min(F(1), max(F(0), (F(t) - OFF) / (LAP - F(6) - OFF))))
    return math.exp(math.log(340) + (math.log(299_792_458) - math.log(340)) * p)


def label(t):
    """その時刻に出ている表示 (順位, 名前, 速さの文字)。何も出ていなければ None。"""
    for i, (name, speed) in enumerate(RACERS):
        start, end = passes(i), HUSH + 1 if i == 7 else passes(i + 1)
        if start <= t < end:
            before = RACERS[i - 1][1] if i else 0
            return 8 - i, name, f"{before + (speed - before) * smooth(start, start + 9, t):.1f}"
    if beat(23.6) <= t < LAP - 4:
        v = steve(t)
        return 1, "スティーブ", f"{v:.1f}" if v < 100 else f"{round(v):,}"
    if t >= SKY + 16:
        return 1, "スティーブ", "∞"
    return None


def panel(font, rank, name, speed):
    im = Image.new("RGBA", (570, 120))
    d = ImageDraw.Draw(im)
    d.rounded_rectangle((-20, 0, 569, 119), 14, fill=(18, 18, 18, 255))
    player = name == "スティーブ"
    accent = (141, 243, 247) if player else (255, 224, 106)

    def fitted(text, size, width):
        while ImageFont.truetype(font, size).getlength(text) > width:
            size -= 2
        return ImageFont.truetype(font, size)

    d.text((90, 60), f"{rank}位", font=ImageFont.truetype(font, 66), fill=accent if player else (255, 255, 255), anchor="mm")
    d.text((180, 35), name, font=fitted(name, 40, 375), fill=(255, 255, 255), anchor="lm")
    text = "速さ ∞" if speed == "∞" else f"秒速 {speed}m"
    d.text((180, 87), text, font=fitted(text, 46, 375), fill=accent, anchor="lm")
    return im


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("video", type=Path)
    ap.add_argument("out", type=Path)
    ap.add_argument("--font", default="/usr/share/fonts/opentype/noto/NotoSansCJK-Black.ttc")
    args = ap.parse_args()
    read = subprocess.Popen(["ffmpeg", "-v", "error", "-i", str(args.video), "-vf", f"scale=1080:1920:flags=lanczos,fps={FPS},format=rgb24",
                             "-f", "rawvideo", "-"], stdout=subprocess.PIPE)
    write = subprocess.Popen(["ffmpeg", "-v", "error", "-y", "-f", "rawvideo", "-pix_fmt", "rgb24", "-s", "1080x1920", "-r", str(FPS),
                              "-i", "-", "-i", str(args.video), "-map", "0:v", "-map", "1:a?", "-c:v", "libx264", "-preset", "fast",
                              "-crf", "14", "-pix_fmt", "yuv420p", "-c:a", "copy", str(args.out)], stdin=subprocess.PIPE)
    n = 0
    while len(data := read.stdout.read(1080 * 1920 * 3)) == 1080 * 1920 * 3:
        picture = Image.frombuffer("RGB", (1080, 1920), data, "raw", "RGB", 0, 1).copy()
        if shown := label(n * 20 / FPS):
            tag = panel(args.font, *shown)
            picture.paste(tag, (0, 1144), tag)
        write.stdin.write(picture.tobytes())
        n += 1
    write.stdin.close()
    if read.wait() or write.wait():
        raise SystemExit("ffmpeg が失敗しました")
    print(f"{n} コマ")


if __name__ == "__main__":
    main()
