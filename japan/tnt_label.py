#!/usr/bin/env python3
"""TNT動画の下の英語表示を日本語にする: tnt_label.py <tnt.mp4> <出力.mp4> [--teaser 開始秒 終了秒 出力.mp4]

数字はドット文字をそのまま切り出して使い、"blocks" "km/s" "BURNED UP" だけを置き換える。
出力は 1080x1920 で、縦 420〜1494 が jp_edit.py のゲーム画面になる (台本は crop [0, 420, 1080, 1074])。
--teaser は TNT の個数を「？」にした版 (冒頭のハイライト用)。
"""
import argparse, subprocess
from pathlib import Path
import numpy as np
from PIL import Image, ImageDraw, ImageEnhance, ImageFilter, ImageFont

FPS = 60
SRC_TOP, SRC_BOTTOM = 445, 1264    # 元の絵の「TNTの数 + ゲーム画面」
AREA_TOP, AREA_BOTTOM = 420, 1494
READ = (1308, 1412)                # 元の絵で下の表示がある縦の範囲
LINE_Y = 1303                      # 日本語の表示の中心


def readout(frame):
    """下の表示を読む。(色の名前, 数字の形, 単位) か、読めなければ None。"""
    a = frame[READ[0]:READ[1]].astype(int)
    r, g, b = a[..., 0], a[..., 1], a[..., 2]
    masks = {"white": (r > 225) & (g > 225) & (b > 225),
             "yellow": (r > 215) & (g > 175) & (g < 240) & (b < 140),
             "red": (r > 215) & (g > 55) & (g < 140) & (b < 90)}
    colour = max(masks, key=lambda k: masks[k].sum())
    m = masks[colour]
    if not 0.01 < m.mean() < 0.3:          # 字が無いか、画面全体が光っている
        return None
    if colour == "red":
        return colour, None, "燃え尽きた！"
    columns = np.where(m.sum(0) >= 4)[0]
    if len(columns) == 0:
        return None
    groups = np.split(columns, np.where(np.diff(columns) > 30)[0] + 1)   # 数字と単位の間の空白で分ける
    if len(groups) != 2:
        return None
    number, unit = groups
    rows = np.where(m[:, number[0]:number[-1] + 1].any(1))[0]
    shape = Image.fromarray((m[rows[0]:rows[-1] + 1, number[0]:number[-1] + 1] * 255).astype(np.uint8))
    # "km/s" は "blocks" より狭く、間の斜線で右側の字の形が違う
    speed = unit[-1] - unit[0] < (rows[-1] - rows[0]) * 3.9
    return colour, shape, "km" if speed else "ブロック"


