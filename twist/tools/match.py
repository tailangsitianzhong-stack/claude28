"""match.py <folder> [takes, or all] [folder for quick sheets]: "one against one": what happens in every take. see pitch.py for the measures and doll.py for the channels."""
import os, sys
from pathlib import Path
import numpy as np
from scipy.ndimage import gaussian_filter, gaussian_filter1d, map_coordinates
from doll import PX, Mover, at, keys, rot, smooth
from pitch import BALL, MORE, CYAN, GOLD, RED, SEVEN, WHITE, Take, flight, unit

DARK = len(SEVEN) - 1
TAKES = {}
LAND = gaussian_filter(np.fromfile(os.environ['LAND'], np.int8).reshape(241, 241).astype(float), 1.1)  # f_build writes it: the ground round the pitch


def land(x, z):
    """How high the ground is there."""
    x, z = np.broadcast_arrays(np.asarray(x, float), z)
    return map_coordinates(LAND, [z.ravel() + 120, x.ravel() + 120], order=1).reshape(x.shape)


def take(f):
    TAKES['f_' + f.__name__] = f
    return f


def put(*p):
    return np.stack(np.broadcast_arrays(*[np.asarray(v, float) for v in p]), 1)


def guard(t, way, yaw=((0, 180),), seed=2, crouch=24, **k):
    """Somebody who waits for the ball: low, wide, the arms away from him."""
    m = Mover(t, way, yaw, crouch=crouch, seed=seed, **k)
    for a, v in dict(rao=26, lao=26, re=34, le=34, rlo=9, llo=9, ra=12, la=12).items():
        m.c[a] += v
    return m


@take
def goal():
    """He comes, goes round the ball with his foot, the other one falls for it; goal."""
    k = Take('f_goal', 2.45)
    t, T = k.t, 1.62
    he = Mover(t, [(0, .25, 6.6), (.3, .3, 8.3), (.58, .3, 9.75), (.8, .12, 10.6), (.98, .55, 11.35), (1.2, 1.5, 12.7), (1.45, 1.95, 14.3), (1.62, 1.85, 15.1), (1.85, 1.5, 15.9), (2.45, .9, 17.4)],
               [(0, 0), (.6, 0), (.82, 14), (1.0, -34), (1.25, -18), (1.5, 14), (1.7, 24), (2.45, 10)], seed=1)
    he.act(.56, (0, dict(rl=30, rk=46, rlo=-14, ll=10, lk=30, side=6)), (.09, dict(rl=46, rk=30, rlo=6, side=10, chest=-16)), (.18, dict(rl=26, rk=28, rlo=34, side=14, chest=-20, lk=38, ll=18)),
           (.27, dict(rl=4, rk=22, rlo=30, side=-4, chest=8, lk=44, ll=24)), (.42, {a: None for a in ('rl', 'rk', 'rlo', 'll', 'lk', 'side', 'chest')}))
    he.kick(T, 'r', 1.05)
    he.look((keys(t, (0, .1), (1, .1), (1.3, -.6), (2.45, -1.6)), keys(t, (0, .9), (.9, 1.0), (1.3, .4), (1.66, .5), (1.8, 1.6), (2.45, 1.8)), keys(t, (0, 13.5), (.9, 13.5), (1.3, 16.5), (1.75, 21), (2.45, 21.5))))
    he.parts()
    it = guard(t, [(0, .15, 12.1), (.35, .1, 12.9), (.62, .0, 13.3), (.76, -.35, 13.3), (.95, -1.55, 13.2), (1.15, -2.0, 13.1), (2.45, -2.15, 13.1)], [(0, 180), (.6, 180), (.95, 150), (1.3, 120), (2.45, 110)])
    it.act(.68, (0, dict(roll=-4, llo=20, rlo=16)), (.14, dict(roll=-20, llo=44, rlo=28, ll=20, lk=12, rl=34, rk=70, lao=70, rao=60)), (.3, dict(roll=-44, llo=34, lk=30, ll=46, rl=40, rk=86, lao=84, rao=88, la=-10)),
           (.46, dict(roll=-74, ll=52, lk=60, rl=30, rk=70, lao=70, rao=50, la=-26, le=40)), (.56, dict(roll=-69, ll=46, lk=62, rl=36, rk=64)), (1.0, dict(roll=-66, ll=40, lk=60, rl=30, rk=58, rao=30, lao=64)), (1.9, dict(roll=-58, ll=40, lk=56, rl=24, rk=50, rao=24, lao=60)))
    it.look((keys(t, (0, .3), (.8, -.2), (1.1, 1.4), (1.6, 1.8), (1.95, -1.9), (2.45, -2)), .6, keys(t, (0, 9), (.8, 11.5), (1.1, 12.5), (1.6, 16), (1.95, 22), (2.45, 22))))
    it.parts()
    i = int(T * k.rate)
    f = he.foot('r', 3.4)[i]
    p = flight(t, (0, [.22, BALL, 7.7]), (.26, [.28, BALL, 9.35], 'roll'), (.9, [.34, BALL, 11.2], 'roll'), (1.16, [1.5, BALL, 13.6], 'roll'), (T, [f[0], BALL + .02, f[2] + .12], 'roll'), (T + .24, [-2.45, 2.35, 21.35], 'bolt'), (T + .62, [-2.2, BALL, 21.1], 'fly'), (2.6, [-2.0, BALL, 20.6], 'roll'))
    k.ball(p)
    z = gaussian_filter1d(he.c['z'], 8 * MORE, mode='nearest')
    k.camera((keys(t, (0, -1.25), (.9, -1.35), (1.6, -.3), (2.45, -.3)), keys(t, (0, 1.2), (.9, 1.05), (1.6, 1.15), (2.45, 1.35)), np.minimum(z, 15.2) - keys(t, (0, 4.5), (.95, 4.3), (1.7, 4.9), (2.45, 4.9))),
             (keys(t, (0, .25), (.9, .2), (1.4, 1.0), (1.7, .7), (1.95, .35), (2.45, .1)), keys(t, (0, 1.0), (1.6, 1.15), (1.9, 1.45), (2.45, 1.45)), np.minimum(z, 15.2) + keys(t, (0, 3.5), (1.2, 2.6), (1.7, 4), (2.45, 5))), lens=70, held=1.3, shakes=((T, .5), (T + .24, .8)))
    k.net(20, [(T + .24, -2.45, 2.3, 1.1)])
    k.doll(he, WHITE)
    k.doll(it, SEVEN)
    k.dust(.95, -1.4, 13.2, 14)
    k.dust(1.15, -2.3, 13.1, 26, .5)
    k.dust(T - .1, 1.8, 15.2, 12)
    k.dust(T, f[0], f[2], 10, .15, .15)
    return k


