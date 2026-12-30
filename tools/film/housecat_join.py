"""The cat pulls the creeper apart, and at once it dances: one film out of two.

  housecat_join.py <horror.mp4> <dance.mp4> <out.mp4> <wide> <high> <right> <bottom>

The dance is put in the middle if it is narrower; the faint name ends at right, bottom.
"""
import os
import subprocess
import sys
import tempfile
from PIL import Image, ImageDraw, ImageFilter, ImageFont

FLASH = 0.3  # seconds in which the red goes away again that all of the picture is at the cut
CUT = 408   # pictures of the horror, sixty a second: the two halves have just come apart

horror, dance, out = sys.argv[1:4]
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
    s = CUT / 60
    graph = ';'.join([
        f'[0:v]trim=end_frame={CUT},setpts=PTS-STARTPTS,format=yuv420p,setsar=1[a]',
        f'[1:v]pad={W}:{H}:(ow-iw)/2:(oh-ih)/2:black,format=yuv420p,setsar=1,setpts=PTS-STARTPTS[b]',
        '[a][b]concat=n=2:v=1:a=0,scale=in_color_matrix=bt709:in_range=tv,format=gbrp[c]',
        f'color=c=0xff0000:s={W}x{H}:r=60:d={FLASH},format=gbrap,fade=t=out:st=0:d={FLASH}:alpha=1,setpts=PTS+{s}/TB[r]',
        f'[c][r]overlay=eof_action=pass:format=gbrp[d]',
        f'[d][2:v]overlay=x={right - 18 - w}:y={bottom - 14 - h}:format=gbrp,scale=out_color_matrix=bt709:out_range=tv,format=yuv420p[v]',
        f'[0:a]aresample=48000,atrim=end={s + 0.3},afade=t=out:st={s}:d=0.3[p]',
        f'[1:a]aresample=48000,volume=-4.5dB,adelay={round(s * 1000)}:all=1[q]',
        '[p][q]amix=inputs=2:normalize=0:duration=longest,alimiter=limit=0.89:level=false[s]'])
    subprocess.run(['ffmpeg', '-v', 'error', '-y', '-i', horror, '-i', dance, '-i', os.path.join(folder, 'mark.png'), '-filter_complex', graph, '-map', '[v]', '-map', '[s]',
                    '-r', '60', '-c:v', 'libx264', '-preset', 'medium', '-crf', '18', '-maxrate', '26M', '-bufsize', '52M', '-colorspace', 'bt709', '-color_primaries', 'bt709', '-color_trc', 'bt709',
                    '-c:a', 'aac', '-b:a', '256k', '-movflags', '+faststart', out], check=True, stdin=subprocess.DEVNULL)
