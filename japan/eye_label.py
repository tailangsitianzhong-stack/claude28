"""アイコンタクト動画の英語の文字だけを日本語に置き換える。ほかの画面と音は変えない。

eye_label.py <元の動画> <出力.mp4> [--one 他のプレイヤー:] [--two アイツ:]

必要: ffmpeg, opencv-python-headless, numpy, pillow, fonts-inter, fonts-noto-cjk-extra
元の文字の形は tools/film/eyecontact_edit.py (quirky-cerf ブランチ) と同じ作り方で再現し、
その範囲だけを周りの絵で埋めてから日本語を重ねる。
"""
import argparse, math, subprocess
import cv2
import numpy as np
from PIL import Image, ImageDraw, ImageFont

W, H, FPS = 1080, 1920, 60
DROP = 5 * 2 * 60 / 110          # ここで 2 枚目の文字に切り替わる
MIDDLE = (W / 2, H * 0.70)       # 文字の中心
TOP, BOTTOM = 1180, 1500         # 文字がはみ出さない帯
ENGLISH = '/usr/share/fonts/opentype/inter/Inter-Bold.otf'
JAPANESE = '/usr/share/fonts/opentype/noto/NotoSansCJK-Black.ttc'


def lettering(text, size, path):
    """白い文字に黒いふち。BGRA の float32。"""
    font = ImageFont.truetype(path, size)
    edge = round(size * 0.105)
    box = font.getbbox(text, stroke_width=edge)
    im = Image.new('RGBA', (box[2] - box[0] + 8, box[3] - box[1] + 8))
    ImageDraw.Draw(im).text((4 - box[0], 4 - box[1]), text, font=font, fill=(255, 255, 255, 255),
                            stroke_width=edge, stroke_fill=(0, 0, 0, 255))
    return np.array(im)[..., [2, 1, 0, 3]].astype(np.float32)


def place(patch, scale):
    """帯と同じ大きさの透明な板に、文字を中心合わせで置く。"""
    if abs(scale - 1) > 1e-3:
        patch = cv2.resize(patch, None, fx=scale, fy=scale, interpolation=cv2.INTER_LINEAR)
    h, w = patch.shape[:2]
    x, y = round(MIDDLE[0] - w / 2), round(MIDDLE[1] - h / 2) - TOP
    assert x >= 0 and y >= 0 and x + w <= W and y + h <= BOTTOM - TOP, '文字が帯からはみ出す'
    out = np.zeros((BOTTOM - TOP, W, 4), np.float32)
    out[y:y + h, x:x + w] = patch
    return out


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('video')
    ap.add_argument('out')
    ap.add_argument('--one', default='他のプレイヤー:')
    ap.add_argument('--two', default='アイツ:')
    a = ap.parse_args()

    size = round(W * 0.074)
    old = [lettering('Other players:', size, ENGLISH), lettering('bro:', round(size * 1.3), ENGLISH)]
    new = [lettering(a.one, 92, JAPANESE), lettering(a.two, 120, JAPANESE)]

    read = subprocess.Popen(['ffmpeg', '-v', 'error', '-i', a.video, '-f', 'rawvideo', '-pix_fmt', 'yuv420p', '-'],
                            stdout=subprocess.PIPE)
    write = subprocess.Popen(['ffmpeg', '-v', 'error', '-y', '-f', 'rawvideo', '-pix_fmt', 'yuv420p',
                              '-s', f'{W}x{H}', '-r', str(FPS), '-i', '-', '-i', a.video,
                              '-map', '0:v', '-map', '1:a', '-c:a', 'copy',
                              '-c:v', 'libx264', '-preset', 'slow', '-crf', '15', '-pix_fmt', 'yuv420p',
                              '-color_range', 'tv', '-colorspace', 'bt709', '-color_trc', 'bt709',
                              '-color_primaries', 'bt709', '-movflags', '+faststart', a.out], stdin=subprocess.PIPE)
    cw, ch = W // 2, H // 2
    n = 0
    while True:
        raw = read.stdout.read(W * H * 3 // 2)
        if len(raw) < W * H * 3 // 2:
            break
        frame = np.frombuffer(raw, np.uint8).copy()
        planes = [frame[:W * H].reshape(H, W),
                  frame[W * H:W * H + cw * ch].reshape(ch, cw),
                  frame[W * H + cw * ch:].reshape(ch, cw)]
        band = [planes[0][TOP:BOTTOM], planes[1][TOP // 2:BOTTOM // 2], planes[2][TOP // 2:BOTTOM // 2]]
        small = np.concatenate([band[0].ravel(), band[1].ravel(), band[2].ravel()]).reshape((BOTTOM - TOP) * 3 // 2, W)
        picture = cv2.cvtColor(small, cv2.COLOR_YUV2BGR_I420)

        t = n / FPS
        late = t >= DROP - 0.002
        u = t - DROP if late else t
        pop = 1 + (0.75 if late else 0.35) * math.exp(-u * 16)
        # 英語があった所を消す (圧縮のにじみ分だけ少し広げる)
        mask = (place(old[late], pop)[..., 3] > 8).astype(np.uint8)
        mask = cv2.dilate(mask, cv2.getStructuringElement(cv2.MORPH_ELLIPSE, (9, 9)))
        picture = cv2.inpaint(picture, mask, 6, cv2.INPAINT_TELEA)
        # 日本語を同じ場所に同じ弾み方で置く
        text = place(new[late], pop)
        alpha = text[..., 3:] / 255
        picture = np.clip(picture * (1 - alpha) + text[..., :3] * alpha + 0.5, 0, 255).astype(np.uint8)

        # 触った画素だけを書き戻す
        touched = ((mask > 0) | (alpha[..., 0] > 0)).astype(np.uint8)
        yuv = cv2.cvtColor(picture, cv2.COLOR_BGR2YUV_I420).ravel()
        bh = BOTTOM - TOP
        half = cv2.dilate(touched, np.ones((2, 2), np.uint8))[::2, ::2]
        band[0][touched > 0] = yuv[:W * bh].reshape(bh, W)[touched > 0]
        for k in (1, 2):
            start = W * bh + (k - 1) * cw * bh // 2
            band[k][half > 0] = yuv[start:start + cw * bh // 2].reshape(bh // 2, cw)[half > 0]
        write.stdin.write(frame.tobytes())
        n += 1
    write.stdin.close()
    if read.wait() or write.wait():
        raise SystemExit('ffmpeg が失敗しました')
    print(f'{a.out}  {n}コマ')


if __name__ == '__main__':
    main()