@take
def gaze():
    """He stands beside him and looks at him, and light comes out of his eyes."""
    k = Take('f_gaze', 1.9, seed=4)
    t, T = k.t, .5
    wx, wz, sx, sz = -.52, 11.6, .6, 11.0
    he = Mover(t, [(0, wx, wz)], [(0, 184), (1.9, 184)], seed=5)
    he.act(0, (0, dict(heady=188, headp=2, rao=3, lao=3)), (.26, dict(heady=190, headp=3)), (.4, dict(heady=229, headp=13)), (1.1, dict(heady=231, headp=14)), (1.9, dict(heady=230, headp=13)))
    he.parts()
    it = Mover(t, [(0, sx, sz)], [(0, 182), (1.9, 182)], crouch=30, seed=6)
    it.act(0, (0, dict(headp=34, heady=180, lean=30, ra=18, la=16, re=20, le=18, rao=8, lao=8)), (.75, dict(headp=30, heady=180)), (1.0, dict(headp=18, heady=170)), (1.9, dict(headp=20, heady=169)))
    it.parts()
    k.camera((keys(t, (0, .12), (1.9, .06)), 1.42, keys(t, (0, 7.2), (1.9, 7.6))), (.09, 1.12, 11.4), lens=52, held=.8)
    k.net(20)
    face = np.mean(it.eyes(up=3.6), 0) + put(.05 * np.sin(t * 5), .04 * np.sin(t * 7), 0)
    eyes = np.mean(he.eyes(), 0)
    far = smooth(t, T, T + .07)[:, None]  # it takes a moment until it is there
    k.rays(he, lambda i: (RED, 0 if t[i] < T else min(1, (t[i] - T) / .03) * (1 + .12 * np.sin(t[i] * 90))), eyes + (face - eyes) * np.maximum(far, .03))
    k.doll(he, WHITE)
    k.doll(it, SEVEN)
    return k


@take
def dark():
    """He gets up, and his face gets dark."""
    k = Take('f_dark', 1.5)
    t = k.t
    it = Mover(t, [(0, 0, 14.0), (1.5, 0, 13.9)], [(0, 180), (1.5, 180)], crouch=keys(t, (0, 34), (.15, 32), (.62, 3), (1.5, 0)), seed=8)
    it.act(0, (0, dict(headp=46, lean=36, ra=14, la=12, re=22, le=20, rao=8, lao=8)), (.2, dict(headp=44, lean=33)), (.66, dict(headp=30, lean=8, ra=2, la=2, rao=10, lao=10)), (.92, dict(headp=27, lean=5)), (1.06, dict(headp=-1, lean=2, re=30, le=30)), (1.5, dict(headp=1, lean=3, re=34, le=34, rao=12, lao=12)))
    it.c['heady'][:] = 180 + keys(t, (0, -6), (.9, -3), (1.06, 0), (1.5, 0))
    it.parts()
    k.camera((keys(t, (0, .25), (1.5, .03)), keys(t, (0, 1.0), (.7, 1.45), (1.5, 1.6)), keys(t, (0, 11.6), (.8, 12.1), (1.5, 12.75))), (0, keys(t, (0, 1.05), (.7, 1.55), (1.5, 1.62)), 13.9), lens=keys(t, (0, 56), (1.5, 46)), held=.8)
    k.net(20)
    k.doll(it, SEVEN, np.round(np.clip((t - .5) / .55, 0, 1) * DARK))
    return k


def jumps(t, *ks, lasts=.085):
    """Stands, and is somewhere else at once: (when, x, z)."""
    out = [(0, ks[0][1], ks[0][2])]
    for (a, x, z), (_, x0, z0) in zip(ks[1:], ks):
        out += [(a, x0, z0), (a + lasts * .5, x0 + (x - x0) * .6, z0 + (z - z0) * .6), (a + lasts, x, z)]
    return out + [(t[-1] + .1, ks[-1][1], ks[-1][2])]


@take
def again():
    """Once more; now the other one is wherever he wants to go."""
    k = Take('f_again', 2.3, blur=True)
    t, T = k.t, 1.95
    he = Mover(t, [(0, -.2, 5.2), (.4, -.1, 7.5), (.62, .5, 8.5), (.8, 1.35, 9.1), (.95, 1.5, 9.25), (1.12, .8, 9.5), (1.3, -.6, 10.1), (1.42, -.9, 10.15), (1.56, -.75, 9.9), (1.72, -1.2, 10.9), (1.95, -1.55, 12.3), (2.3, -1.45, 13.2)],
               [(0, 0), (.5, -16), (.78, -44), (.94, -20), (1.08, 46), (1.28, 50), (1.4, 20), (1.5, 120), (1.6, 230), (1.72, 352), (1.95, 372), (2.3, 378)], seed=3)
    he.act(.84, (0, dict(lean=-6, lk=52, ll=36, rk=40, rl=40)), (.1, dict(lean=-4, lk=46, ll=34, rk=46, rl=38)), (.24, dict(lean=None, lk=None, ll=None, rk=None, rl=None)))
    he.act(1.36, (0, dict(lean=-8, rk=50, rl=40)), (.1, dict(lean=2, rk=40, rl=30)), (.22, dict(lean=None, rk=None, rl=None)))
    he.kick(T, 'r', .8, 1.15)
    he.act(T + .06, (0, dict(tilt=0)), (.14, dict(tilt=-16, lao=80, rao=70)), (.32, dict(tilt=-44, lao=96, rao=88, ll=40, lk=30)))
    spots = [(0, .6, 11.2), (.14, -1.9, 11.0), (.3, 1.7, 10.8), (.44, -.6, 10.6), (.66, 1.9, 10.6), (1.06, -1.0, 11.2), (1.5, -.2, 11.0), (1.7, -2.3, 12.9)]
    it = guard(t, jumps(t, *spots), [(0, 180), (2.3, 180)], seed=9, crouch=30)
    x = it.c['x']
    dt = t[1] - t[0]
    rush = gaussian_filter1d(np.gradient(x, dt), .012 / dt, mode='nearest')
    it.c['roll'] += np.clip(rush * .9, -34, 34)
    it.c['lean'] += np.clip(np.abs(rush) * .5, 0, 14)
    it.look((he.c['x'], 1.1, he.c['z']))
    it.act(1.72, (0, dict(roll=0, llo=14)), (.14, dict(roll=-38, llo=40, ll=30, lk=10, rk=90, rl=30, lao=70, rao=70)), (.5, dict(roll=-62, llo=42, ll=34, lk=8, rk=96, rl=34, lao=80, rao=80)))
    for m in (he, it):
        pass
    he.look((it.c['x'] * .4 + he.c['x'] * .6, keys(t, (0, .7), (1.3, .6), (T, .3), (2.3, .9)), he.c['z'] + 2.2))
    he.act(1.42, (0, dict(heady=30)), (.09, dict(heady=150)), (.2, dict(heady=262)), (.3, dict(heady=366)), (.5, dict(heady=372)), (.6, dict(heady=None)))
    he.parts()
    it.parts()
    i = int(T * k.rate)
    f = he.foot('r', 3.2)[i]
    p = flight(t, (0, [-.15, BALL, 6.4]), (.3, [-.05, BALL, 8.2], 'roll'), (.52, [.35, BALL, 9.1], 'roll'), (.78, [1.65, BALL, 10.0], 'roll'), (.95, [1.7, BALL, 10.05], 'roll'), (1.12, [.9, BALL, 10.35], 'roll'), (1.3, [-.7, BALL, 10.95], 'roll'), (1.44, [-.95, BALL, 10.7], 'roll'),
               (1.56, [-1.3, BALL, 10.3], 'roll'), (1.72, [-1.55, BALL, 11.8], 'roll'), (T, [f[0], BALL, f[2] + .15], 'roll'), (T + .6, [-2.6, BALL, 16.6], 'roll'))
    k.ball(p)
    k.camera((keys(t, (0, -2.7), (1.0, -2.9), (2.3, -3.1)), keys(t, (0, 1.25), (2.3, 1.05)), keys(t, (0, 13.9), (1.2, 14.6), (2.3, 15.6))),
             (keys(t, (0, .0), (.8, .5), (1.3, -.2), (2.3, -1.3)), keys(t, (0, 1.0), (2.3, .75)), keys(t, (0, 8.5), (1.2, 9.6), (2.3, 11.5))), lens=64, held=1.5, shakes=((.3, .25), (.66, .3), (1.06, .35), (1.7, .4)))
    k.doll(he, WHITE)
    k.doll(it, SEVEN, DARK)
    for (a, x1, z1), (_, x0, z0) in zip(spots[1:], spots):
        k.dust(a, x0, z0, 14, .2, .12)
        k.dust(a + .1, x1, z1, 16, .25, .1)
        k.dust(a + .05, (x0 + x1) / 2, (z0 + z1) / 2, 5, .5, .03, 'minecraft:poof', .2)
    return k


