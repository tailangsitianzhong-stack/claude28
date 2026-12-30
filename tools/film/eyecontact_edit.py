"""The edit of Eye Contact: draws what the eyes meet, on the beat.

eyecontact_edit.py <pictures> <out> <only every n-th, or 1> [processes]

The pictures come from Film.java, with lines.txt beside them: where the camera was, where the eyes, and what they looked at.
"""
import json, math, os, sys
from multiprocessing import Pool
import cv2
import numpy as np
from PIL import Image, ImageDraw, ImageFont

FPS = 60
BEAT = 60 / 110
LASTS = 2 * BEAT
DROP = 5 * LASTS
END = 592
FONT = '/usr/share/fonts/opentype/inter/Inter-Bold.otf'
# blue, green, red; each of them has their own
OTHERS = [(255, 230, 60), (90, 255, 120), (60, 205, 255), (245, 245, 245), (60, 150, 255)]
RED = (50, 40, 255)
STEVE = (255, 225, 40)
ENDER = (255, 60, 215)

cv2.setNumThreads(1)


def smooth(a, b, x):
    x = min(max((x - a) / (b - a), 0), 1)
    return x * x * (3 - 2 * x)


class Camera:
    def __init__(self, row, w, h):
        self.eye = np.array(row['eye'])
        y, p, r = (math.radians(row[k]) for k in ('yaw', 'pitch', 'roll'))
        ahead = np.array([-math.sin(y) * math.cos(p), -math.sin(p), math.cos(y) * math.cos(p)])
        right = np.array([-math.cos(y), 0, -math.sin(y)])
        up = np.cross(right, ahead)
        self.axes = np.array([right, up, ahead])
        self.roll = r
        self.f = h / 2 / math.tan(math.radians(row['fov']) / 2)
        self.w, self.h = w, h
        # the game rocks the picture with whoever walks
        far, much = -row['walked'] * math.pi, row['bob']
        self.shift = (math.sin(far) * much * 0.5, -abs(math.cos(far) * much))
        self.tilt = math.radians(math.sin(far) * much * 3)
        self.nod = math.radians(abs(math.cos(far - 0.2) * much) * 5)

    def see(self, points):
        """x, y on the picture, and how far ahead."""
        q = (np.atleast_2d(points) - self.eye) @ self.axes.T
        x, y, z = q[:, 0], q[:, 1], -q[:, 2]
        c, s = math.cos(self.roll), math.sin(self.roll)
        x, y = x * c - y * s, x * s + y * c
        c, s = math.cos(self.nod), math.sin(self.nod)
        y, z = y * c - z * s, y * s + z * c
        c, s = math.cos(self.tilt), math.sin(self.tilt)
        x, y = x * c - y * s + self.shift[0], x * s + y * c + self.shift[1]
        z = np.maximum(-z, 1e-3)
        return np.stack([self.w / 2 + x / z * self.f, self.h / 2 - y / z * self.f, z], 1)


def hidden(eye, points, gazes):
    """Which of the points are behind a head or a body."""
    out = np.zeros(len(points), bool)
    for g in gazes:
        ender = g['who'] == 'e'
        pixel = 1 / 16 if ender else 0.9375 / 16
        y, p = math.radians(g['yaw']), math.radians(g['pitch'])
        ahead = np.array([-math.sin(y) * math.cos(p), -math.sin(p), math.cos(y) * math.cos(p)])
        right = np.array([-math.cos(y), 0, -math.sin(y)])
        head = np.array([right, np.cross(right, ahead), ahead])
        body = np.array([[right[0], 0, right[2]], [0, 1, 0], [-math.sin(y), 0, math.cos(y)]])
        neck, at = np.array(g['neck']), np.array(g['at'])
        high = (neck - at)[1]
        for axes, middle, half in ((head, neck + head[1] * 4 * pixel, np.array([4, 4, 4]) * pixel),
                                   (body, at + np.array([0, high / 2, 0]), np.array([1.2 if ender else 5, 0, 1.2 if ender else 2]) * pixel + np.array([0, high / 2, 0]))):
            a = axes @ (eye - middle)
            d = (points - eye) @ axes.T
            d = np.where(np.abs(d) < 1e-9, 1e-9, d)
            one, two = (-half - a) / d, (half - a) / d
            near, far = np.minimum(one, two).max(1), np.maximum(one, two).min(1)
            out |= (near < far) & (far > 0) & (near < 0.985)
    return out


