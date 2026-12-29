#!/usr/bin/env python3
"""ジャンプ動画の左下の英語ラベルを日本語にする: jump_label.py <jump.mp4> <出力.mp4> [--font 太いフォント]

高さの数字は元の動画のドット文字を1コマずつ読み取るので、数字が増える動きはそのまま残る。
出力は 1080x1920 (音はそのまま)。このあと jp_edit.py に渡す。
"""
import argparse, bisect, subprocess
from pathlib import Path
import numpy as np
from PIL import Image, ImageDraw, ImageFont

FPS = 60
BEAT = 60 / 88
# 何拍ずつか、順位、名前 (jump/tools/edit.py の LIST と同じ順)、最後の高さ (jump/README.md)
LIST = [(2, 11, "ハチミツブロック", 0.38), (2, 10, "普通のジャンプ", 1.25), (3, 9, "跳躍力IIのポーション", 2.52), (3, 8, "馬", 5.92),
        (2, 7, "スライム+ピストン", 6.43), (2, 6, "ウィンドチャージ", 8.35), (3, 5, "ウィンドバーストIII", 25.06),
        (3, 4, "激流IIIトライデント", 39.23), (4, 3, "TNT 6個", 62.04), (4, 2, "エリトラ+ロケット花火", 79.43),
        (15, 1, "ウィンドチャージ100個", 4808)]
DIGITS = {c: np.array([[p == "#" for p in row] for row in rows.split()], float) for c, rows in {
    "0": ".###. #...# #..## #.#.# ##..# #...# .###.", "1": "..#.. .##.. ..#.. ..#.. ..#.. ..#.. #####",
    "2": ".###. #...# ....# ..##. .#... #...# #####", "3": ".###. #...# ....# ..##. ....# #...# .###.",
    "4": "...## ..#.# .#..# #...# ##### ....# ....#", "5": "##### #.... ####. ....# ....# #...# .###.",
    "6": "..##. .#... #.... ####. #...# #...# .###.", "7": "##### #...# ....# ...#. ..#.. ..#.. ..#..",
    "8": ".###. #...# #...# .###. #...# #...# .###.", "9": ".###. #...# #...# .#### ....# ...#. .##..",
}.items()}


# 元の絵を 1080x1920 にすると、ゲームの字の1ドットはちょうど 4px。影は右下に1ドット、色は字の 1/4。
DOT = 4


def stencil(text):
    """text をゲームの字で置いたときの、字のドットと影だけのドットの位置 (x, y)。"""
    ink, x = set(), 0
    for c in text:
        if c in ".,":
            ink |= {(x, 6)} | ({(x, 7)} if c == "," else set())
            x += 2
        else:
            ink |= {(x + i, y) for y in range(7) for i in range(5) if DIGITS[c][y, i]}
            x += 6
    shade = {(i + 1, j + 1) for i, j in ink} - ink
    return np.array(sorted(ink)), np.array(sorted(shade)), x