@take
def keep():
    """It rolls, slower and slower; he flies after it; it touches the post and is in."""
    k = Take('f_keep', 1.75, blur=True)
    t = k.t
    it = Mover(t, [(0, .7, 14.2), (.3, .2, 15.7), (.52, -.3, 16.9), (.85, -1.25, 18.2), (1.1, -1.5, 18.55), (1.75, -1.56, 18.6)], [(0, 24), (.45, 40), (.7, 66), (1.75, 68)], seed=12)
    it.act(.46, (0, dict(tilt=14, lean=20)), (.14, dict(tilt=48, rl=-16, ll=10, rk=30, lk=40, ra=120, la=130, re=20, le=16, lift=5, headp=10)), (.3, dict(tilt=76, rl=-14, ll=-6, rk=22, lk=18, ra=158, la=164, re=8, le=8, lift=6, lean=4)),
           (.46, dict(tilt=86, lift=0, rl=-10, ll=-10, rk=14, lk=30, ra=166, la=168)), (.58, dict(tilt=88, lift=0, rk=34, lk=44)), (.8, dict(tilt=89, rk=10, lk=14, ra=160, la=168, lift=0)), (1.3, dict(tilt=90, rk=6, lk=8, ra=150, la=160, lift=0)))
    it.parts()
    he = Mover(t, [(0, -1.2, 13.0), (.5, -1.1, 13.2), (1.75, -.9, 13.4)], [(0, 4), (1.75, 6)], seed=13)
    he.act(0, (0, dict(tilt=-62, rl=70, ll=54, rk=40, lk=60, lao=40, rao=36, ra=-50, la=-56, lean=20)), (.25, dict(tilt=-50, rl=72, ll=60, rk=66, lk=84, lean=30, ra=-46, la=-50)), (.8, dict(tilt=-34, rl=86, ll=80, rk=100, lk=104, lean=40, ra=-20, la=-24)), (1.28, dict(tilt=-30, ra=-10, la=-14, lean=42)), (1.45, dict(tilt=-30, ra=150, la=154, rao=26, lao=26, lean=14)), (1.75, dict(tilt=-28, ra=160, la=160, rao=34, lao=34, lean=10)))
    he.parts()
    p = flight(t, (0, [-2.15, BALL, 14.6]), (1.02, [-3.18, BALL, 19.55], 'roll'), (1.75, [-2.55, BALL, 21.0], 'roll'))
    k.ball(p)
    k.camera((keys(t, (0, -1.6), (1.75, -2.0)), keys(t, (0, .62), (1.75, .5)), keys(t, (0, 22.9), (1.75, 22.4))), (keys(t, (0, -1.6), (1.0, -2.75), (1.75, -2.6)), keys(t, (0, .75), (1.0, .55), (1.75, .5)), keys(t, (0, 16), (1.75, 18.5))), lens=keys(t, (0, 66), (1.75, 56)), held=1.1, shakes=((.9, .35), (1.02, .4)))
    k.net(20, [(1.62, -2.5, .3, .25)])
    k.doll(he, WHITE)
    k.doll(it, SEVEN, DARK)
    k.dust(.48, -.1, 16.6, 14)
    k.dust(.92, -2.0, 18.6, 30, .5)
    return k


@take
def oni():
    """On the ground. His hand closes; then the face comes up."""
    k = Take('f_oni', 1.35, blur=True)
    t = k.t
    it = Mover(t, [(0, -2.5, 18.4)], [(0, 180)], seed=15)
    tremble = np.sin(t * 95) * keys(t, (0, 0), (.3, .5), (.62, 2.2), (.7, 0), (1.35, .6))
    it.act(0, (0, dict(tilt=62, rl=96, ll=100, rk=98, lk=96, ra=78, la=74, re=26, le=30, rao=14, lao=14, lean=8, headp=78)), (.62, dict(tilt=60, lean=14, re=40, le=42, headp=80)), (.7, dict(tilt=46, lean=-4, headp=-6, re=12, le=14)), (.8, dict(tilt=48, lean=-2, headp=2)), (1.35, dict(tilt=49, headp=3, lean=0)))
    it.c['side'] += tremble
    it.c['heady'][:] = 180 + tremble + keys(t, (0, 8), (.62, 6), (.72, -3), (1.35, 9))
    it.c['tilt'] = np.minimum(it.c['tilt'], 39.9) * 0 + it.c['tilt']
    it.free = True
    it.parts()
    e = np.mean(it.eyes(up=3.5), 0)
    i = int(.95 * k.rate)
    k.camera((keys(t, (0, -2.1), (.62, -2.2), (.74, -2.42), (1.35, -2.46)), keys(t, (0, .5), (.62, .45), (.74, e[i, 1] - .12), (1.35, e[i, 1] - .1)), e[i, 2] - keys(t, (0, 2.3), (.62, 2.1), (.74, 1.35), (1.35, 1.12))),
             (e[i, 0], keys(t, (0, .55), (.62, .55), (.72, e[i, 1]), (1.35, e[i, 1])), e[i, 2]), lens=keys(t, (0, 58), (.62, 54), (.74, 57), (1.35, 52)), roll=keys(t, (0, 0), (.62, 0), (.74, -5), (1.35, -7)), held=.8, shakes=((.68, 1.3),))
    k.net(20)
    k.doll(it, SEVEN, DARK)
    k.mask(it, t >= .66)
    k.dust(.65, -2.5, 18.0, 40, .6, .25)
    return k