def ray(layer, camera, a, b, wide, color, gazes, part=(0, 1), many=56):
    """A ray from there to there, thicker where it is closer."""
    u = np.linspace(part[0], part[1], many)[:, None]
    points = np.asarray(a) * (1 - u) + np.asarray(b) * u
    seen = camera.see(points)
    gone = hidden(camera.eye, points, gazes) | (seen[:, 2] < 0.12)
    for i in range(many - 1):
        if gone[i] or gone[i + 1]:
            continue
        thick = wide * camera.f / (0.5 * (seen[i, 2] + seen[i + 1, 2]))
        p, q = seen[i, :2], seen[i + 1, :2]
        if max(abs(p).max(), abs(q).max()) > 20000:
            continue
        cv2.line(layer, tuple(int(v * 16) for v in p), tuple(int(v * 16) for v in q), color, max(1, round(min(thick, 60))), cv2.LINE_AA, 4)


def ring(layer, x, y, r, color, thick, a=0, b=360, turn=0):
    if abs(x) < 9000 and abs(y) < 9000:
        cv2.ellipse(layer, (int(x * 16), int(y * 16)), (int(r * 16), int(r * 16)), turn, a, b, color, max(1, round(thick)), cv2.LINE_AA, 4)


def cross(layer, x, y, r, color, thick, turn=0.0, corners=False, dot=True):
    """What a look aims with."""
    if abs(x) > 9000 or abs(y) > 9000:
        return
    ring(layer, x, y, r, color, thick)
    if dot:
        cv2.circle(layer, (int(x * 16), int(y * 16)), int(r * 3.2), color, -1, cv2.LINE_AA, 4)
    for k in range(4):
        w = turn + k * math.pi / 2
        c, s = math.cos(w), math.sin(w)
        cv2.line(layer, (int((x + c * r * 0.72) * 16), int((y + s * r * 0.72) * 16)), (int((x + c * r * 1.45) * 16), int((y + s * r * 1.45) * 16)), color, max(1, round(thick)), cv2.LINE_AA, 4)
        if corners:
            w += math.pi / 4
            q = np.array([x + math.cos(w) * r * 2.5, y + math.sin(w) * r * 2.5])
            for v in (w + math.pi * 0.75, w - math.pi * 0.75):
                e = q + np.array([math.cos(v), math.sin(v)]) * r * 0.75
                cv2.line(layer, tuple(int(v2 * 16) for v2 in q), tuple(int(v2 * 16) for v2 in e), color, max(1, round(thick)), cv2.LINE_AA, 4)


def shine(picture, layer, unit, strength=1.0):
    """The layer as light: itself, and what it does to the air around."""
    light = layer.astype(np.float32)
    small = cv2.resize(light, None, fx=0.25, fy=0.25, interpolation=cv2.INTER_AREA)
    near = cv2.GaussianBlur(small, (0, 0), unit * 1.1)
    wide = cv2.GaussianBlur(small, (0, 0), unit * 6)
    halo = cv2.resize(near * 1.5 + wide * 1.6, (picture.shape[1], picture.shape[0]), interpolation=cv2.INTER_LINEAR) * strength
    cover = np.clip(light.max(2, keepdims=True) / 255, 0, 1)
    out = picture * (1 - 0.85 * cover) + light
    return out + halo * (1 - 0.25 * np.clip(picture / 255, 0, 1))


def grade(picture, t):
    """First bright and plain; then dark, with cold shadows."""
    x = picture / 255
    late = t >= DROP
    x = np.clip(x, 0, 1)
    x = x + (0.24 if late else 0.17) * (x * x * (3 - 2 * x) - x) * 1.6
    gray = x.mean(2, keepdims=True)
    x = gray + (x - gray) * (1.12 if late else 1.2)
    if late:
        low = 1 - np.clip(gray * 2.2, 0, 1)
        x = x * 1.05 + low * np.array([0.045, 0.006, 0.022], np.float32)
    return x * 255


def shade(w, h, much):
    y, x = np.mgrid[0:h, 0:w].astype(np.float32)
    r = np.hypot((x / w - 0.5) * 1.15, (y / h - 0.5) * 1.05) * 1.45
    return (1 - much * np.clip(r - 0.35, 0, 1) ** 1.6)[..., None]


