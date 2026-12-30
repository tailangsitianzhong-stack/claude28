#!/usr/bin/env python3
"""日本語版ショートを作る: jp_edit.py <元の動画> <台本.json> <出力.mp4> [--font 太いフォント]

上に固定タイトル、真ん中にゲーム画面と字幕、下に固定テロップ (STYLE.md の形)。
台本の時刻はすべて「元の動画の秒数」。highlight を書くと、その区間が先頭にもう一度流れる。
必要なもの: ffmpeg, Pillow, 太い日本語フォント (apt-get install fonts-noto-cjk-extra)
"""
import argparse, json, subprocess, tempfile
from fractions import Fraction
from pathlib import Path
from PIL import Image, ImageDraw, ImageFilter, ImageFont

W, H = 1080, 1920
TOP, TALL = 420, 1074              # ゲーム画面の位置と高さ
CAPTION_Y = 1281                   # 字幕の中心
TITLE_Y, FOOTER_Y = (155, 287), (1623, 1749)
COLORS = {"white": (255, 255, 255), "red": (240, 16, 16), "green": (64, 245, 32), "yellow": (255, 240, 32)}
POP, POP_FROM = 0.23, 0.68         # 字幕が出るときの拡大: 秒数と最初の大きさ
FLASH = 0.15                       # ハイライトから本編に移るときの白い光 (秒)


