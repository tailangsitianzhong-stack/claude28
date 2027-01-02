"""Make subtitles from a video's speech, and burn subtitles into a video."""
import argparse
import json
import shutil
import subprocess
import tempfile
from pathlib import Path


def stamp(seconds):
    ms = round(seconds * 1000)
    h, ms = divmod(ms, 3_600_000)
    m, ms = divmod(ms, 60_000)
    s, ms = divmod(ms, 1000)
    return f"{h:02}:{m:02}:{s:02},{ms:03}"


def split_cues(words, max_chars, max_seconds=5.0):
    """Group timed words into short subtitle cues: (start, end, text)."""
    cues, group = [], []
    for word in words:
        if group:
            text = "".join(w.word for w in group + [word]).strip()
            if len(text) > max_chars or word.end - group[0].start > max_seconds:
                cues.append(group)
                group = []
        group.append(word)
        if word.word.strip().endswith((".", "?", "!", "。", "？", "！")):
            cues.append(group)
            group = []
    if group:
        cues.append(group)
    return [(g[0].start, g[-1].end, "".join(w.word for w in g).strip()) for g in cues]


def is_portrait(video):
    """True if the video is taller than wide as displayed (phone rotation included)."""
    info = json.loads(subprocess.run(
        ["ffprobe", "-v", "error", "-select_streams", "v:0", "-show_entries",
         "stream=width,height:stream_side_data=rotation", "-of", "json", video],
        capture_output=True, check=True, text=True,
    ).stdout)["streams"][0]
    width, height = info["width"], info["height"]
    if any(abs(d.get("rotation", 0)) % 180 == 90 for d in info.get("side_data_list", [])):
        width, height = height, width
    return height > width


def transcribe(video, srt, model):
    from faster_whisper import WhisperModel

    segments, info = WhisperModel(model, device="cpu", compute_type="int8").transcribe(
        video, vad_filter=True, word_timestamps=True
    )
    max_chars = 30 if info.language in ("ja", "zh") else 60
    words = [w for segment in segments for w in segment.words]
    blocks = [
        f"{i}\n{stamp(start)} --> {stamp(end)}\n{text}\n"
        for i, (start, end, text) in enumerate(split_cues(words, max_chars), 1)
    ]
    if not blocks:
        raise SystemExit("No speech found; no subtitle file written.")
    Path(srt).write_text("\n".join(blocks), encoding="utf-8")
    print(f"language={info.language} lines={len(blocks)} -> {srt}")


def burn(video, srt, out):
    if Path(out).resolve() == Path(video).resolve():
        raise SystemExit("Output must differ from the input video.")
    # Default sizes suit landscape; portrait needs smaller text, raised above Shorts buttons.
    style = ":force_style='FontSize=9,MarginV=60'" if is_portrait(video) else ""
    # The subtitles filter parses its argument, so pass a plain file name from its folder.
    with tempfile.TemporaryDirectory() as tmp:
        shutil.copy(srt, Path(tmp) / "subs.srt")
        subprocess.run(
            ["ffmpeg", "-v", "error", "-n", "-i", str(Path(video).resolve()),
             "-vf", "subtitles=subs.srt" + style, "-c:a", "copy", str(Path(out).resolve())],
            cwd=tmp, check=True,
        )
    print(f"-> {out}")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    sub = parser.add_subparsers(dest="command", required=True)
    t = sub.add_parser("transcribe")
    t.add_argument("video")
    t.add_argument("srt")
    t.add_argument("--model", default="small")
    b = sub.add_parser("burn")
    b.add_argument("video")
    b.add_argument("srt")
    b.add_argument("out")
    args = parser.parse_args()
    if args.command == "transcribe":
        transcribe(args.video, args.srt, args.model)
    else:
        burn(args.video, args.srt, args.out)