def lettering(text, size):
    font = ImageFont.truetype(FONT, size)
    edge = round(size * 0.105)
    box = font.getbbox(text, stroke_width=edge)
    im = Image.new('RGBA', (box[2] - box[0] + 8, box[3] - box[1] + 8))
    ImageDraw.Draw(im).text((4 - box[0], 4 - box[1]), text, font=font, fill=(255, 255, 255, 255), stroke_width=edge, stroke_fill=(0, 0, 0, 255))
    return np.array(im)[..., [2, 1, 0, 3]].astype(np.float32)


def lay(picture, patch, x, y, scale=1.0):
    """Its middle there."""
    if abs(scale - 1) > 1e-3:
        patch = cv2.resize(patch, None, fx=scale, fy=scale, interpolation=cv2.INTER_LINEAR)
    h, w = patch.shape[:2]
    x, y = round(x - w / 2), round(y - h / 2)
    x0, y0, x1, y1 = max(x, 0), max(y, 0), min(x + w, picture.shape[1]), min(y + h, picture.shape[0])
    part = patch[y0 - y:y1 - y, x0 - x:x1 - x]
    a = part[..., 3:] / 255
    picture[y0:y1, x0:x1] = picture[y0:y1, x0:x1] * (1 - a) + part[..., :3] * a


def others(picture, rows, n, t, w, h):
    unit = min(w, h) / 1080
    row = rows[n]
    camera = Camera(row, w, h)
    who = min(int(t / LASTS), 4)
    u = t - who * LASTS
    layer = np.zeros((h, w, 3), np.uint8)
    gaze, his = row['gazes']
    color = OTHERS[who]
    # where the look has just been: it leaves a trail when it runs away
    for back in range(7, 0, -1):
        old = rows.get(n - back)
        if old is None or int(old['t'] / LASTS) != who:
            continue
        g = old['gazes'][0]
        moved = math.dist(g['goal'], gaze['goal'])
        if moved > 0.25:
            dim = 0.32 * (1 - back / 8)
            tone = tuple(c * dim for c in (RED if g['caught'] else color))
            for eye in ('left', 'right'):
                ray(layer, camera, g[eye], g['goal'], 0.010, tone, row['gazes'], many=24)
    grow = smooth(0.02, 0.14, u)
    caught = gaze['caught']
    tone = RED if caught and who != 4 else color
    for eye in ('left', 'right'):
        ray(layer, camera, gaze[eye], gaze['goal'], 0.013, tone, row['gazes'], (0, max(grow, 0.02)))
        x, y, z = camera.see([gaze[eye]])[0]
        if not hidden(camera.eye, np.array([gaze[eye]]), row['gazes'])[0]:
            cv2.circle(layer, (int(x * 16), int(y * 16)), int(max(4 * unit, 0.022 * camera.f / z) * 16), (255, 255, 255), -1, cv2.LINE_AA, 4)
    if grow > 0.9:
        x, y, z = camera.see([gaze['goal']])[0]
        size = min(max(0.10 * camera.f / z, 17 * unit), 60 * unit)
        if z > 0.15:
            if caught:
                x += math.sin(n * 2.1) * 3 * unit
                y += math.cos(n * 2.9) * 3 * unit
                size *= 1.25
            cross(layer, x, y, size, tone, 3.2 * unit, t * 1.5, caught)
    return shine(picture, layer, unit * 3.2, 0.62)