@take
def shot():
    """From his own goal. The leg moves once, and the ball is gone."""
    k = Take('f_shot', 1.3, blur=True)
    t, T = k.t, .62
    it = Mover(t, [(0, .15, 15.6)], [(0, 180)], seed=17)
    it.act(0, (0, dict(headp=6, ra=0, la=0, rao=10, lao=10)))
    it.kick(T, 'r', 1.15, 2.6)
    it.parts()
    i = int(T * k.rate)
    f = it.foot('r', 3.4)[i]
    he = guard(t, [(0, .5, 7.0), (T, .5, 7.0), (T + .25, .62, 6.5), (1.3, .66, 6.4)], [(0, 0), (1.3, 0)], seed=18, crouch=20)
    he.look((.15, 1.4, 15.6))
    he.act(T + .02, (0, dict(lean=8, tilt=0, ra=14, la=14, rao=28, lao=28)), (.1, dict(lean=-16, tilt=-9, ra=-40, la=40, rao=60, lao=92, chest=24, side=10, heady=-20)), (.26, dict(lean=-10, tilt=-4, ra=-20, la=16, rao=50, lao=66, chest=12, side=4, heady=-4)), (.66, dict(lean=4, tilt=0, ra=4, la=6, rao=30, lao=34, chest=2, side=0, heady=0)))
    he.parts()
    a, b = np.array([f[0], BALL, f[2] - .15]), np.array([-.15, 1.35, 7.0])
    far = b + (b - a) * 1.6
    p = flight(t, (0, a), (T, a, 'bolt'), (T + .13, far, 'bolt'))
    gone = t < T + .11
    k.ball(p, there=gone)
    k.camera((keys(t, (0, 1.75), (T, 1.7), (1.3, 1.95)), keys(t, (0, 1.75), (1.3, 1.65)), keys(t, (0, 3.5), (T, 3.8), (T + .2, 3.2), (1.3, 3.4))), (keys(t, (0, .2), (1.3, .25)), 1.3, 14), lens=keys(t, (0, 54), (T, 46), (T + .1, 62), (1.3, 56)), held=1, shakes=((T + .01, 2.2),))
    k.net(20)
    for i in range(k.n):  # the air it has torn
        s = t[i] - T
        if 0 <= s < .5:
            w = np.exp(-s * 8)
            tip = p[i] if s < .13 else far
            k.band(i, a, tip, .34 * (1 + s), (255, 235, 220), .55 * w)
            k.band(i, a, tip, .1, (255, 255, 255), .95 * w)
            for j, u in enumerate((.02, .2, .42, .68)):
                born = .09 * u
                if s > born:
                    g = s - born
                    r = (.25 + 5.5 * g ** .6 * (1 - .4 * u))
                    k.ring(i, a + (b - a) * u, b - a, r * .72, r, (255, 255, 255), .6 * np.exp(-g * 11))
            if s < .07:
                k.spot(i, a + [0, .3, -.1], 2.4, (255, 250, 235), .9 * (1 - s / .07))
    k.doll(he, WHITE)
    k.doll(it, SEVEN, DARK)
    k.mask(it)
    for j, z in enumerate((15, 13, 11, 9, 7, 5.5)):
        k.dust(T + .01 * j, .05, z, 22, .35, .22)
        k.dust(T + .01 * j, .05, z, 5, .2, .05, 'minecraft:poof', .3)
    k.order(T, 'particle minecraft:explosion ~0.15 ~0.5 ~15 0.1 0.1 0.1 0 1 force')
    return k


@take
def back():
    """He looks round: the other goal."""
    k = Take('f_back', 1.75)
    t = k.t
    he = Mover(t, [(0, .62, 3.9), (1.75, .6, 3.95)], [(0, 0), (.42, 0), (.75, 62), (1.05, 84), (1.75, 86)], seed=21)
    he.act(0, (0, dict(rao=26, lao=30, ra=-4, la=8, re=30, le=34, lean=-2)), (.4, dict(rao=18, lao=20, lean=2)), (1.0, dict(rao=8, lao=8, lean=2, re=16, le=16)), (1.75, dict(rao=6, lao=6, re=12, le=12)))
    he.act(0, (0, dict(heady=0, headp=2)), (.3, dict(heady=3, headp=3)), (.52, dict(heady=70, headp=8)), (.8, dict(heady=142, headp=4)), (1.0, dict(heady=158, headp=4)), (1.75, dict(heady=160, headp=3)))
    he.parts()
    k.camera((keys(t, (0, .05), (.8, -.1), (1.75, -.15)), keys(t, (0, 1.72), (1.75, 1.85)), keys(t, (0, 6.5), (1.75, 7.1))), (keys(t, (0, .35), (.8, .12), (.95, .1), (1.22, -.06), (1.75, -.08)), keys(t, (0, 1.5), (.95, 1.5), (1.22, 1.72), (1.75, 1.74)), 3.9), lens=keys(t, (0, 52), (.95, 49), (1.22, 27), (1.75, 25)), held=1.1, shakes=((0, .7),))
    k.net(-20, [(0, -.9, 1.8, 1.0)], hole=(-.9, 1.75, 1.15))
    k.doll(he, WHITE)
    k.order(0, '!break -0.9 1.5 -24.5 2.6 0.45 0 0.35 0.2')
    k.order(0, '!break -1 3.4 -20 1.2 0.35 0 0.3 0.3')
    k.order(0, '!bang -0.9 1.2 -23.5 2')
    for s in np.arange(0, 1.7, .1):
        k.order(s, 'particle minecraft:campfire_cosy_smoke ~-0.9 ~1 ~-23 0.5 0.4 0.3 0.02 5 force')
        k.order(s, 'particle minecraft:flame ~-0.9 ~1.8 ~-21.9 0.8 0.8 0.1 0.01 6 force')
    return k