def draw(picture, font, read):
    colour, shape, unit = read
    fill = {"white": (255, 255, 255), "yellow": (255, 214, 40), "red": (255, 92, 40)}[colour]
    f = ImageFont.truetype(font, 78 if shape else 92)
    d = ImageDraw.Draw(picture)
    if shape is None:
        d.text((540, LINE_Y), unit, font=f, fill=fill, anchor="mm", stroke_width=9, stroke_fill=(0, 0, 0))
        return
    shape = shape.resize((round(shape.width * 0.85), round(shape.height * 0.85)), Image.LANCZOS)
    before = "秒速 " if unit == "km" else ""
    after = "km" if unit == "km" else " ブロック"
    widths = [f.getlength(before), shape.width + 18, f.getlength(after)]
    x = 540 - sum(widths) / 2
    if before:
        d.text((x, LINE_Y), before, font=f, fill=fill, anchor="lm", stroke_width=8, stroke_fill=(0, 0, 0))
    x += widths[0]
    edge = Image.new("L", (shape.width + 32, shape.height + 32))
    edge.paste(shape, (16, 16))
    at = (round(x) - 16 + 6, LINE_Y - edge.height // 2)
    picture.paste((0, 0, 0), at, edge.filter(ImageFilter.MaxFilter(17)))
    picture.paste(fill, at, edge)
    d.text((x + widths[1], LINE_Y), after, font=f, fill=fill, anchor="lm", stroke_width=8, stroke_fill=(0, 0, 0))


def compose(frame, font, read, secret):
    source = Image.fromarray(frame.copy())
    picture = source.copy()
    # 下の余白: ゲーム画面をぼかして暗くしたもの (元の余白には英語があるので使わない)
    height = AREA_BOTTOM - (AREA_TOP + SRC_BOTTOM - SRC_TOP)
    low = source.crop((0, SRC_BOTTOM - 260, 1080, SRC_BOTTOM - 10)).resize((90, 21)).filter(ImageFilter.GaussianBlur(2))
    picture.paste(source.crop((0, SRC_TOP, 1080, SRC_BOTTOM)), (0, AREA_TOP))
    picture.paste(ImageEnhance.Brightness(low.resize((1080, height), Image.BICUBIC)).enhance(0.5), (0, AREA_BOTTOM - height))
    if secret:
        d = ImageDraw.Draw(picture)
        d.rounded_rectangle((110, AREA_TOP - 10, 970, AREA_TOP + 172), 20, fill=(18, 18, 18))
        d.text((540, AREA_TOP + 86), "TNT ？個", font=ImageFont.truetype(font, 92), fill=(255, 255, 255), anchor="mm")
    if read:
        draw(picture, font, read)
    return picture


def encoder(out, source=None):
    sound = ["-i", str(source), "-map", "0:v", "-map", "1:a?", "-c:a", "copy"] if source else []
    return subprocess.Popen(["ffmpeg", "-v", "error", "-y", "-f", "rawvideo", "-pix_fmt", "rgb24", "-s", "1080x1920", "-r", str(FPS),
                             "-i", "-", *sound, "-c:v", "libx264", "-preset", "fast", "-crf", "14", "-pix_fmt", "yuv420p", str(out)],
                            stdin=subprocess.PIPE)


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("video", type=Path)
    ap.add_argument("out", type=Path)
    ap.add_argument("--font", default="/usr/share/fonts/opentype/noto/NotoSansCJK-Black.ttc")
    ap.add_argument("--teaser", nargs=3, metavar=("開始秒", "終了秒", "出力.mp4"))
    args = ap.parse_args()
    read_in = subprocess.Popen(["ffmpeg", "-v", "error", "-i", str(args.video), "-vf", f"scale=1080:1920,fps={FPS},format=rgb24",
                                "-f", "rawvideo", "-"], stdout=subprocess.PIPE)
    write = encoder(args.out, args.video)
    teaser, first, last = None, 0, 0
    if args.teaser:
        first, last = (round(float(t) * FPS) for t in args.teaser[:2])
        teaser = encoder(args.teaser[2])
    n, shown, missed = 0, None, []
    while len(data := read_in.stdout.read(1080 * 1920 * 3)) == 1080 * 1920 * 3:
        frame = np.frombuffer(data, np.uint8).reshape(1920, 1080, 3)
        found = readout(frame)
        flash = frame[::8, ::8].mean() > 225
        if found:
            shown = found
        else:
            missed.append(n)
        line = None if flash else shown        # 読めないコマは直前の表示のまま。爆発の白い光の間は出さない
        write.stdin.write(compose(frame, args.font, line, False).tobytes())
        if teaser and first <= n < last:
            teaser.stdin.write(compose(frame, args.font, line, True).tobytes())
        n += 1
    for p in filter(None, (write, teaser)):
        p.stdin.close()
        if p.wait():
            raise SystemExit("ffmpeg の書き出しに失敗しました")
    if read_in.wait():
        raise SystemExit("ffmpeg が元の動画を読めませんでした")
    print(f"{n} コマ、読めず直前の表示を使ったコマ {len(missed)}: {[round(m / FPS, 2) for m in missed][:60]}")


if __name__ == "__main__":
    main()