def bro(picture, rows, n, t, w, h):
    unit = min(w, h) / 1080
    row = rows[n]
    camera = Camera(row, w, h)
    u = t - DROP
    beat = u % BEAT
    pulse = math.exp(-beat * 6)
    grow = smooth(0.0, 0.16, u)
    outer = np.zeros((h, w, 3), np.uint8)
    core = np.zeros((h, w, 3), np.uint8)
    steve, his = row['gazes']
    shake = 0.004 + 0.006 * pulse
    for k, (g, color, to) in enumerate(((steve, STEVE, his), (his, ENDER, steve))):
        for i, eye in enumerate(('left', 'right')):
            a = np.array(g[eye])
            b = np.array(to['right' if eye == 'left' else 'left'])
            b = b + np.array([0, math.sin(n * 1.7 + i + 2 * k), math.cos(n * 1.3 + i + k)]) * shake
            # each comes as far as the middle, now a little farther and now not quite
            reach = (0, max(grow * (0.5 + 0.05 * math.sin(u * 2 * math.pi / BEAT) * (1 if k == 0 else -1)), 0.02))
            ray(outer, camera, a, b, 0.040 + 0.026 * pulse, tuple(c * 0.80 for c in color), row['gazes'], reach)
            ray(core, camera, a, b, 0.010 + 0.007 * pulse, tuple(c * 0.30 + 178 for c in color), row['gazes'], reach)
            # light that runs along it
            for q in range(2):
                s = (u * 1.9 + q / 2 + i * 0.17 + k * 0.4) % 1 * 0.45
                if grow > 0.99:
                    ray(core, camera, a, b, 0.026, (255, 255, 255), row['gazes'], (s, s + 0.04), 6)
    layer = cv2.max(outer, core)
    # where the looks meet
    if grow > 0.9:
        part = 0.5 + 0.05 * math.sin(u * 2 * math.pi / BEAT)
        middle = (np.array(steve['left']) + steve['right']) / 2 * (1 - part) + (np.array(his['left']) + his['right']) / 2 * part
        x, y, z = camera.see([middle])[0]
        if z > 0.3 and not hidden(camera.eye, middle[None], row['gazes'])[0] and abs(x) < 4000 and abs(y) < 4000:
            r = min((0.13 + 0.17 * pulse) * camera.f / z, 260 * unit)
            cv2.circle(core, (int(x * 16), int(y * 16)), int(r * 0.42 * 16), (255, 240, 255), -1, cv2.LINE_AA, 4)
            layer = cv2.max(layer, core)
            for q in range(8):
                v = q * math.pi / 4 + n * 0.05
                far = r * (1.5 if q % 2 == 0 else 0.8)
                cv2.line(layer, (int(x * 16), int(y * 16)), (int((x + math.cos(v) * far) * 16), int((y + math.sin(v) * far) * 16)), (255, 235, 255), max(1, round(2.4 * unit)), cv2.LINE_AA, 4)
            ring(layer, x, y, r * (0.6 + beat * 5), tuple(c * pulse for c in (255, 210, 255)), 3 * unit)
    out = shine(picture, layer, unit * (3.6 + 1.2 * pulse), 0.5 + 0.28 * pulse)
    # the eyes themselves blaze
    flare = np.zeros((h // 2, w // 2, 3), np.float32)
    marks = np.zeros((h, w, 3), np.uint8)
    for g, color in ((steve, STEVE), (his, ENDER)):
        spots = np.array([g['left'], g['right']])
        gone = hidden(camera.eye, spots, row['gazes'])
        seen = camera.see(spots)
        for (x, y, z), no in zip(seen, gone):
            if no or z < 0.2 or abs(x) > 5000 or abs(y) > 5000:
                continue
            size = 0.030 * camera.f / z * (1 + 0.5 * pulse)
            tone = tuple(c * 0.5 + 127 for c in color)
            cv2.circle(flare, (int(x / 2), int(y / 2)), max(1, int(size / 2)), tone, -1, cv2.LINE_AA)
            cv2.line(flare, (int((x - size * 8) / 2), int(y / 2)), (int((x + size * 8) / 2), int(y / 2)), tuple(c * 0.7 for c in tone), max(1, int(size / 7)), cv2.LINE_AA)
        if grow > 0.99 and not gone.all():
            x, y, z = seen.mean(0)
            if z > 0.3:
                size = min(max(0.21 * camera.f / z, 26 * unit), 150 * unit) * (1 + 0.25 * pulse)
                cross(marks, x, y, size, color, 3 * unit, -t * 1.2, True, False)
    flare = cv2.GaussianBlur(flare, (0, 0), 2.0 * unit) * 1.0 + cv2.GaussianBlur(flare, (0, 0), 9 * unit) * 1.0
    out += cv2.resize(flare, (w, h), interpolation=cv2.INTER_LINEAR)
    return out + marks.astype(np.float32) * 0.8


def whip(picture, t, n):
    """Into every cut and out of it the picture is torn aside."""
    h, w = picture.shape[:2]
    for i in range(1, 5):
        ago = n - i * LASTS * FPS
        if -4 <= ago < 5:
            far = (1 - (abs(ago + 0.5) / 5.5)) ** 1.5
            down = i % 2 == 0
            sign = 1 if i % 4 < 2 else -1
            move = far * 0.16 * (h if down else w) * (sign if ago < 0 else -sign)
            k = max(1, int(far * 0.17 * (h if down else w)))
            shift = np.float32([[1, 0, 0 if down else move], [0, 1, move if down else 0]])
            picture = cv2.warpAffine(picture, shift, (w, h), borderMode=cv2.BORDER_REFLECT)
            picture = cv2.blur(picture, (1, k) if down else (k, 1), borderType=cv2.BORDER_REFLECT)
            picture = cv2.blur(picture, (1, k // 2 + 1) if down else (k // 2 + 1, 1), borderType=cv2.BORDER_REFLECT)
    return picture


def split(picture, much):
    """Red goes one way and blue the other."""
    h, w = picture.shape[:2]
    for c, k in ((0, 1 - much), (2, 1 + much)):
        m = np.float32([[k, 0, w / 2 * (1 - k)], [0, k, h / 2 * (1 - k)]])
        picture[..., c] = cv2.warpAffine(picture[..., c], m, (w, h), borderMode=cv2.BORDER_REFLECT)
    return picture


def hits(t):
    """Red and blue apart, and white: at the drop, and at the two hard beats after it."""
    apart, white = 0, 0
    for when, a, b in ((DROP, 0.030, 1.0), (DROP + 4 * BEAT, 0.016, 0.0), (DROP + 5 * BEAT, 0.024, 0.55), (DROP + 7 * BEAT, 0.012, 0.0)):
        ago = t - when
        if ago >= -0.004:
            apart += a * math.exp(-ago * 11)
            white += b * math.exp(-ago * 13)
    if t < DROP:
        for i in range(5):
            ago = t - (i * LASTS + BEAT)
            apart += 0.010 * math.exp(-ago * 14) if ago >= -0.004 else 0
    return apart, white


STATE = {}


def setup(folder, out):
    rows = {}
    for line in open(folder + '/lines.txt'):
        name, data = line.split(' ', 1)
        rows[int(name[:5])] = json.loads(data)
    if 1 in rows:
        rows[0] = rows[1]
    w, h = Image.open(f'{folder}/{max(rows):05d}.png').size
    size = round(min(w, h) * (0.066 if w > h else 0.074))
    STATE.update(folder=folder, out=out, rows=rows, w=w, h=h, early=shade(w, h, 0.45), late=shade(w, h, 0.85),
                 one=lettering('Other players:', size), two=lettering('bro:', round(size * 1.3)))


def make(n):
    rows, w, h = STATE['rows'], STATE['w'], STATE['h']
    t = n / FPS
    late = t >= DROP - 0.002
    picture = cv2.imread(f"{STATE['folder']}/{max(n, 1):05d}.png").astype(np.float32)
    picture = grade(picture, DROP + 1 if late else 0)
    picture = bro(picture, rows, n, max(t, DROP), w, h) if late else others(picture, rows, n, t, w, h)
    picture = whip(picture, t, n)
    apart, white = hits(t)
    if apart > 0.0006:
        picture = split(picture, apart)
    picture *= STATE['late' if late else 'early']
    unit = min(w, h) / 1080
    if late:
        # the frame of a finder
        a, b, l = 40 * unit, 40 * unit, 46 * unit
        in_ = 1 + 0.35 * math.exp(-(t - DROP) * 9)
        for sx in (-1, 1):
            for sy in (-1, 1):
                x, y = w / 2 + sx * (w / 2 - a) / in_, h / 2 + sy * (h / 2 - b) / in_
                for dx, dy in ((-sx * l, 0), (0, -sy * l)):
                    cv2.line(picture, (round(x), round(y)), (round(x + dx), round(y + dy)), (235, 235, 235), max(1, round(3 * unit)), cv2.LINE_AA)
    picture = picture + (np.array([255, 245, 250], np.float32) - np.minimum(picture, 255)) * min(white, 1) * 0.92
    u = t - DROP if late else t
    pop = 1 + (0.75 if late else 0.35) * math.exp(-u * 16)
    lay(picture, STATE['two' if late else 'one'], w / 2, h * (0.755 if w > h else 0.70), pop)
    cv2.imwrite(f"{STATE['out']}/{n:05d}.png", np.clip(picture + 0.5, 0, 255).astype(np.uint8), [cv2.IMWRITE_PNG_COMPRESSION, 1])


if __name__ == '__main__':
    folder, out, every = sys.argv[1], sys.argv[2], int(sys.argv[3])
    os.makedirs(out, exist_ok=True)
    have = sorted(int(n[:5]) for n in os.listdir(folder) if n.endswith('.png'))
    todo = [n for n in have if n < END and n % every == 0 and (n > 0 or 1 in have)] if every > 1 else [n for n in have if n < END and (n > 0 or 1 in have)]
    with Pool(int(sys.argv[4]) if len(sys.argv) > 4 else 4, setup, (folder, out)) as pool:
        pool.map(make, todo, 4)
    print(len(todo), 'pictures')