@take
def just():
    """"It's just foot-": something goes past."""
    k = Take('f_just', 1.5, blur=True)
    t, T = k.t, 1.08
    he = Mover(t, [(0, .2, 2.0), (.4, .18, 1.75), (1.0, .2, 1.3), (1.5, .1, 1.2)], [(0, 0), (1.5, 0)], seed=23)
    sh = np.sin(t * 70) * .8
    he.act(0, (0, dict(ra=36, la=38, re=70, le=68, rao=18, lao=16, rat=-20, lat=-20)), (.3, dict(ra=42, la=40, re=62, le=70, rao=24, lao=20)), (.55, dict(ra=34, la=44, re=76, le=60)), (.95, dict(ra=40, la=40, re=66, le=66, rao=26, lao=26)), (T + .05, dict(ra=62, la=66, re=96, le=92, rao=14, lao=14)), (1.5, dict(ra=58, la=60, re=100, le=98, rao=10, lao=10)))
    he.c['side'] += sh
    he.act(0, (0, dict(heady=-6, headp=2)), (.3, dict(heady=7, headp=5)), (.62, dict(heady=-5, headp=1)), (.95, dict(heady=3, headp=3)), (T + .01, dict(heady=3)), (T + .09, dict(heady=-64, headp=-2)), (1.3, dict(heady=-60, headp=2)), (1.5, dict(heady=-52, headp=2)))
    he.parts()
    it = Mover(t, [(0, -14, .1), (T - .06, -14, .1), (T + .14, 14, -.3), (1.5, 14.1, -.3)], [(0, -90), (1.5, -90)], seed=24)
    it.c['lean'] += 26
    it.parts()
    k.camera((keys(t, (0, .28), (1.5, .2)), 1.6, keys(t, (0, 4.5), (1.0, 3.55), (1.5, 3.45))), (.18, keys(t, (0, 1.5), (1.5, 1.55)), 1.6), lens=50, held=1.5, shakes=((T + .03, 2.0),))
    for i in range(k.n):
        s = t[i] - T - .02
        if -.05 < s < .5:
            x = it.c['x'][i]
            w = np.exp(-max(s, 0) * 7)
            for y, c in ((1.62, (255, 190, 20)), (1.05, RED), (.5, (20, 140, 80))):
                k.band(i, np.array([max(x - 16, -14.), y, 0]), np.array([x, y, 0]), .3, c, .5 * w)
    k.doll(he, WHITE)
    there = (t > T - .07) & (t < T + .15)
    k.doll(it, SEVEN, DARK, there=there)
    k.mask(it, there)
    for j, x in enumerate(np.linspace(-9, 9, 9)):
        k.dust(T + .013 * j, x, -.1, 20, .4, .25)
        k.dust(T + .013 * j, x, -.1, 4, .3, .06, 'minecraft:poof', .4)
    return k


def sprint(t, way, yaw=None, seed=30, lean=22):
    """Faster than anybody: bent far forward, the arms behind him."""
    m = Mover(t, way, yaw, seed=seed, arms=1.0)
    m.c['lean'] += lean
    return m


MEAT = dict(cow='beef leather beef', pig='porkchop porkchop', sheep='mutton white_wool mutton', chicken='chicken feather feather', horse='leather beef')
BLOOD = 'minecraft:block{block_state:"minecraft:redstone_block"}'


def herd(k, where, t_of, way):
    """Animals of the game live out there: (x, z, kind); each of them is hit at its moment."""
    for j, (x, z, kind) in enumerate(where):
        k.order(-1, f'!mob {x:.2f} 0 {z:.2f} {k.rng.uniform(-180, 180):.0f} {kind}')
        T = t_of(x, z)
        if T is not None and T < k.n / k.rate - .05:
            vx, vy, vz = way(j, T)
            y = float(land(x, z))
            k.order(T, f'!hit {x:.2f} {y + 1:.2f} {z:.2f} 1.3 {vx:.2f} {vy:.2f} {vz:.2f}')
            k.order(T, f'!meat {x:.2f} {y + .8:.2f} {z:.2f} 5 0.22 {vx * .55:.2f} {vy * .8:.2f} {vz * .55:.2f} {MEAT[kind]}')
            k.dust(T, x, z, 34, .4, .3, BLOOD, y + .9)
            k.dust(T, x, z, 6, .4, .08, 'minecraft:poof', y + .8)


def flock(rng, kind, many, x, z, wide=2.2):
    """They keep together, as they do."""
    return [(x + rng.normal(0, wide), z + rng.normal(0, wide), kind) for _ in range(many)]


def passes(k, it, near=1.5):
    """When does he come by?"""
    def when(x, z):
        d = np.hypot(it.c['x'] - x, it.c['z'] - z)
        return float(k.t[np.argmin(d)]) if d.min() < near else None
    return when


def thrown(k, it, far=1.):
    """Where to does he knock them? With him, and to the side."""
    vx, vz = (np.gradient(it.c[a], k.t[1]) for a in 'xz')
    def way(j, T):
        i = min(int(T * k.rate), k.n - 1)
        d = np.array([vx[i], vz[i]]) / max(1, np.hypot(vx[i], vz[i]))
        s = (.6, -.5, .35, -.7, .15)[j % 5]
        return d[0] * far - d[1] * s, .55 + .1 * (j % 4), d[1] * far + d[0] * s
    return way


def over(it):
    """He runs over the hills."""
    it.c['y'][:] = gaussian_filter1d(land(it.c['x'], it.c['z']), .03 / it.t[1], mode='nearest')
    it.parts()


def storm(k, it, strong=1.):
    """What the air does around him; he himself is too fast to be seen."""
    t, c = k.t, it.c
    v = put(*(np.gradient(c[a], t[1]) for a in 'xyz'))
    for i in range(k.n):
        s = np.linalg.norm(v[i])
        if s < 12:
            continue
        d, p = v[i] / s, np.array([c['x'][i], c['y'][i] + 1.1, c['z'][i]])
        for j in range(5):
            u = ((t[i] * 9 + j / 5) % 1)
            k.ring(i, p + d * (.8 - 3.4 * u), d, .2 + 1.7 * u, .5 + 2.3 * u, (255, 255, 255), .4 * strong * (1 - u) * min(1, u * 6))


def trail(k, it, until, wide=.4):
    """Only the earth he has torn out tells where he was."""
    for a in np.arange(0, until, .0125):
        i = min(int(a * k.rate), k.n - 1)
        k.dust(a, it.c['x'][i], it.c['z'][i], 9, wide, .25, y=it.c['y'][i] + .1)


@take
def run1():
    """Up the hill behind the goal the animals live; something comes through them."""
    k = Take('f_run1', .8, blur=True, seed=1)
    t = k.t
    it = sprint(t, [(0, 5.5, 20), (.1, 5, 30), (.38, 1.2, 57), (.5, .8, 70), (.8, .8, 100)], seed=31)
    over(it)
    r = k.rng
    kinds = 'sheep sheep cow pig sheep cow pig sheep'.split()
    where = [(float(np.interp(z, it.c['z'], it.c['x'])) + r.uniform(-.7, .7), z, kind) for z, kind in zip((35, 38, 41, 44, 46.5, 49, 51.5, 54), kinds)]
    where += flock(r, 'cow', 3, -5, 45, 1.6) + flock(r, 'pig', 2, -3.2, 51, .8) + flock(r, 'chicken', 3, 4.5, 53, .8)
    herd(k, where, passes(k, it, 1.3), thrown(k, it))
    y = float(land(-.3, 60.5))
    k.camera((-.5, y + keys(t, (0, 2.3), (.8, 2.4)), 60.5), (keys(t, (0, 1.3), (.8, 1.2)), y + keys(t, (0, -.6), (.3, -.4), (.8, .5)), 48), lens=64, held=1.3, shakes=((.2, .5), (.28, .9), (.4, 1.8)))
    storm(k, it)
    trail(k, it, .42)
    k.net(20)
    return k


