"""The whole edit: the horror with its cuts, all red for a moment, and the cat dances.

  housecat_cuts.py <pictures of the horror> <dance.mp4> <sound.wav> <out.mp4> <wide> <high> <right> <bottom> <text left> <text bottom>

The faint name ends at right, bottom; the word on whom it is not for begins at text left, measured from the dance's own left edge.
"""
import os
import subprocess
import sys
import tempfile
from PIL import Image, ImageDraw, ImageFilter, ImageFont

START = 15    # so many pictures at the beginning are left out, and as much of the sound
CUT = 7.15 - START / 60  # when it is red
DANCES = 7.5  # for so long
FLASH = 0.3   # until the red is gone
DARK = (6.4, 7.25)  # it gets dark, in seconds of the dance

pictures, dance, sound, out = sys.argv[1:5]
W, H, right, bottom, left, low = map(int, sys.argv[5:11])
DEJAVU = '/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf'
SLANTED = '/usr/share/fonts/opentype/inter/InterDisplay-ExtraBoldItalic.otf'


def name():
    font = ImageFont.truetype(DEJAVU, 36 if W > H else 40)
    box = font.getbbox('@Minefoot')
    size = box[2] - box[0] + 12, box[3] - box[1] + 12
    mark, front = Image.new('RGBA', size), Image.new('RGBA', size)
    ImageDraw.Draw(mark).text((8 - box[0], 8 - box[1]), '@Minefoot', font=font, fill=(0, 0, 0, 110))
    mark = mark.filter(ImageFilter.GaussianBlur(1.5))
    ImageDraw.Draw(front).text((6 - box[0], 6 - box[1]), '@Minefoot', font=font, fill=(255, 255, 255, 120))
    mark.alpha_composite(front)
    return mark


def word():
    """White, narrow and slanted with a black edge, and a red minus."""
    k = 3
    font = ImageFont.truetype(SLANTED, 88 * k)
    box = font.getbbox('Creeper', stroke_width=5 * k)
    text = Image.new('RGBA', (box[2] - box[0], box[3] - box[1]))
    ImageDraw.Draw(text).text((-box[0], -box[1]), 'Creeper', font=font, fill=(255, 255, 255, 255), stroke_width=5 * k, stroke_fill=(0, 0, 0, 255))
    text = text.resize((round(text.width / k * 0.8), round(text.height / k)), Image.LANCZOS)
    both = Image.new('RGBA', (text.width + 56, text.height))
    both.alpha_composite(text)
    middle = round((font.getbbox('x')[1] + font.getbbox('x')[3]) / 2 / k - box[1] / k)
    bar = Image.new('RGBA', (50 * k, 25 * k))
    ImageDraw.Draw(bar).rectangle((0, 0, 50 * k - 1, 25 * k - 1), fill=(255, 0, 0, 255), outline=(0, 0, 0, 255), width=5 * k)
    both.alpha_composite(bar.resize((50, 25), Image.LANCZOS), (text.width + 6, middle - 12))
    return both


with tempfile.TemporaryDirectory() as folder:
    mark, label = name(), word()
    mark.save(os.path.join(folder, 'mark.png'))
    label.save(os.path.join(folder, 'label.png'))
    d0, d1 = DARK
    rgb = 'scale=in_color_matrix=bt709:in_range=tv,format=gbrp,setsar=1'
    graph = ';'.join([
        f'[0:v]trim=end_frame={round(CUT * 60)},format=gbrp,setsar=1[a]',
        f'[1:v]trim=end={DANCES},setpts=PTS-STARTPTS,{rgb}[d0]',
        f'[d0][3:v]overlay=x={left}:y={low - label.height}:format=gbrp[d1]',
        f'[d1]fade=t=out:st={d0}:d={d1 - d0},pad={W}:{H}:(ow-iw)/2:(oh-ih)/2:black,setsar=1[b]',
        '[a][b]concat=n=2:v=1:a=0[c]',
        f'color=c=0xff0000:s={W}x{H}:r=60:d={FLASH},format=gbrap,fade=t=out:st=0:d={FLASH}:alpha=1,setpts=PTS+{CUT}/TB[r]',
        '[c][r]overlay=eof_action=pass:format=gbrp[e]',
        f'[e][2:v]overlay=x={right - 18 - mark.width}:y={bottom - 14 - mark.height}:format=gbrp,scale=out_color_matrix=bt709:out_range=tv,format=yuv420p[v]'])
    subprocess.run(['ffmpeg', '-v', 'error', '-y', '-framerate', '60', '-start_number', str(START + 1), '-i', os.path.join(pictures, '%05d.png'), '-i', dance,
                    '-i', os.path.join(folder, 'mark.png'), '-i', os.path.join(folder, 'label.png'), '-ss', str(START / 60), '-i', sound, '-filter_complex', graph, '-map', '[v]', '-map', '4:a',
                    '-r', '60', '-c:v', 'libx264', '-preset', 'medium', '-crf', '18', '-maxrate', '26M', '-bufsize', '52M', '-colorspace', 'bt709', '-color_primaries', 'bt709', '-color_trc', 'bt709',
                    '-c:a', 'aac', '-b:a', '256k', '-t', str(CUT + DANCES), '-movflags', '+faststart', out], check=True, stdin=subprocess.DEVNULL)
