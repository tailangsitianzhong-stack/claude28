"""Puts the pictures, the sound and the faint name together.

  doubletake_join.py <folder of pictures> <sound.wav> <out.mp4> <wide> <high> <right> <bottom>

The name ends at right, bottom.
"""
import os
import subprocess
import sys
import tempfile
from PIL import Image, ImageDraw, ImageFilter, ImageFont

pictures, sound, out = sys.argv[1:4]
W, H, right, bottom = map(int, sys.argv[4:8])
font = ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf', 36 if W > H else 40)
box = font.getbbox('@Minefoot')
w, h = box[2] - box[0] + 12, box[3] - box[1] + 12
mark = Image.new('RGBA', (w, h))
ImageDraw.Draw(mark).text((8 - box[0], 8 - box[1]), '@Minefoot', font=font, fill=(0, 0, 0, 110))
mark = mark.filter(ImageFilter.GaussianBlur(1.5))
name = Image.new('RGBA', (w, h))
ImageDraw.Draw(name).text((6 - box[0], 6 - box[1]), '@Minefoot', font=font, fill=(255, 255, 255, 120))
mark.alpha_composite(name)
with tempfile.TemporaryDirectory() as folder:
    mark.save(os.path.join(folder, 'mark.png'))
    # the picture of the clock's 0 is black, the first real one is the next
    subprocess.run(['ffmpeg', '-v', 'error', '-y', '-framerate', '60', '-start_number', '1', '-i', os.path.join(pictures, '%05d.png'), '-i', sound, '-i', os.path.join(folder, 'mark.png'),
                    '-filter_complex', f'[0:v]format=gbrp[c];[c][2:v]overlay=x={right - 18 - w}:y={bottom - 14 - h}:format=gbrp,scale=out_color_matrix=bt709:out_range=tv,format=yuv420p[v];[1:a]atrim=start={1 / 60},asetpts=PTS-STARTPTS,aresample=48000[s]',
                    '-map', '[v]', '-map', '[s]', '-shortest', '-r', '60', '-c:v', 'libx264', '-preset', 'medium', '-crf', '18', '-maxrate', '26M', '-bufsize', '52M',
                    '-colorspace', 'bt709', '-color_primaries', 'bt709', '-color_trc', 'bt709', '-c:a', 'aac', '-b:a', '256k', '-movflags', '+faststart', out], check=True, stdin=subprocess.DEVNULL)