@take
def run2():
    """Behind him, out there, they fly: left, and when he has turned his head, right. There is nobody."""
    k = Take('f_run2', 1.75, blur=True, seed=2)
    t = k.t
    bursts = ((.28, -1), (.82, 1))
    he = Mover(t, [(0, -.1, 12.3), (1.75, .05, 12.0)], [(0, 184), (.45, 186), (.72, 236), (1.02, 232), (1.3, 128), (1.75, 122)], seed=33)
    he.act(0, (0, dict(headp=4, heady=184, ra=6, la=8, re=18, le=16, rao=10, lao=10)), (.4, dict(heady=186)), (.55, dict(heady=284, headp=-2)), (.96, dict(heady=288, headp=-4)), (1.14, dict(heady=70, headp=-2)), (1.75, dict(heady=66, headp=-3)))
    he.act(.42, (0, dict(ra=6, la=8, rao=10, lao=10, re=18, le=16)), (.16, dict(ra=20, la=24, rao=22, lao=24, re=50, le=46)), (.9, dict(ra=24, la=22, rao=20, lao=22, re=60, le=56)))
    he.parts()
    k.camera((keys(t, (0, .1), (1.75, .05)), 1.5, keys(t, (0, 7.6), (1.75, 8.2))), (0, keys(t, (0, 1.75), (1.75, 1.8)), 12), lens=50, held=1., shakes=[(a + .03, 1.) for a, _ in bursts])
    r = k.rng
    for T, side in bursts:
        m = sprint(t, [(0, 3 * side, 24), (T - .03, 3 * side, 24), (T + .13, 11.5 * side, 43), (1.8, 11.5 * side, 43.2)], seed=34)
        over(m)
        where = []
        for u, kind in zip(np.linspace(.15, .95, 6), ('sheep', 'cow', 'sheep', 'pig', 'cow', 'sheep')):
            i = int((T - .03 + .16 * u) * k.rate)
            where.append((m.c['x'][i] + r.uniform(-.6, .6), m.c['z'][i] + r.uniform(-.6, .6), kind))
        herd(k, where, passes(k, m, 1.3), lambda j, T, side=side: ((side * .35, -.3, side * -.2, .25)[j % 4], .95 + .12 * (j % 3), -.25))
        storm(k, m)
        for u in np.linspace(0, 1, 14):
            i = int((T - .03 + .16 * u) * k.rate)
            k.dust(T - .03 + .16 * u, m.c['x'][i], m.c['z'][i], 24, .5, .35, y=m.c['y'][i] + .1)
    k.net(20)
    k.doll(he, WHITE)
    return k


@take
def run3():
    """From above: the goal, and behind it the whole hill; one line after the other through it."""
    k = Take('f_run3', 1.15, blur=True, seed=3)
    t = k.t
    turns = [(0, 5, 24), (.05, 11, 30), (.15, -11, 34), (.25, 12, 39), (.35, -12, 44), (.45, 12, 49), (.55, -13, 54), (.68, 14, 60), (1.15, 60, 90)]
    path = []
    for (a, x0, z0), (b, x1, z1) in zip(turns, turns[1:]):
        path += [(a, x0, z0), (a + (b - a) * .5, (x0 + x1) / 2, (z0 + z1) / 2)]
    path.append(turns[-1])
    it = sprint(t, path, seed=35, lean=26)
    over(it)
    he = Mover(t, [(0, .2, 12.5), (1.15, .15, 12.2)], [(0, 10), (1.15, -6)], seed=36)
    he.act(0, (0, dict(heady=-50, headp=-8, ra=10, la=12, re=30, le=26, rao=14, lao=14)), (.3, dict(heady=-52)), (.42, dict(heady=48)), (.72, dict(heady=50)), (.84, dict(heady=-40)), (1.15, dict(heady=-44)))
    he.parts()
    x, y, z = it.c['x'], it.c['y'], it.c['z']
    r, where = k.rng, []
    kinds = ('sheep', 'cow', 'pig', 'sheep', 'cow', 'sheep', 'pig')
    for j, ((a, x0, z0), (b, x1, z1)) in enumerate(zip(turns[:-1], turns[1:-1])):
        for u in ((.5,) if j == 0 else (.2, .4, .6, .8)):
            i = min(k.n - 1, int((a + (b - a) * u) * k.rate))
            where.append((x[i] + r.uniform(-.6, .6), z[i] + r.uniform(-.6, .6), kinds[(j + (u > .5)) % 7]))
    where += flock(r, 'chicken', 4, -3, 27, 1.2) + flock(r, 'cow', 3, -4, 68, 2)
    herd(k, where, passes(k, it, 1.3), thrown(k, it))
    k.camera((keys(t, (0, 1.5), (1.15, .6)), keys(t, (0, 15.5), (1.15, 16.5)), keys(t, (0, -1), (1.15, 1.5))), (keys(t, (0, .3), (1.15, .2)), keys(t, (0, .3), (1.15, 1.)), 36), lens=56, held=1.2, shakes=[(a, .6) for a, *_ in turns[1:-1]])
    storm(k, it)
    trail(k, it, .7, .5)
    k.net(20)
    k.doll(he, WHITE)
    for a, *_ in turns[1:-1]:
        i = int(a * k.rate)
        k.dust(a, x[i], z[i], 50, .7, .4, y=y[i] + .1)
        k.dust(a, x[i], z[i], 8, .5, .08, 'minecraft:poof', y[i] + .3)
    return k


@take
def flee():
    """He runs, looks over his shoulder, nobody is there."""
    k = Take('f_flee', 1.45)
    t = k.t
    he = Mover(t, [(0, .3, 4.5), (.4, .1, 1.8), (.9, -.2, -2.2), (1.45, 0, -6.6)], [(0, 180), (1.45, 180)], seed=41, arms=1.15)
    he.c['lean'] += 5
    he.act(0, (0, dict(heady=184, headp=8)), (.22, dict(heady=182, headp=6)), (.38, dict(heady=252, headp=3)), (.62, dict(heady=256, headp=4)), (.76, dict(heady=184, headp=6)), (.9, dict(heady=180)), (1.03, dict(heady=108, headp=2)), (1.26, dict(heady=104, headp=3)), (1.45, dict(heady=160, headp=4)))
    he.act(0, (0, dict(chest=0)), (.25, dict(chest=-4)), (.4, dict(chest=-22)), (.62, dict(chest=-22)), (.78, dict(chest=None)))
    he.parts()
    z = gaussian_filter1d(he.c['z'], 10, mode='nearest')
    k.camera((keys(t, (0, -.5), (1.45, -.35)), keys(t, (0, 1.35), (1.45, 1.45)), z - keys(t, (0, 2.9), (1.45, 2.3))), (keys(t, (0, .1), (1.45, -.05)), 1.25, z + .5), lens=62, held=2.6)
    k.net(20)
    k.doll(he, WHITE)
    for s in np.arange(0, 1.4, .25):
        k.dust(s, he.c['x'][int(s * k.rate)], he.c['z'][int(s * k.rate)], 6, .15, .06)
    return k


