#!/usr/bin/env python3
"""台本の読み上げ音声を作る: voice.py <台本.json> <出力.wav> --model <Kokoroのフォルダ> [--voice jf_alpha]

声は Kokoro-82M (Apache 2.0)。モデルは Hugging Face の onnx-community/Kokoro-82M-v1.0-ONNX から
onnx/model.onnx, tokenizer.json, voices/<声>.bin を取る。
必要なもの: pip install onnxruntime numpy "misaki[ja]" pyopenjtalk-plus

台本の "narration": [[開始, 終了, 読む文], ...] (元の動画の秒数) と highlight の "say" を読む。
区切りに収まらない文は早口にする。出力の時刻は jp_edit.py の仕上がりに合わせる。
"""
import argparse, json, wave
from pathlib import Path
import numpy as np
import onnxruntime
from misaki import ja

RATE = 24000
SPEED, FASTEST = 1.15, 1.6


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("script", type=Path)
    ap.add_argument("out", type=Path)
    ap.add_argument("--model", type=Path, required=True)
    ap.add_argument("--voice", default="jf_alpha")
    args = ap.parse_args()
    s = json.loads(args.script.read_text(encoding="utf-8"))
    vocab = json.loads((args.model / "tokenizer.json").read_text())["model"]["vocab"]
    styles = np.fromfile(args.model / "voices" / f"{args.voice}.bin", np.float32).reshape(-1, 1, 256)
    session = onnxruntime.InferenceSession(str(args.model / "onnx" / "model.onnx"), providers=["CPUExecutionProvider"])
    sounds = ja.JAG2P()

    def say(text, speed):
        phonemes = sounds(text)
        if isinstance(phonemes, tuple):                   # misaki の版によって形が違う
            phonemes = phonemes[0]
        ids = [vocab[c] for c in phonemes if c in vocab]
        audio = session.run(None, {"input_ids": np.array([[0, *ids, 0]], np.int64), "style": styles[len(ids)],
                                   "speed": np.array([speed], np.float32)})[0].ravel()
        loud = np.where(np.abs(audio) > 0.01)[0]          # 前後の無音を切る
        return audio[max(0, loud[0] - 400): loud[-1] + 1200]

    h = s.get("highlight")
    offset = h["to"] - h["from"] if h else 0
    lines = [(0, offset, h["say"])] if h and h.get("say") else []
    lines += [(a + offset, b + offset, text) for a, b, text in s["narration"]]

    total = max(b for _, b, _ in lines)
    track = np.zeros(int((total + 1) * RATE), np.float32)
    for begin, end, text in lines:
        speed = SPEED
        audio = say(text, speed)
        while len(audio) / RATE > end - begin and speed < FASTEST:
            speed = min(FASTEST, speed * max(1.05, len(audio) / RATE / (end - begin)))
            audio = say(text, speed)
        over = len(audio) / RATE - (end - begin)
        print(f"{begin:6.2f}-{end:6.2f} x{speed:.2f} {len(audio) / RATE:.2f}秒 {'(はみ出し %.2f秒)' % over if over > 0.05 else ''} {text}")
        audio = audio * (0.9 / max(0.05, np.abs(audio).max()))
        at = int(begin * RATE)
        track[at:at + len(audio)] += audio[: len(track) - at]
    with wave.open(str(args.out), "wb") as w:
        w.setnchannels(1)
        w.setsampwidth(2)
        w.setframerate(RATE)
        w.writeframes((np.clip(track, -1, 1) * 32767).astype(np.int16).tobytes())


if __name__ == "__main__":
    main()
