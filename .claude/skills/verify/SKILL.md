---
name: verify
description: 動画や字幕を渡す前、または scripts/ を変更した後に、実際に動かして出来上がりを確認する
---

`ffmpeg` が必要。Python の準備: `python3 -m venv .venv && .venv/bin/pip install -r requirements.txt`

1. `.venv/bin/python scripts/subtitle.py transcribe` と `burn` を実際の素材で実行する。
2. `ffprobe` で、出力の長さが入力と同じで、映像と音声があることを確かめる。
3. 字幕のある時刻のコマを `ffmpeg -ss 秒 -i 出力.mp4 -frames:v 1 frame.png` で取り出し、
   画像を見て、文字化け、はみ出し、画面の大事な部分への重なりがないか確かめる。
4. 字幕の文章を読み、聞き間違いや誤訳の疑いがある箇所を挙げる。
5. 実行した内容と結果を報告する。確認できなかったことは、そう書く。

投稿や公開はしない（docs/SECURITY.md）。