def words(font, text, color, size, widest=1000):
    """黒ふち付きの文字。横にはみ出すときは小さくする。"""
    while True:
        f = ImageFont.truetype(font, size)
        edge = max(4, size // 11)
        l, t, r, b = f.getbbox(text, stroke_width=edge)
        if r - l <= widest or size <= 40:
            break
        size -= 4
    im = Image.new("RGBA", (r - l, b - t))
    ImageDraw.Draw(im).text((-l, -t), text, font=f, fill=COLORS[color] + (255,), stroke_width=edge, stroke_fill=(0, 0, 0, 255))
    return im


def put(canvas, im, y):
    canvas.paste(im, ((W - im.width) // 2, round(y - im.height / 2)), im)


def probe(path):
    out = subprocess.check_output(["ffprobe", "-v", "error", "-show_streams", "-show_format", "-of", "json", str(path)])
    info = json.loads(out)
    video = next(s for s in info["streams"] if s["codec_type"] == "video")
    sound = any(s["codec_type"] == "audio" for s in info["streams"])
    return video, sound, float(info["format"]["duration"])


def pictures(path, crop, fit, fps, start, length):
    """元の動画を 1080x1074 のゲーム画面にして、1枚ずつ返す。"""
    cut = f"crop={crop[2]}:{crop[3]}:{crop[0]}:{crop[1]}," if crop else ""
    if fit == "cover":             # 画面いっぱい (はみ出た左右か上下は切れる)
        chain = f"{cut}scale={W}:{TALL}:force_original_aspect_ratio=increase,crop={W}:{TALL}"
    else:                          # 全体を入れて、余白はぼかした同じ画面
        chain = (f"{cut}split[a][b];[a]scale={W}:{TALL}:force_original_aspect_ratio=increase,crop={W}:{TALL},gblur=sigma=40,colorchannelmixer=rr=0.45:gg=0.45:bb=0.45[bg];"
                 f"[b]scale={W}:{TALL}:force_original_aspect_ratio=decrease[fg];[bg][fg]overlay=(W-w)/2:(H-h)/2")
    p = subprocess.Popen(["ffmpeg", "-v", "error", "-ss", str(start), "-t", str(length), "-i", str(path),
                          "-filter_complex", f"{chain},fps={fps},format=rgb24", "-f", "rawvideo", "-"], stdout=subprocess.PIPE)
    size = W * TALL * 3
    while len(data := p.stdout.read(size)) == size:
        yield Image.frombuffer("RGB", (W, TALL), data, "raw", "RGB", 0, 1)
    if p.wait():
        raise SystemExit("ffmpeg が元の動画を読めませんでした")


def sound_args(a, has_sound, parts, total):
    """音: 映像と同じ区切りでつなぎ、bgm と voice があれば重ねる。"""
    inputs, chains, n = [], [], 1
    for i, (start, length) in enumerate(parts):
        if has_sound:
            inputs += ["-ss", str(start), "-t", str(length), "-i", str(a["video"])]
        else:
            inputs += ["-f", "lavfi", "-t", str(length), "-i", "anullsrc=r=48000:cl=stereo"]
        loud = a["script"]["highlight"].get("volume", 1) if len(parts) > 1 and i == 0 else 1   # ハイライトのゲーム音の大きさ
        chains.append(f"[{n}:a]aresample=48000,aformat=channel_layouts=stereo,volume={loud},apad,atrim=0:{length}[p{i}]")
        n += 1
    chains.append("".join(f"[p{i}]" for i in range(len(parts))) + f"concat=n={len(parts)}:v=0:a=1[main]")
    extra = {}
    for key, loud in (("bgm", a["script"].get("bgm_volume", 0.5)), ("voice", 1.0)):
        if a["script"].get(key):
            loop = ["-stream_loop", "-1"] if key == "bgm" else []
            inputs += loop + ["-i", str(a["base"] / a["script"][key])]
            chains.append(f"[{n}:a]aresample=48000,aformat=channel_layouts=stereo,volume={loud},apad,atrim=0:{total}[{key}]")
            extra[key] = f"[{key}]"
            n += 1
    under = "[main]" + extra.get("bgm", "")
    chains.append(f"{under}amix=inputs={1 + ('bgm' in extra)}:duration=first:normalize=0[under]")
    if "voice" in extra:           # 声がある間は、ゲームの音と曲を下げる
        chains.append(f"[voice]loudnorm=I=-16:TP=-2,aresample=48000,asplit[say][key]")
        chains.append("[under][key]sidechaincompress=threshold=0.03:ratio=8:attack=20:release=300[ducked]")
        chains.append("[ducked][say]amix=inputs=2:duration=first:normalize=0[mixed]")
    last = "[mixed]" if "voice" in extra else "[under]"
    chains.append(f"{last}loudnorm=I=-14:TP=-1.5[out]")
    return inputs, ";".join(chains)


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("video", type=Path)
    ap.add_argument("script", type=Path)
    ap.add_argument("out", type=Path)
    ap.add_argument("--font", default="/usr/share/fonts/opentype/noto/NotoSansCJK-Black.ttc")
    ap.add_argument("--voice", type=Path, help="読み上げ音声 (voice.py の出力)")
    args = ap.parse_args()
    s = json.loads(args.script.read_text(encoding="utf-8"))
    if args.voice:
        s["voice"] = str(args.voice.resolve())
    video, has_sound, length = probe(args.video)
    fps = str(min(Fraction(video["r_frame_rate"]), Fraction(60)))
    rate = float(Fraction(fps))

    frame = Image.new("RGB", (W, H))
    for lines, ys, sizes, colors in ((s["title"], TITLE_Y, (112, 96), ("green", "red")),
                                     (s.get("footer", []), FOOTER_Y, (100, 100), ("white", "red"))):
        for text, y, size, color in zip(lines, ys, sizes, colors):
            put(frame, words(args.font, text, color, size), y)

    mark = None                       # 切り抜きで消える投稿者名をゲーム画面の右下に書き直す
    if s.get("mark"):
        f = ImageFont.truetype(args.font, 34)
        l, t, r, b = f.getbbox(s["mark"])
        mark = Image.new("RGBA", (r - l + 3, b - t + 3))
        d = ImageDraw.Draw(mark)
        d.text((3 - l, 3 - t), s["mark"], font=f, fill=(0, 0, 0, 90))
        d.text((-l, -t), s["mark"], font=f, fill=(225, 225, 225, 170))

    # (元の動画の開始秒, 長さ, 字幕[(開始, 終了, 画像)]) を流す順に
    def caption(c):
        start, end, text, color, *size = c
        return start, end, words(args.font, text, color, size[0] if size else 96)

    parts = []
    if h := s.get("highlight"):
        texts = [caption([h["from"], h["to"], h["text"], h.get("color", "yellow"), 110])] if h.get("text") else []
        # highlight の絵だけ別の動画にできる (答えを隠した版など)。音は元の動画のまま
        shown = args.script.parent / h["video"] if h.get("video") else args.video
        skip = h["from"] - h.get("video_starts", 0) if h.get("video") else h["from"]
        parts.append((h["from"], h["to"] - h["from"], texts, shown, skip))
    parts.append((0, length + s.get("tail", 0), [caption(c) for c in s["captions"]], args.video, 0))   # tail: 最後の絵を止めて延ばす秒数

    total = sum(round(p[1] * rate) for p in parts) / rate
    inputs, chains = sound_args({"video": args.video, "script": s, "base": args.script.parent}, has_sound,
                                [(p[0], round(p[1] * rate) / rate) for p in parts], total)
    with tempfile.TemporaryDirectory() as tmp:
        log = open(Path(tmp) / "log", "w+")
        out = subprocess.Popen(["ffmpeg", "-v", "error", "-y", "-f", "rawvideo", "-pix_fmt", "rgb24", "-s", f"{W}x{H}", "-r", fps,
                                "-i", "-", *inputs, "-filter_complex", chains, "-map", "0:v", "-map", "[out]",
                                "-c:v", "libx264", "-preset", "fast", "-crf", "20", "-pix_fmt", "yuv420p",
                                "-c:a", "aac", "-b:a", "192k", "-ar", "48000", "-t", str(total), str(args.out)],
                               stdin=subprocess.PIPE, stderr=log)
        for number, (start, seconds, texts, shown, skip) in enumerate(parts):
            count, got, last = round(seconds * rate), 0, None
            source = pictures(shown, s.get("crop"), s.get("fit", "cover"), fps, skip, seconds)
            while got < count:
                last = next(source, last)        # 端数で足りない分は最後の絵を止める
                if last is None:
                    raise SystemExit(f"{start} 秒からの映像がありません (highlight の時刻を確認)")
                t = start + got / rate
                picture = frame.copy()
                picture.paste(last, (0, TOP))
                if mark:
                    picture.paste(mark, (W - mark.width - 24, TOP + TALL - mark.height - 20), mark)
                for begin, end, im in texts:
                    if begin <= t < end:
                        k = min(1, (t - begin) / POP)
                        size = POP_FROM + (1 - POP_FROM) * (1 - (1 - k) ** 3)
                        put(picture, im.resize((round(im.width * size), round(im.height * size)), Image.BILINEAR), s.get("caption_y", CAPTION_Y))
                if number and got / rate < FLASH and len(parts) > 1:
                    picture = Image.blend(picture, Image.new("RGB", (W, H), "white"), 1 - got / rate / FLASH)
                out.stdin.write(picture.tobytes())
                got += 1
            source.close()
        out.stdin.close()
        if out.wait():
            log.seek(0)
            raise SystemExit("ffmpeg の書き出しに失敗しました:\n" + log.read())
    print(f"{args.out}  {total:.2f}秒  {fps}fps")


if __name__ == "__main__":
    main()