def scraps(k, where, T, along, many=46, seed=7):
    """What is left of him: white outside, red inside."""
    t, rng = k.t, np.random.default_rng(seed)
    for j in range(many):
        s = rng.uniform(.07, .17, 3)
        whole = rng.random() < .85
        red = int(rng.integers(150, 200)) << 16 | int(rng.integers(20, 42)) << 8 | 34
        white = 0xF4F4F2
        b = [(-s[0], -s[1], -s[2], s[0], s[1], s[2], red, 0)]
        if whole:  # skin on one side or two
            b.append((-s[0] * 1.01, s[1] * .55, -s[2] * 1.01, s[0] * 1.01, s[1] * 1.03, s[2] * 1.01, white, 0))
            if rng.random() < .5:
                b.append((s[0] * .6, -s[1] * 1.01, -s[2] * 1.01, s[0] * 1.03, s[1] * 1.01, s[2] * 1.01, white, 0))
        if rng.random() < .2:  # a bone
            b.append((-.025, -s[1] * 1.9, -.025, .025, s[1] * 1.9, .025, 0xE8E2D0, 0))
        o = np.array(where) + [rng.normal(0, .16), rng.uniform(.15, 1.75), rng.normal(0, .12)]
        v = np.array(along) * rng.uniform(.25, 1.25) + [rng.normal(0, 2.3), rng.uniform(1.2, 6.5), rng.normal(0, 1.9)]
        a = np.maximum(t - T, 0)
        g, low = 17, float(s.min())
        land = (v[1] + np.sqrt(v[1] ** 2 + 2 * g * (o[1] - low))) / g
        f, on = np.minimum(a, land), np.maximum(a - land, 0)
        up = np.sqrt(2 * g * (o[1] - low) + v[1] ** 2) * .28  # hops once
        y = np.where(on > 0, low + np.maximum(0, up * on - g / 2 * on ** 2), o[1] + v[1] * f - g / 2 * f ** 2)
        far = f + .22 * (1 - np.exp(-on * 5))
        p = put(o[0] + v[0] * far, y, o[2] + v[2] * far)
        axis, w = unit(rng.normal(size=3)), rng.uniform(7, 20) * rng.choice([-1, 1])
        m = np.stack([rodr(axis, x) for x in w * (f + .1 * (1 - np.exp(-on * 7)))])
        k.thing(b, p, m, (t >= T).astype(float))


def rodr(axis, a):
    from pitch import rodrigues
    return rodrigues(axis, a)


@take
def meet():
    """And there he is. This time the ball is somebody else."""
    k = Take('f_meet', 2.6, blur=True)
    t, T = k.t, 1.02
    he = Mover(t, [(0, 0, -5.0), (.14, 0, -5.95), (.26, .02, -6.3), (.6, .03, -6.18), (T, .03, -6.02), (2.6, .03, -6.02)], [(0, 180), (2.6, 180)], seed=43)
    he.act(0, (0, dict(headp=6, heady=164)), (.1, dict(headp=4, heady=178)), (.3, dict(headp=-3, heady=180)), (T, dict(headp=-4, heady=180)))
    he.act(.1, (0, dict(lean=6, ra=10, la=10)), (.13, dict(lean=-14, ra=52, la=48, rao=40, lao=42, re=40, le=40, ll=34, lk=24)), (.34, dict(lean=-5, ra=-14, la=-10, rao=22, lao=22, re=26, le=24, ll=6, lk=12)), (T, dict(lean=-9, ra=-20, la=-16, rao=18, lao=20, re=30, le=28)))
    he.c['side'] += np.sin(t * 74) * smooth(t, .3, .5) * 1.1
    he.parts()
    it = Mover(t, [(0, .03, -7.55), (2.6, .03, -7.55)], [(0, 0), (2.6, 0)], seed=44)
    it.act(0, (0, dict(headp=6, heady=0, ra=-2, la=-2, rao=10, lao=10, lean=4)), (.55, dict(headp=7, heady=0)), (.72, dict(headp=5, heady=9)), (T - .12, dict(headp=5, heady=9)), (T + .3, dict(headp=10, heady=4)), (1.75, dict(headp=4, heady=6)), (2.1, dict(headp=3, heady=-14)), (2.6, dict(headp=3, heady=-16)))
    it.kick(T, 'r', 1.2, 1.9)
    it.parts()
    k.camera((keys(t, (0, 1.5), (.3, 1.35), (T, 1.2), (T + .2, 1.3), (2.6, .7)), keys(t, (0, 1.6), (T, 1.72), (2.6, 1.5)), keys(t, (0, -3.0), (.3, -4.1), (T, -4.6), (T + .22, -3.9), (1.7, -4.4), (2.6, -5.5))),
             (keys(t, (0, -.1), (T, -.28), (T + .3, 0), (2.6, .02)), keys(t, (0, 1.3), (T, 1.5), (T + .25, 1.2), (2.6, 1.52)), -7.5), lens=keys(t, (0, 62), (.3, 56), (T, 47), (T + .1, 66), (2.6, 50)), roll=keys(t, (0, 0), (T, -3), (T + .2, 2), (2.6, 4)), held=1.3, shakes=((.14, .5), (T, 2.6)))
    scraps(k, [0, 0, -6.0], T, [.1, 2.4, 5.2], 54)
    for i in range(k.n):
        s = t[i] - T
        if 0 <= s < .4:
            k.ring(i, np.array([0, 1., -6.]), [0, .25, 1], 4.5 * s ** .6, 6.5 * s ** .6, (255, 255, 255), .5 * np.exp(-s * 10))
            if s < .06:
                k.spot(i, np.array([0, .95, -6.1]), 1.7, (255, 245, 235), .9 * (1 - s / .06))
    k.net(-20, hole=(-.9, 1.75, 1.15))
    k.doll(he, WHITE, there=t < T)
    k.doll(it, SEVEN, DARK)
    k.mask(it)
    k.dust(.12, 0, -6.2, 24, .25, .1)
    for y in (.4, 1, 1.5):
        k.dust(T, 0, -5.9, 60, .25, .5, BLOOD, y)
    k.order(T, '!meat 0 1 -5.9 16 0.17 0 0.22 0.16 beef porkchop mutton rotten_flesh bone beef porkchop')
    return k