def look(frame, x0, y0, rank):
    """(x0, y0) から始まる数字を読む。(値, 合い具合 0..1) を返す。"""
    color = np.array((141, 243, 247) if rank == 1 else (255, 224, 106))
    a = frame[y0 + 1:y0 + 9 * DOT, x0 + 1:x0 + 32 * DOT].astype(int)
    a = (a[0::DOT, 0::DOT] + a[1::DOT, 0::DOT] + a[0::DOT, 1::DOT] + a[1::DOT, 1::DOT]) // 4    # 各ドットの真ん中
    ink = np.abs(a - color).sum(2) < 120
    shade = np.abs(a - color // 4).sum(2) < 100

    def fit(text):
        on, off, width = stencil(text)
        score = (ink[on[:, 1], on[:, 0]].sum() + shade[off[:, 1], off[:, 0]].sum()) / (len(on) + len(off))
        return score, width

    def one(prefix):
        """prefix の次の1文字として一番合う数字。"""
        start = stencil(prefix)[2]
        scores = {}
        for c in DIGITS:
            on, off, _ = stencil(c)
            empty = np.argwhere(DIGITS[c] == 0)       # 字の枠の中で、字の色であってはいけないドット
            scores[c] = (ink[on[:, 1], on[:, 0] + start].mean() + shade[off[:, 1], off[:, 0] + start].mean()
                         + 1 - ink[empty[:, 0], empty[:, 1] + start].mean()) / 3
        return max(scores, key=scores.get)

    # 長い形から順にためす ("4,808" を "4" と読まないように)
    best = (0.0, None)
    for shape in (("d,ddd", "ddd", "dd", "d") if rank == 1 else ("dd.dd", "d.dd")):
        text = ""
        for c in shape:
            text += one(text) if c == "d" else c
        score, _ = fit(text)
        if score > best[0]:
            best = (score, float(text.replace(",", "")))
        if score > 0.9:
            return float(text.replace(",", "")), score
    return best[1], best[0]


def origin(frames, rank):
    """数字の左上の位置を探す。"""
    found = (0.0, 0, 0)
    for frame in frames:
        for y0 in range(1198, 1214):
            for x0 in range(130, 340):
                score = look(frame, x0, y0, rank)[1]
                if score > found[0]:
                    found = (score, x0, y0)
        if found[0] > 0.93:
            break
    return found


def steady(values, final):
    """高さは減らず最後の値を超えない。それに合う一番長い並びだけを信じ、間はつなぐ。"""
    good = [(i, v) for i, v in enumerate(values) if v is not None and 0 <= v <= final * 1.0005 + 0.011]
    tails, chain, back = [], [], {}
    for k, (_, v) in enumerate(good):
        at = bisect.bisect_right(tails, v)
        back[k] = chain[at - 1] if at else None
        tails[at:at + 1] = [v]
        chain[at:at + 1] = [k]
    keep, k = [], chain[-1] if chain else None
    while k is not None:
        keep.append(good[k])
        k = back[k]
    x, y = zip(*reversed(keep)) if keep else ((0,), (0,))
    return np.interp(np.arange(len(values)), x, y, left=0)


def panel(font, rank, name, height, secret=False):
    im = Image.new("RGBA", (560, 118))
    d = ImageDraw.Draw(im)
    d.rounded_rectangle((0, 0, 559, 117), 14, fill=(18, 18, 18, 255))
    accent = (141, 243, 247) if rank == 1 else (255, 224, 106)
    d.text((88, 59), "？位" if secret else f"{rank}位", font=ImageFont.truetype(font, 66 if rank < 10 else 58), fill=accent if rank == 1 else (255, 255, 255), anchor="mm")
    if secret:
        name = "？？？？？"
    size = 40
    while ImageFont.truetype(font, size).getlength(name) > 370:
        size -= 2
    d.text((176, 34), name, font=ImageFont.truetype(font, size), fill=(255, 255, 255), anchor="lm")
    number = f"{height:,}" if rank == 1 else f"{height:.2f}"
    d.text((176, 85), f"{number}ブロック", font=ImageFont.truetype(font, 46), fill=accent, anchor="lm")
    return im


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("video", type=Path)
    ap.add_argument("out", type=Path)
    ap.add_argument("--font", default="/usr/share/fonts/opentype/noto/NotoSansCJK-Black.ttc")
    ap.add_argument("--teaser", nargs=3, metavar=("開始秒", "終了秒", "出力.mp4"), help="順位と名前を隠した版も一部だけ作る (冒頭のハイライト用)")
    args = ap.parse_args()
    starts = [round(sum(l[0] for l in LIST[:i]) * BEAT * FPS) for i in range(len(LIST))]

    def frames():
        read = subprocess.Popen(["ffmpeg", "-v", "error", "-i", str(args.video), "-vf",
                                 f"scale=1080:1920:flags=lanczos,fps={FPS},format=rgb24", "-f", "rawvideo", "-"], stdout=subprocess.PIPE)
        while len(data := read.stdout.read(1080 * 1920 * 3)) == 1080 * 1920 * 3:
            yield np.frombuffer(data, np.uint8).reshape(1920, 1080, 3)
        if read.wait():
            raise SystemExit("ffmpeg が元の動画を読めませんでした")

    # 1回目: 区切りごとに数字の位置を探して読む。2回目: 整えた数字で描く
    samples = {i: [] for i in range(len(LIST))}
    for n, frame in enumerate(frames()):
        part = max(i for i, s in enumerate(starts) if s <= n)
        if n - starts[part] in (40, 70):
            samples[part].append(frame.copy())
    places = [origin(samples[i], rank) for i, (_, rank, _, _) in enumerate(LIST)]
    del samples

    parts, values = [], [[] for _ in LIST]
    for n, frame in enumerate(frames()):
        part = max(i for i, s in enumerate(starts) if s <= n)
        parts.append(part)
        _, x0, y0 = places[part]
        value, score = look(frame, x0, y0, LIST[part][1])
        values[part].append(value if score > 0.85 else None)
    heights = []
    for (_, rank, name, final), read, place in zip(LIST, values, places):
        smooth = steady(read, final)
        heights += [int(round(v)) if rank == 1 else round(float(v), 2) for v in smooth]
        print(f"{rank:2d}位: 位置の合い具合 {place[0]:.2f}  読めたコマ {sum(v is not None for v in read)}/{len(read)}")

    write = subprocess.Popen(["ffmpeg", "-v", "error", "-y", "-f", "rawvideo", "-pix_fmt", "rgb24", "-s", "1080x1920", "-r", str(FPS),
                              "-i", "-", "-i", str(args.video), "-map", "0:v", "-map", "1:a?", "-c:v", "libx264", "-preset", "fast",
                              "-crf", "14", "-pix_fmt", "yuv420p", "-c:a", "copy", str(args.out)], stdin=subprocess.PIPE)
    teaser, first, last = None, 0, 0
    if args.teaser:
        first, last = (round(float(t) * FPS) for t in args.teaser[:2])
        teaser = subprocess.Popen(["ffmpeg", "-v", "error", "-y", "-f", "rawvideo", "-pix_fmt", "rgb24", "-s", "1080x1920", "-r", str(FPS),
                                   "-i", "-", "-c:v", "libx264", "-preset", "fast", "-crf", "14", "-pix_fmt", "yuv420p", args.teaser[2]],
                                  stdin=subprocess.PIPE)
    for n, (frame, part, height) in enumerate(zip(frames(), parts, heights)):
        _, rank, name, _ = LIST[part]
        picture = Image.fromarray(frame.copy())
        tag = panel(args.font, rank, name, height)
        picture.paste(tag, (8, 1146), tag)
        write.stdin.write(picture.tobytes())
        if teaser and first <= n < last:
            picture = Image.fromarray(frame.copy())
            tag = panel(args.font, rank, name, height, secret=True)
            picture.paste(tag, (8, 1146), tag)
            teaser.stdin.write(picture.tobytes())
    write.stdin.close()
    if teaser:
        teaser.stdin.close()
        if teaser.wait():
            raise SystemExit("ffmpeg の書き出しに失敗しました (teaser)")
    if write.wait():
        raise SystemExit("ffmpeg の書き出しに失敗しました")
    print(f"{len(parts)} コマ")
    at = 0
    for (_, rank, name, final), read in zip(LIST, values):
        top = max(heights[at:at + len(read)])
        at += len(read)
        print(f"{rank:2d}位 {name}: {top:,} (正しい値 {final:,})")


if __name__ == "__main__":
    main()