@take
def shake():
    """It begins as "meet" does, but he only holds out his hand. They shake hands, and it gets dark ("both" goes on)."""
    k = Take('f_shake', 2.7, blur=True)
    t, GIVE, CLASP = k.t, 1.0, 1.52
    he = Mover(t, [(0, 0, -5.0), (.14, 0, -5.95), (.26, .02, -6.3), (.6, .03, -6.18), (1.02, .03, -6.02), (1.3, .03, -6.02), (1.55, .03, -6.12), (3.5, .03, -6.12)], [(0, 180), (1.3, 180), (2.2, 184), (3.5, 184)], seed=43)
    he.act(0, (0, dict(headp=6, heady=164)), (.1, dict(headp=4, heady=178)), (.3, dict(headp=-3, heady=180)), (1.12, dict(headp=-4, heady=180)), (1.26, dict(headp=24, heady=178)), (1.5, dict(headp=22, heady=178)), (1.66, dict(headp=-2, heady=180)), (3.5, dict(headp=-2, heady=180)))
    he.act(.1, (0, dict(lean=6, ra=10, la=10)), (.13, dict(lean=-14, ra=52, la=48, rao=40, lao=42, re=40, le=40, ll=34, lk=24)), (.34, dict(lean=-5, ra=-14, la=-10, rao=22, lao=22, re=26, le=24, ll=6, lk=12)), (.92, dict(lean=-9, ra=-20, la=-16, rao=18, lao=20, re=30, le=28)),
           (1.25, dict(lean=-4, la=-8, lao=14, le=22, ll=4, lk=8)), (1.45, dict(lean=6, la=-4, lao=8, le=16)), (3.4, dict(lean=4, la=-3, lao=7, le=15, ll=3, lk=6)))
    he.c['side'] += np.sin(t * 74) * smooth(t, .3, .5) * (1 - smooth(t, 1.2, 1.5)) * 1.1
    it = Mover(t, [(0, .03, -7.55), (GIVE - .08, .03, -7.55), (GIVE + .1, .03, -7.24), (3.5, .03, -7.22)], [(0, 0), (2.2, -3), (3.5, -3)], seed=44)
    it.act(0, (0, dict(headp=6, heady=0, ra=-2, la=-2, rao=10, lao=10, lean=4)), (.55, dict(headp=7, heady=0)), (.72, dict(headp=5, heady=9)), (GIVE - .1, dict(headp=5, heady=9)), (GIVE + .15, dict(headp=6, heady=2, lean=8)), (3.5, dict(headp=5, heady=0, lean=6)))
    pump = .085 * np.sin(2 * np.pi * 2.3 * (t - CLASP - .06)) * smooth(t, CLASP + .04, CLASP + .16)
    y, z = 1.0 + pump, -6.68
    it.reach('r', put(.03 - .1, y, z + .1), smooth(t, GIVE - .03, GIVE + .12))
    he.reach('r', put(.03 + .1 + .25 * (1 - smooth(t, 1.3, CLASP)), y, z - .1), smooth(t, 1.27, CLASP))
    a = smooth(t, 1.0, 1.78)
    mix = lambda u, v: u * (1 - a) + v * a
    k.camera((mix(keys(t, (0, 1.5), (.3, 1.35), (1.02, 1.2), (1.5, 1.2)), 4.15) + .9 * a * (1 - a), mix(keys(t, (0, 1.6), (1.02, 1.72), (1.5, 1.72)), 1.5), mix(keys(t, (0, -3.0), (.3, -4.1), (1.02, -4.6), (1.5, -4.6)), -6.45)),
             (mix(keys(t, (0, -.1), (1.02, -.28), (1.5, -.28)), 0), mix(keys(t, (0, 1.3), (1.02, 1.5), (1.5, 1.45)), 1.22), mix(-7.5, -6.66)), lens=mix(keys(t, (0, 62), (.3, 56), (1.02, 47), (1.3, 52)), 47.), roll=keys(t, (0, 0), (1.02, -3), (1.5, 0), (3.5, 0)), held=1.3, shakes=((.14, .5),))
    k.net(-20, hole=(-.9, 1.75, 1.15))
    k.doll(he, WHITE)
    k.doll(it, SEVEN, DARK)
    k.mask(it)
    k.dust(.12, 0, -6.2, 24, .25, .1)
    return k


def fine(k, mover, colour, size=1., tilt=0., y=90.):
    """The left hand says that everything is fine: a ring of thumb and first finger, the other three up. y: where it is turned to."""
    w = 1.15
    parts = [((-1.9, 0, -.95, 2.5, 4.2, .95), 0, (0, 0))]  # the palm; then what each is, how it is turned, and about which point
    parts += [((-w / 2, 0, -w / 2, w / 2, long, w / 2), a, (x, 3.7)) for x, long, a in ((-.35, 5.9, 5), (1.0, 5.6, -5), (2.15, 4.6, -17))]
    c, r = np.array([-3.05, 4.3]), 1.75
    for j in range(8):
        a = np.radians(45 * j)
        parts.append(((-w / 2, -.9, -w / 2, w / 2, .9, w / 2), 45 * j, tuple(c + r * np.array([np.cos(a), np.sin(a)]))))
    p, m = mover.out['larm']
    j, s, o = mover.LOW['larm']
    wrist = mover.world(p + at(m, o) + at(m @ rot('x', s * mover.c[j]), [0, -5.6, 0]))
    whole = np.repeat((rot('y', 180 - y) @ rot('z', tilt))[None], k.n, 0)
    for n, (box, turned, (x, y_)) in enumerate(parts):  # bright, as the sign one knows; the fingers a little lighter than the palm, the ring a little darker
        shade = [1., 1.06, .98, 1.06][n] if n < 4 else .9 + .05 * (n % 2)
        own = sum(min(255, round((colour >> b & 255) * shade)) << b for b in (16, 8, 0))
        k.thing([(*(np.array(box) * PX * size), own, 1)], wrist + at(whole, np.array([x, y_, 0]) * PX * size), whole @ rot('z', turned), 1.)


@take
def both():
    """And when it is light again both look at us, with the same face and the same sign. The camera stands still: the edit shakes it."""
    k = Take('f_both', 3.4)
    t = k.t
    he = Mover(t, [(0, .03, -6.2)], [(0, 192), (3.4, 192)], seed=43)
    he.act(0, (0, dict(headp=3, heady=270, lean=3, chest=-4, ll=3, lk=6)))
    it = Mover(t, [(0, .03, -7.4)], [(0, -26), (3.4, -26)], seed=44)
    it.act(0, (0, dict(headp=3, heady=-90, lean=4, chest=14)))
    y, z = 1.0 + .05 * np.sin(2 * np.pi * 2.3 * t) * (1 - smooth(t, .5, 2.6)), -6.63
    up = .02 * np.sin(2 * np.pi * 2 * t) * (1 - smooth(t, .5, 2.8))
    it.reach('r', put(.04, y, z + .09), 1.).reach('l', put(.5, 1.5 + up, -8.03), 1.)
    he.reach('r', put(.25, y, z - .09), 1.).reach('l', put(-.12, 1.47 + up, -6.84), 1.)
    k.camera((5.65, 1.5, -7.06), (0, 1.36, -7.06), lens=49., roll=0., held=0.)
    k.net(-20, hole=(-.9, 1.75, 1.15))
    k.doll(he, WHITE)
    k.mask(he)
    k.doll(it, SEVEN, DARK)
    k.mask(it)
    fine(k, he, 0xFFD433, tilt=-4)
    fine(k, it, 0xFFD433, tilt=-4)
    return k


if __name__ == '__main__':
    what = sys.argv[2].split(',') if len(sys.argv) > 2 and sys.argv[2] != 'all' else list(TAKES)
    def one(name):
        k = TAKES[name]()
        k.write(sys.argv[1])
        if len(sys.argv) > 3:
            Path(sys.argv[3]).mkdir(exist_ok=True)
            k.preview(Path(sys.argv[3]) / (name + '.png'))
    from multiprocessing import Pool
    with Pool(4) as p:
        list(p.imap_unordered(one, what, 1))
