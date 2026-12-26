"""Makes the animations "spawn" and "death" of the dungeon bosses, and the rushes and quick cuts of the storm's monsters.

The models and all their other animations come from Blockbench (tools/import_bbmodel.py) and are not touched: what is made here goes to
assets/delversrealm/monster_animations/<name>.json, which the game adds to the model. Every 1/20 s the pose is worked out: a few curves say
where the body goes, feet and hands are kept where they belong by solving for the joints, and pieces that come loose fall and stay on the floor.

Space of the models: pixels, y down, the floor at 24, the front at -z, the right hand at -x.   python3 tools/gen_boss_animations.py
"""
import json
import math
import os
import sys

import numpy as np

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ASSETS = f"{ROOT}/src/main/resources/assets/delversrealm"
FLOOR = 24.0
STEP = 0.05
GONE = np.array([-1.0, -1.0, -1.0])
ZERO = np.zeros(3)


# ------------------------------------------------------------------ mathematics
def rot(r):
    """Turned by these degrees about x, y and z the way the game does it (z * y * x)."""
    x, y, z = np.radians(r)
    cx, sx, cy, sy, cz, sz = math.cos(x), math.sin(x), math.cos(y), math.sin(y), math.cos(z), math.sin(z)
    return np.array([[cz * cy, cz * sy * sx - sz * cx, cz * sy * cx + sz * sx], [sz * cy, sz * sy * sx + cz * cx, sz * sy * cx - cz * sx], [-sy, cy * sx, cy * cx]])


def euler(m, near):
    """The angles of a rotation, of all the ways to write them those closest to {near}."""
    y = math.asin(max(-1.0, min(1.0, -m[2, 0])))
    if abs(m[2, 0]) < 0.99999:
        x, z = math.atan2(m[2, 1], m[2, 2]), math.atan2(m[1, 0], m[0, 0])
    else:
        x, z = math.atan2(-m[1, 2], m[1, 1]), 0.0
    best = None
    for c in ((x, y, z), (x + math.pi, math.pi - y, z + math.pi)):
        c = np.degrees(c)
        c = c - 360.0 * np.round((c - near) / 360.0)
        if best is None or np.abs(c - near).sum() < np.abs(best - near).sum():
            best = c
    return best


def about(axis, degrees):
    axis = np.asarray(axis, float) / np.linalg.norm(axis)
    a = math.radians(degrees)
    k = np.array([[0, -axis[2], axis[1]], [axis[2], 0, -axis[0]], [-axis[1], axis[0], 0]])
    return np.eye(3) + math.sin(a) * k + (1 - math.cos(a)) * k @ k


def between(a, b, s):
    """The rotation partway from a to b, the short way."""
    d = a.T @ b
    angle = math.acos(max(-1.0, min(1.0, (np.trace(d) - 1) / 2)))
    if angle < 1e-6:
        return a
    if angle > math.pi - 1e-4:
        axis = np.array([1.0, 0.0, 0.0]) if d[0, 0] > 0 else np.array([0.0, 1.0, 0.0])
    else:
        axis = np.array([d[2, 1] - d[1, 2], d[0, 2] - d[2, 0], d[1, 0] - d[0, 1]])
    return a @ about(axis, math.degrees(angle) * s)


def smooth(s):
    s = max(0.0, min(1.0, s))
    return s * s * (3 - 2 * s)


EASE = {"smooth": smooth, "in": lambda s: s * s, "out": lambda s: 1 - (1 - s) ** 2, "linear": lambda s: s, "hard": lambda s: s ** 4,
        "back": lambda s: 1 + 2.2 * (s - 1) ** 3 + 1.2 * (s - 1) ** 2}


def curve(t, *keys):
    """A value over time: keys (time, value[, how it gets there])."""
    last = keys[0]
    if t <= last[0]:
        return np.asarray(last[1], float)
    for key in keys[1:]:
        if t <= key[0]:
            s = EASE[key[2] if len(key) > 2 else "smooth"]((t - last[0]) / (key[0] - last[0]))
            return np.asarray(last[1], float) * (1 - s) + np.asarray(key[1], float) * s
        last = key
    return np.asarray(last[1], float)


def noise(t, seed, speed=1.0):
    return sum(math.sin(t * speed * f + seed * p) for f, p in ((7.1, 1.3), (12.7, 2.9), (19.3, 4.1))) / 3.0


def sample(rows, t):
    if t <= rows[0][0]:
        return np.array(rows[0][1:4], float)
    for a, b in zip(rows, rows[1:]):
        if t <= b[0]:
            s = (t - a[0]) / (b[0] - a[0]) if b[0] > a[0] else 1.0
            return np.array(a[1:4], float) * (1 - s) + np.array(b[1:4], float) * s
    return np.array(rows[-1][1:4], float)


# ------------------------------------------------------------------ the model
class Rig:
    def __init__(self, name):
        with open(f"{ASSETS}/monster_models/{name}.json", encoding="utf-8") as f:
            data = json.load(f)
        self.name = name
        self.animations = data["animations"]
        self.parent, self.pivot, self.turn, self.corners, self.order = {}, {}, {}, {}, []

        def walk(part, parent):
            n = part["name"]
            self.order.append(n)
            self.parent[n] = parent
            self.pivot[n] = np.array(part["pivot"], float)
            self.turn[n] = np.array(part["rotation"], float)
            c = [[o[0] + s[0] * i, o[1] + s[1] * j, o[2] + s[2] * k] for cube in part["cubes"] for o, s in [(cube["origin"], cube["size"])]
                 for i in (0, 1) for j in (0, 1) for k in (0, 1)]
            self.corners[n] = np.array(c, float).reshape(-1, 3)
            for child in part["children"]:
                walk(child, n)

        for part in data["parts"]:
            walk(part, None)
        # the parts of an effect hang on it, so it is enough to show and hide the effect itself
        self.effects = [n for n in self.order if n.startswith("fx_") and not n.startswith("fx_glow") and not (self.parent[n] or "").startswith("fx_")]

    def under(self, name):
        """The part and everything on it."""
        out = [name]
        for n in self.order:
            if self.parent[n] in out:
                out.append(n)
        return out

    def played(self, animation, t):
        """The pose of one of the model's own animations."""
        return Pose(self, {bone: {channel: sample(rows, t) for channel, rows in channels.items()} for bone, channels in self.animations[animation]["bones"].items()})


class Pose:
    """How far every part is moved ("position"), turned ("rotation") and scaled ("scale") from its place at rest."""

    def __init__(self, rig, parts=None):
        self.rig = rig
        self.parts = parts or {}

    def copy(self):
        return Pose(self.rig, {n: {c: v.copy() for c, v in p.items()} for n, p in self.parts.items()})

    def get(self, name, channel):
        return self.parts.get(name, {}).get(channel, ZERO)

    def set(self, name, channel, value):
        self.parts.setdefault(name, {})[channel] = np.array(value, float)

    def add(self, name, channel, value):
        self.set(name, channel, self.get(name, channel) + np.asarray(value, float))

    def local(self, name):
        m = np.eye(4)
        m[:3, :3] = rot(self.rig.turn[name] + self.get(name, "rotation")) * (1.0 + self.get(name, "scale"))
        m[:3, 3] = self.rig.pivot[name] + self.get(name, "position")
        return m

    def world(self, name):
        m = np.eye(4)
        while name is not None:
            m = self.local(name) @ m
            name = self.rig.parent[name]
        return m

    def place(self, name, target, near=None):
        """Puts a part at a place in the world, whatever its parent does."""
        parent = self.rig.parent[name]
        local = np.linalg.inv(self.world(parent) if parent else np.eye(4)) @ target
        size = np.linalg.norm(local[:3, 0])
        self.set(name, "position", local[:3, 3] - self.rig.pivot[name])
        turn = self.rig.turn[name]
        self.set(name, "rotation", euler(local[:3, :3] / size, turn + (self.get(name, "rotation") if near is None else near)) - turn)

    def mixed(self, other, share):
        out = Pose(self.rig)
        for name in set(self.parts) | set(other.parts):
            for channel in set(self.parts.get(name, {})) | set(other.parts.get(name, {})):
                a, b = self.get(name, channel), other.get(name, channel)
                if channel == "rotation":
                    turn = self.rig.turn[name]
                    out.set(name, channel, euler(between(rot(turn + a), rot(turn + b), share), turn + b) - turn)
                else:
                    out.set(name, channel, a * (1 - share) + b * share)
        return out

    def solve(self, joints, wanted, start=None, keep=0.02, rounds=12):
        """
        Turns the joints [(part, axes)] until wanted(pose) (a list of differences) is as near to zero as they allow. {keep} is how much
        they would rather stay as they were in {start} (a pose).
        """
        index = [(n, a) for n, axes in joints for a in axes]
        if start is not None:
            for n, _ in joints:
                self.set(n, "rotation", start.get(n, "rotation"))
        first = np.array([self.get(n, "rotation")[a] for n, a in index])

        def put(x):
            for (n, a), v in zip(index, x):
                r = self.get(n, "rotation").copy()
                r[a] = v
                self.set(n, "rotation", r)

        def off(x):
            put(x)
            return np.concatenate([np.ravel(wanted(self)), (x - first) * keep])

        x = first.copy()
        e = off(x)
        damp = 1e-3
        for _ in range(rounds):
            j = np.stack([(off(x + d) - e) / 0.5 for d in np.eye(len(x)) * 0.5], axis=1)
            a = j.T @ j
            step = np.linalg.solve(a + damp * np.diag(np.diag(a) + 1e-6), -j.T @ e)
            step *= min(1.0, 25.0 / max(1e-9, np.abs(step).max()))
            e2 = off(x + step)
            if e2 @ e2 < e @ e:
                x, e, damp = x + step, e2, damp * 0.3
                if np.abs(step).max() < 0.02:
                    break
            else:
                damp *= 10.0
        put(x)
        return self


def matrix(turn, at):
    m = np.eye(4)
    m[:3, :3] = turn
    m[:3, 3] = at
    return m


# ------------------------------------------------------------------ what the bosses have in common
class Actor:
    """A boss while one animation is made: remembers the last pose, so that joints go on from there."""

    def __init__(self, name):
        self.rig = Rig(name)
        self.rest = self.rig.played("idle", 0.0)
        for n in self.rig.effects:
            self.rest.set(n, "scale", GONE)
        self.last = self.rest.copy()
        self.ankles = {side: self.rest.world(f"{side}_foot") for side in ("right", "left") if f"{side}_foot" in self.rig.turn}

    def begin(self):
        return self.rest.copy()

    def body(self, pose, move, turn, legs=True):
        """Moves the body; the hips go with it."""
        before = {side: pose.get(f"{side}_leg", "position").copy() for side in ("right", "left")}
        hip0 = pose.world("body")
        pose.add("body", "position", move)
        pose.add("body", "rotation", turn)
        if legs:
            change = pose.world("body") @ np.linalg.inv(hip0)
            for side in ("right", "left"):
                at = np.append(self.rig.pivot[f"{side}_leg"] + before[side] + [0, FLOOR, 0], 1.0)
                pose.set(f"{side}_leg", "position", before[side] + (change @ at - at)[:3])

    def foot(self, pose, side, shift=ZERO, pitch=0.0, yaw=0.0, lead=None):
        """Bends hip and knee so that the foot stands where it does at rest, shifted by {shift}, its heel raised by {pitch} degrees."""
        leg, shin, foot = f"{side}_leg", f"{side}_shin", f"{side}_foot"
        goal = matrix(rot([pitch, yaw, 0]) @ self.ankles[side][:3, :3], self.ankles[side][:3, 3] + shift)
        start = self.last.copy()
        if start.get(shin, "rotation")[0] < 8.0:  # knees bend one way only
            start.set(shin, "rotation", start.get(shin, "rotation") * [0, 1, 1] + [12.0, 0, 0])
            start.add(leg, "rotation", [-8.0, 0, 0])

        def wanted(p):
            m = p.world(foot)
            knee = p.get(shin, "rotation")[0]
            off = [(m[:3, 3] - goal[:3, 3]), [min(0.0, knee) * 2.0]]
            if lead is not None:
                off.append([(p.world(shin)[:3, 3] - lead)[i] * 0.4 for i in range(3)])
            return np.concatenate(off)

        pose.solve([(leg, (0, 1, 2) if lead is not None else (0, 2)), (shin, (0,))], wanted, start)
        parent = pose.world(shin)[:3, :3]
        turn = self.rig.turn[foot]
        pose.set(foot, "rotation", euler(parent.T @ goal[:3, :3], turn + self.last.get(foot, "rotation")) - turn)
        return float(np.linalg.norm(pose.world(foot)[:3, 3] - goal[:3, 3]))

    def hand(self, pose, side, at, turn=None, heed=6.0, grip=(0, 22, 0)):
        """Brings the hand ({grip} on the forearm) to a place in the world; {turn}: also how the forearm should be turned."""
        fore = f"{side}_forearm"

        def wanted(p):
            m = p.world(fore)
            off = [(m @ [*grip, 1.0])[:3] - at]
            if turn is not None:
                off.append(((m[:3, :3] - turn) * heed).ravel())
            return np.concatenate(off)

        pose.solve([(f"{side}_arm", (0, 1, 2)), (fore, (0, 1, 2))], wanted, self.last, keep=0.03)
        return float(np.linalg.norm((pose.world(fore) @ [*grip, 1.0])[:3] - at))

    def lowest(self, pose, name, only=None):
        """How deep the lowest corner of a part and what is on it lies."""
        return max((self.points(pose, n)[:, 1].max() for n in (only or self.rig.under(name)) if len(self.rig.corners[n])), default=-1e9)

    def points(self, pose, name):
        m = pose.world(name)
        return self.rig.corners[name] @ m[:3, :3].T + m[:3, 3]


class Loose:
    """A piece that comes off at a moment and falls: gravity, tumbling to how it will lie, the floor, a small bounce."""

    def __init__(self, actor, name, start, speed, lies, turning, solid=None, gravity=330.0, bounce=0.25, spin=1.0):
        self.actor, self.name, self.start, self.gravity, self.bounce = actor, name, start, gravity, bounce
        self.speed = np.array(speed, float)
        self.lies, self.turning, self.spin = lies, turning, spin
        self.solid = solid or actor.rig.under(name)
        self.from_ = None
        self.held = {}

    def corners(self, pose):
        """The corners of the piece in its own space, with the pose of what is on it."""
        inverse = np.linalg.inv(pose.world(self.name))
        out = []
        for n in self.solid:
            if len(self.actor.rig.corners[n]):
                p = self.actor.points(pose, n)
                out.append(p @ inverse[:3, :3].T + inverse[:3, 3])
        return np.concatenate(out)

    def step(self, pose, t):
        """Where it is at that time, or None as long as it holds."""
        if t < self.start - 1e-6:
            return None
        if self.from_ is None:
            m = pose.world(self.name)
            self.size = np.linalg.norm(m[:3, 0])
            self.from_ = m[:3, :3] / self.size
            self.held = {n: {c: v.copy() for c, v in pose.parts.get(n, {}).items()} for n in self.solid if n != self.name}
            self.at = m[:3, 3].copy()
            self.v = self.speed.copy()
            self.shape = self.corners(pose)
            self.time = t
            self.down = False
        for n, channels in self.held.items():  # its own joints are stiff from now on
            for c, v in channels.items():
                pose.set(n, c, v)
        dt = (t - self.time) / 8.0
        for i in range(8 if dt > 0 else 0):
            now = self.time + dt * (i + 1)
            s = (now - self.start) / self.turning
            turn = between(self.from_, self.lies, smooth(s))
            self.v[1] += self.gravity * dt
            if self.down:
                self.v[[0, 2]] *= 0.90
            self.at += self.v * dt
            deep = (self.shape @ turn.T)[:, 1].max() + self.at[1] - FLOOR
            if deep > 0:
                self.at[1] -= deep
                self.down = True
                if self.v[1] > 0:
                    self.v[1] = -self.v[1] * self.bounce if self.v[1] > 40 else 0.0
        self.time = t
        return matrix(between(self.from_, self.lies, smooth((t - self.start) / self.turning)), self.at)


def record(actor, length, pose_at, backwards=False):
    """
    Samples pose_at(t) (a Pose) and returns the animation. The game draws straight lines between the angles of the samples, so of all the
    ways to write a rotation the one closest to the sample before is taken ({backwards}: the one after, for a boss that ends as it stands idle).
    """
    rows = {}
    count = round(length / STEP)
    poses = []
    for i in range(count + 1):
        actor.solved = None
        poses.append(pose_at(i * STEP))
        actor.last = actor.solved or poses[-1].copy()
    way = poses[::-1] if backwards else poses
    for before, pose in zip(way, way[1:]):
        for name in pose.parts:
            turn = actor.rig.turn[name]
            pose.set(name, "rotation", euler(rot(turn + pose.get(name, "rotation")), turn + before.get(name, "rotation")) - turn)
    for i in range(count):  # and tell if such a line goes astray
        for name in poses[i].parts:
            if any(min(1 + p.get(n, "scale")) < 0.02 for p in poses[i:i + 2] for n in (name,)):
                continue
            turn = actor.rig.turn[name]
            a, b = turn + poses[i].get(name, "rotation"), turn + poses[i + 1].get(name, "rotation")
            off = between(rot(a), rot(b), 0.5).T @ rot((a + b) / 2)
            angle = math.degrees(math.acos(max(-1.0, min(1.0, (np.trace(off) - 1) / 2))))
            if angle > 12:
                print(f"  {actor.rig.name}: {name} strays by {angle:.0f} degrees at {i * STEP:.2f}")
    for i, pose in enumerate(poses):
        t = i * STEP
        for name, channels in pose.parts.items():
            for channel, value in channels.items():
                rows.setdefault(name, {}).setdefault(channel, []).append([t, *value])
    bones = {}
    for name in actor.rig.order:
        for channel, keys in rows.get(name, {}).items():
            tolerance = {"position": 0.03, "rotation": 0.12, "scale": 0.004}[channel]
            keys = thin(keys, tolerance)
            if len(keys) > 1 or max(abs(v) for v in keys[0][1:]) > tolerance or channel == "scale" and name in actor.rig.effects:
                bones.setdefault(name, {})[channel] = [[round(k[0], 3), *(round(v, 3) + 0.0 for v in k[1:]), "linear"] for k in keys]
    return {"length": length, "loop": False, "bones": bones}


def thin(keys, tolerance):
    """Leaves out keys that lie on the line between their neighbours."""
    k = np.array(keys)

    def go(a, b):
        if b - a < 2:
            return []
        s = ((k[a + 1:b, 0] - k[a, 0]) / (k[b, 0] - k[a, 0]))[:, None]
        off = np.abs(k[a, 1:] * (1 - s) + k[b, 1:] * s - k[a + 1:b, 1:]).max(axis=1)
        i = int(off.argmax())
        if off[i] <= tolerance:
            return []
        m = a + 1 + i
        return go(a, m) + [m] + go(m, b)

    chosen = [0, *go(0, len(k) - 1), len(k) - 1]
    if len(chosen) == 2 and np.abs(k[0, 1:] - k[-1, 1:]).max() <= tolerance:
        chosen = [0]
    return [keys[i] for i in chosen]


def effect(pose, name, at, scale, turn=ZERO):
    """An effect of the model at a place in the world; {scale} 0 hides it."""
    pose.set(name, "position", np.asarray(at, float) - (pose.rig.pivot[name] + [0, FLOOR, 0]))
    pose.set(name, "rotation", turn)
    pose.set(name, "scale", np.broadcast_to(np.asarray(scale, float), 3) - 1.0)


def borrow(pose, other, names):
    """Takes these parts the way they are in another pose."""
    for n in names:
        for channel, value in other.parts.get(n, {}).items():
            pose.set(n, channel, value)


def shift(pose, names, move):
    for n in names:
        pose.add(n, "position", move)


SIDES = ("right", "left")


# ------------------------------------------------------------------ the king of the fortress (mossy ruins)
class King(Actor):
    BODY = ("body", "right_leg", "left_leg")

    def __init__(self):
        super().__init__("ruin_knight_lord")
        sword = np.linalg.inv(self.rest.world("greatsword"))
        self.grips = {side: sword @ self.rest.world(f"{side}_forearm") for side in SIDES}

    def hold(self, pose, heed=6.0):
        """Both hands on the hilt."""
        sword = pose.world("greatsword")
        for side in SIDES:
            goal = sword @ self.grips[side]
            self.hand(pose, side, (goal @ [0, 22, 0, 1])[:3], goal[:3, :3], heed)

    def kneel(self, pose, down, lean, sway=0.0):
        """{down}: 0 upright, 1 on the right knee."""
        self.body(pose, [0, 16.5 * down, 5.0 * down], [lean, 0, sway])
        self.foot(pose, "right", [0, -4.0 * down, 15.0 * down], 62.0 * down)
        self.foot(pose, "left", [1.0 * down, 0, -9.0 * down])
        pose.add("tabard_front", "rotation", [-lean - 22.0 * down, 0, 0])
        pose.add("cape_upper", "rotation", [-lean * 0.5 + 8.0 * down, 0, 0])
        pose.add("cape_lower", "rotation", [34.0 * down, 0, 0])

    def spawn(self):
        stand, slam = 3.0, 2.2
        magic = ("fx_cracks", *(f"fx_rock_{i}" for i in range(6)))
        land = 0.75

        def at(t):
            pose = self.begin()
            if t > stand:
                pose = self.rig.played("slam", t - stand)
            else:
                down = curve(t, (2.15, 1), (2.9, 0))
                self.kneel(pose, down, curve(t, (0.9, 16), (2.1, 16), (2.6, 9), (stand, 0)))
                pose.set("head", "rotation", curve(t, (0.0, (30, 0, 0)), (2.2, (30, 0, 0)), (2.75, (-9, 0, 0)), (stand, (0, 0, 0))))
                shift(pose, self.BODY, [0, curve(t, (0.95, 88), (2.0, 0, "out")), 0])
                fallen = curve(t, (0.3, -190), (land, 0, "in"), (land + 0.08, -3, "out"), (land + 0.18, 0, "in"))
                pose.add("greatsword", "position", [0, fallen, 0])
                pose.add("greatsword", "rotation", [math.exp(-7 * max(0, t - land)) * 7 * math.sin(42 * max(0, t - land)), 0, 0] if t >= land else ZERO)
                pose.set("greatsword", "scale", GONE * (1 - min(1.0, max(0.0, (t - 0.3) / 0.1))))
                if t >= 0.4:
                    self.hold(pose, 6.0 * smooth((t - 1.6) / 0.4) + 0.2)
                borrow(pose, self.rig.played("slam", t - land + 0.98) if t >= land else self.rest, magic)
                pose = pose.mixed(self.rig.played("slam", 0.0), smooth((t - stand + 0.2) / 0.2))
            ring = curve(t, (0.05, 0), (0.5, 6, "out"), (2.6, 6), (3.1, 0, "in"))
            effect(pose, "fx_aura", [0, FLOOR, 0], ring, [0, -60 * t, 0])
            beams = curve(t, (land, 0), (land + 0.25, 1, "out"), (2.3, 1), (2.75, 0, "in"))
            effect(pose, "fx_beams", [0, FLOOR, 0], [6 * beams, 8 * beams ** 2, 6 * beams], [0, 35 * t, 0])
            return pose

        out = record(self, stand + slam, at, backwards=True)
        out["glow"] = [[0, 0.5], [0.75, 1.0], [1.0, 0.9], [1.6, 0.3], [2.2, 0.12], [2.45, 0.9], [2.55, 0.35], [2.8, 1.0]]
        return out

    def death(self):
        breaks, end = 2.6, 5.4
        lying = {  # when, how fast, how it lies, how long it turns
            "body": (2.95, (6, 0, 26), rot([-87, 14, 0]), 0.62),
            "head": (2.62, (-34, -40, -34), rot([96, 40, 24]), 0.75),
            "right_pauldron": (2.74, (-46, -34, 6), rot([10, 20, -105]), 0.6),
            "left_pauldron": (2.80, (44, -30, 10), rot([-14, -30, 112]), 0.6),
            "right_arm": (2.84, (-30, -6, -8), rot([-20, 50, 84]), 0.55),
            "left_arm": (2.90, (32, -6, -6), rot([-24, -40, -86]), 0.55),
            "right_leg": (3.04, (-22, 0, 6), rot([-20, 30, 88]), 0.5),
            "left_leg": (3.00, (24, 0, -4), rot([-60, -20, -80]), 0.5),
        }
        loose = [Loose(self, n, s, v, lie, d, solid=self.solid(n, lying)) for n, (s, v, lie, d) in sorted(lying.items(), key=lambda e: self.rig.order.index(e[0]))]

        def at(t):
            pose = self.begin()
            down = curve(t, (0.45, 0), (1.05, 1, "in"))
            jolt = math.exp(-6 * max(0, t - 1.05)) * math.sin(22 * max(0, t - 1.05))
            lean = curve(t, (0, 0), (0.25, -13, "out"), (0.55, -8), (1.1, 20, "in"), (1.8, 12), (2.4, 24), (breaks, 26)) + 4 * jolt
            self.kneel(pose, down, lean, curve(t, (0, 0), (0.25, 5, "out"), (0.8, -4), (1.2, 0)))
            pose.set("head", "rotation", curve(t, (0, (0, 0, 0)), (0.2, (-24, 14, 0), "out"), (1.1, (26, 0, 0)), (1.75, (-14, -6, 0)), (2.0, (-14, -6, 0)), (2.45, (38, 0, 4), "in")))
            pose.add("greatsword", "rotation", [curve(t, (0.4, 0), (1.05, -5), (1.2, -3), (breaks, -6), (3.3, -3)), 0, curve(t, (0.6, 0), (1.1, 3), (breaks, 3))])
            self.hold(pose, 4.0)
            self.solved = pose.copy()
            for piece in loose:
                where = piece.step(pose, t)
                if where is not None:
                    pose.place(piece.name, where, self.rig.turn[piece.name] + self.last.get(piece.name, "rotation"))
            limp = smooth((t - breaks - 0.3) / 0.5)
            for n, r in (("cape_upper", (-4, 0, 0)), ("cape_lower", (-3, 0, 0)), ("tabard_front", (3, 0, 0))):  # flat on the ground
                pose.set(n, "rotation", pose.get(n, "rotation") * (1 - limp) + np.array(r) * limp)
            if t > 4.2:
                gone = pose.copy()
                deep = 34 * smooth((t - 4.2) / 0.9) ** 1.5
                for piece in loose:
                    m = gone.world(piece.name)
                    m[1, 3] += deep
                    pose.place(piece.name, m, self.rig.turn[piece.name] + pose.get(piece.name, "rotation"))
                pose.add("greatsword", "position", [0, 105 * smooth((t - 4.45) / (end - 4.45)) ** 1.6, 0])
            ring = curve(t, (4.0, 0), (4.35, 5, "out"), (5.0, 5), (end, 0))
            effect(pose, "fx_aura", [0, FLOOR, 0], ring, [0, 60 * t, 0])
            return pose

        out = record(self, end, at)
        out["glow"] = [[0, 1.0], [0.12, 0.1], [0.3, 1.0], [0.9, 0.5], [1.05, 0.1], [1.2, 0.8], [1.8, 1.0], [2.05, 0.6], [2.15, 0.9], [2.45, 0.0]]
        return out

    def solid(self, name, lying):
        """What of a piece rests on the floor: itself and what is on it, but no cloth and nothing that comes off by itself."""
        out = []

        def walk(n):
            out.append(n)
            for c in self.rig.order:
                if self.rig.parent[c] == n and c not in lying and not c.startswith(("cape", "tabard", "cloth", "fx_", "flame", "ember", "heart")):
                    walk(c)

        walk(name)
        return out


# ------------------------------------------------------------------ the crystal colossus (crystal mausoleum)
class Colossus(King):
    HEART = -10.0

    def __init__(self):
        Actor.__init__(self, "mausoleum_crystal_golem")

    def crystals(self, pose, plan):
        for name, (x, z, size, yaw) in plan.items():
            effect(pose, name, [x, FLOOR, z], size, [0, yaw, 0])

    def spawn(self):
        whole, roar = 2.7, 2.4
        pieces = {  # when it is in its place, from which direction it comes and how high it hovers
            "body": (1.55, 200, -6), "chest": (1.72, 330, -22), "head": (2.4, 270, -40), "right_arm": (2.05, 150, -34), "axe": (2.25, 100, -12),
            "left_arm": (1.95, 20, -34), "right_leg": (1.25, 240, 6), "left_leg": (1.38, 60, 6)}
        order = [n for n in self.rig.order if n in pieces]

        def at(t):
            if t > whole:
                pose = self.rig.played("summon", t - whole)
            else:
                pose = self.begin()
                thud = sum(math.exp(-9 * (t - j)) * math.sin(min(math.pi, 16 * (t - j))) for j, _, _ in pieces.values() if t >= j)
                self.body(pose, [0, 2.2 * thud + curve(t, (2.3, 3), (whole, 0)), 0], [curve(t, (2.2, 12), (whole, 0)), 0, 0])
                self.foot(pose, "right")
                self.foot(pose, "left")
                pose.set("head", "rotation", [curve(t, (2.35, 24), (whole, 0)), 0, 0])
                pose = pose.mixed(self.rig.played("summon", 0.0), smooth((t - whole + 0.2) / 0.2))
                self.solved = pose.copy()
                final = {n: pose.world(n) for n in order}
                for i, n in enumerate(order):
                    join, angle, high = pieces[n]
                    if t >= join:
                        pose.place(n, final[n], self.rig.turn[n] + pose.get(n, "rotation"))
                        continue
                    start = 0.05 + 0.07 * i
                    up = smooth((t - start) / 0.75)
                    go = smooth((t - join + 0.75) / 0.75) ** 1.6
                    a = math.radians(angle + 95 * t)
                    radius = 62 - 12 * smooth(t / 1.4)
                    hover = np.array([math.cos(a) * radius, 95 * (1 - up) + high * up + 2.5 * math.sin(4 * t + i), math.sin(a) * radius])
                    tumble = about([math.sin(i * 2.1), 0.6, math.cos(i * 1.7)], (1 - go) * (150 + 70 * math.sin(i) + 90 * (join - t)))
                    where = matrix(tumble @ final[n][:3, :3], hover * (1 - go) + final[n][:3, 3] * go)
                    pose.place(n, where)
            lit = curve(t, (2.5, 0), (2.75, 1.5, "out"), (3.0, 1.0)) if t < 3.0 else None
            if lit is not None:
                pose.set("heart", "scale", np.full(3, float(lit) - 1.0))
            bloom = curve(t, (0.0, 0), (0.45, 3.6, "back"), (1.7, 3.6), (2.3, 0, "in"))
            late = curve(t, (3.6, 0), (3.85, 3.4, "back"), (4.6, 3.4), (whole + roar, 0, "in"))
            self.crystals(pose, {"fx_burst_a": (0, 0, bloom, 20), "fx_burst_b": (3, 2, bloom * 0.8, 110)} if t < 3.0 else
                          {"fx_burst_a": (-36, 32, late * 1.1, 30), "fx_burst_b": (36, 32, late * 1.1, 200)})
            self.crystals(pose, {"fx_gate_r": (-50, -22, late, 0), "fx_gate_l": (50, -22, late, 0)})
            return pose

        out = record(self, whole + roar, at, backwards=True)
        out["glow"] = [[0, 0.35], [2.4, 0.35], [2.6, 0.1], [2.75, 1.0]]
        return out

    def death(self):
        bursts, end = 2.5, 5.2
        flying = {  # how fast, how it lies
            "body": ((0, -90, 14), rot([-80, 25, 0])), "chest": ((-10, -120, 34), rot([-96, -30, 10])), "head": ((22, -150, -40), rot([80, 50, 20])),
            "right_arm": ((-78, -110, -10), rot([0, 40, 88])), "axe": ((-40, -140, -52), rot([88, 30, 0])), "left_arm": ((80, -100, 14), rot([10, -30, -92])),
            "right_leg": ((-62, -70, -34), rot([-86, 40, 0])), "left_leg": ((58, -80, -40), rot([88, 60, 0]))}
        loose = [Loose(self, n, bursts, flying[n][0], flying[n][1], 0.95, solid=self.solid(n, flying), bounce=0.35) for n in self.rig.order if n in flying]

        def at(t):
            pose = self.begin()
            shake = curve(t, (0.3, 0), (2.2, 1, "in"), (bursts, 1.6))
            down = curve(t, (0.35, 0), (1.0, 1), (2.05, 1.1), (bursts, 0.15, "out"))
            arch = curve(t, (0, 0), (0.2, -12, "out"), (0.9, 20), (2.05, 26), (bursts, -20, "out"))
            self.body(pose, [1.2 * shake * noise(t, 1, 3), 10 * down, 2 * down], [arch * 0.5, 0, curve(t, (0, 0), (0.25, 5), (0.9, -3), (2.1, 0)) + shake * noise(t, 2, 3)])
            self.foot(pose, "right", [-3 * down, 0, 5 * down], 0, 12 * down)
            self.foot(pose, "left", [3 * down, 0, -7 * down], 0, -10 * down)
            pose.add("chest", "rotation", [arch * 0.5, shake * 2 * noise(t, 3, 3), 0])
            pose.set("head", "rotation", [curve(t, (0, 0), (0.2, -18, "out"), (1.0, 22), (2.05, 30), (bursts, -38, "out")) + 2 * shake * noise(t, 4, 3), 8 * shake * noise(t, 5), 0])
            for n in ("cloth_front", "cloth_back"):
                pose.add(n, "rotation", [-arch * 0.5 - (14 * down if n == "cloth_front" else -4 * down), 0, 0])
            # one hand at the heart, then both thrown wide
            clutch = curve(t, (0.4, 0), (1.0, 1), (2.05, 1), (2.35, 0))
            if clutch > 0.01:
                chest = pose.world("chest")
                free = pose.world("left_forearm") @ [0, 26, 0, 1]
                self.hand(pose, "left", free[:3] * (1 - clutch) + (chest @ [4, -6, -23, 1])[:3] * clutch, grip=(0, 26, 0))
            wide = curve(t, (2.05, 0), (bursts, 1, "out"))
            pose.add("right_arm", "rotation", [curve(t, (0.3, 0), (1.0, -14), (2.05, -18)) * (1 - wide) - 30 * wide, 0, 55 * wide])
            pose.add("left_arm", "rotation", [-30 * wide, 0, -55 * wide])
            pose.add("axe", "rotation", [curve(t, (0.3, 0), (1.0, 12), (2.05, 16), (bursts, 0)), 0, 0])
            beat = curve(t, (0, 0), (2.1, 0.55, "in"), (bursts, 1.3, "in")) + (0.12 + 0.2 * t) * max(0.0, math.sin(2 * math.pi * (1.2 * t + 0.75 * t * t)))
            pose.set("heart", "scale", np.full(3, float(beat)) if t < bursts else GONE)
            self.solved = pose.copy()
            for piece in loose:
                where = piece.step(pose, t)
                if where is not None:
                    left = 1 - smooth((t - 4.1) / (end - 4.1))
                    if left < 1:
                        where = where.copy()
                        where[:3, :3] *= max(left, 0.02)
                        where[1, 3] = FLOOR + (where[1, 3] - FLOOR) * left
                    if self.rig.parent[piece.name] == "base":
                        pose.set(piece.name, "scale", np.full(3, max(left, 0.02) - 1))
                    pose.place(piece.name, where, self.rig.turn[piece.name] + self.last.get(piece.name, "rotation"))
            bloom = curve(t, (bursts - 0.05, 0), (bursts + 0.12, 5.2, "out"), (3.5, 4.6), (4.6, 0, "in"))
            ring = curve(t, (bursts, 0), (bursts + 0.2, 3.4, "out"), (3.3, 3.4), (4.3, 0, "in"))
            self.crystals(pose, {"fx_burst_a": (0, 0, bloom, 15), "fx_burst_b": (2, 2, bloom * 0.8, 100), "fx_gate_r": (-34, 8, ring, 30), "fx_gate_l": (34, 8, ring, 200)})
            return pose

        out = record(self, end, at)
        glow = [[round(i * 0.05, 2), round(0.55 + 0.45 * math.cos(2 * math.pi * (1.2 * i * 0.05 + 0.75 * (i * 0.05) ** 2)), 2)] for i in range(43)]
        out["glow"] = [*glow, [2.2, 1.0], [2.6, 1.0], [2.9, 0.4], [3.6, 0.0]]
        return out


# ------------------------------------------------------------------ the king of the forge (ember fortress)
class ForgeKing(Colossus):
    FLAMES = ("flame_head", "ember", "flame_hammer")

    def __init__(self):
        Actor.__init__(self, "ember_forge_master")

    def spawn(self):
        up, raised, blow = 1.9, 0.62, 1.1
        strikes = up + blow - raised

        def at(t):
            own = curve(t, (0, 0.40), (up, raised, "linear")) if t < up else raised + t - up
            pose = self.rig.played("slam", float(own))
            for n in self.rig.effects:
                if not n.startswith("fx_burst") or t < up:
                    pose.set(n, "scale", GONE)
            shift(pose, self.BODY, [0, curve(t, (0.35, 150), (1.05, 58, "out"), (1.2, 62), (up, 0)), 0])
            sway = 5 * math.sin(3.2 * t) * (1 - smooth((t - 1.2) / 0.6))
            pose.add("chest", "rotation", [0, sway, sway * 0.6])
            if t < strikes:
                pose.set("flame_head", "scale", GONE)
                pose.set("ember", "scale", GONE)
            else:
                flare = curve(t, (strikes, -1), (strikes + 0.18, 1.0, "out"), (strikes + 0.6, 0.35), (strikes + 1.1, 0.05))
                pose.set("flame_head", "scale", [flare, flare * 1.3, flare])
            fire = curve(t, (0.0, 0), (0.35, 4.4, "back"), (1.5, 4.0), (2.1, 0, "in")) * (1 + 0.08 * math.sin(23 * t))
            if t < 2.15:
                self.crystals(pose, {"fx_burst_a": (0, 0, fire, 10), "fx_burst_b": (3, 3, fire * 0.85, 100)})
            self.crystals(pose, {"fx_gate_r": (-34, 14, fire * 0.7, 0), "fx_gate_l": (34, 14, fire * 0.7, 160)})
            return pose

        out = record(self, 3.7, at, backwards=True)
        out["glow"] = [[0, 0.5], [strikes - 0.25, 0.3], [strikes, 1.0]]
        return out

    def death(self):
        falls, end = 2.85, 5.2
        hammer = Loose(self, "hammer", 1.25, (-14, -10, -16), rot([84, 30, 0]), 0.45, solid=["hammer"], bounce=0.2)
        roots = ("body", "right_leg", "left_leg")

        def at(t):
            pose = self.begin()
            down = curve(t, (0.5, 0), (1.15, 1, "in"))
            jolt = math.exp(-6 * max(0, t - 1.15)) * math.sin(22 * max(0, t - 1.15))
            drop = curve(t, (falls, 0), (3.45, 1, "in"), (3.57, 0.94, "out"), (3.72, 1, "in"))  # and in the end the whole weight goes forward
            lean = curve(t, (0, 0), (0.22, -14, "out"), (0.55, -10), (1.15, 14, "in"), (1.9, 6), (falls, 16)) + 4 * jolt
            self.body(pose, [0, 17 * down + 6 * drop, 4 * down + 3 * drop], [lean * 0.6 + 62 * drop, 0, curve(t, (0, 0), (0.25, -5), (0.8, 4), (1.2, 0)) + 3 * drop])
            self.foot(pose, "right", [-2 * drop, -5 * down, 15 * down + 4 * drop], 64 * down + 14 * drop)
            self.foot(pose, "left", [2 * drop, -5 * down, 13 * down + 5 * drop], 60 * down + 16 * drop)
            pose.add("chest", "rotation", [lean * 0.4 + 12 * drop, 0, 0])
            pose.set("head", "rotation", curve(t, (0, (0, 0, 0)), (0.2, (-22, -12, 0), "out"), (1.15, (20, 0, 0)), (1.8, (-16, 8, 0)), (2.1, (-16, 8, 0)), (falls, (30, 0, 5)), (3.45, (6, 16, 10))))
            pose.add("cloth_front", "rotation", [-lean - 30 * down - 45 * drop, 0, 0])
            for side in SIDES:
                pose.add(f"cloth_{side}", "rotation", [-62 * drop, 0, 0])
            pose.add("cape", "rotation", [-lean * 0.5 - 10 * drop, 0, 0])
            pose.add("cape_low", "rotation", [30 * down - 92 * drop, 0, 0])
            limp = curve(t, (0.4, 0), (1.3, 1))
            pose.add("right_arm", "rotation", [-10 * limp - 8 * drop, 0, 8 * limp + 22 * drop])
            pose.add("right_forearm", "rotation", [8 * limp, 0, 0])
            pose.add("left_arm", "rotation", [-6 * limp - 150 * drop, 0, 6 * limp - 10 * drop])
            pose.add("left_forearm", "rotation", [50 * curve(t, (1.6, 0), (2.4, 1)), 0, 0])
            # the fires flare up once more, gutter and go out
            for n, seed, off in (("flame_head", 1, 2.6), ("ember", 2, 2.0), ("flame_hammer", 3, 1.9)):
                size = curve(t, (0, 1), (0.2, 1.9, "out"), (0.7, 1.2), (off - 0.7, 0.75), (off, 0, "in")) * (1 + 0.28 * noise(t, seed, 2) * smooth(t / 0.3))
                pose.set(n, "scale", np.full(3, max(0.0, float(size)) - 1) * [1, 1, 1])
            if t >= falls:
                deep = max(self.lowest(pose, n, self.solid(n, ("hammer",))) for n in roots) - FLOOR
                if deep > 0:
                    shift(pose, roots, [0, -deep, 0])
            where = hammer.step(pose, t)
            sink = smooth((t - 4.1) / (end - 4.1)) ** 1.5
            if sink > 0:
                shift(pose, roots, [0, 56 * sink, 0])
            if where is not None:
                where = where.copy()
                where[1, 3] += 40 * sink
                pose.place("hammer", where, self.rig.turn["hammer"] + self.last.get("hammer", "rotation"))
            fire = curve(t, (3.55, 0), (3.95, 2.6, "out"), (4.7, 2.4), (end, 0)) * (1 + 0.08 * math.sin(23 * t))
            self.crystals(pose, {"fx_burst_a": (-22, -30, fire, 0), "fx_burst_b": (22, -34, fire, 130), "fx_gate_r": (-26, 14, fire * 0.8, 0), "fx_gate_l": (26, 10, fire * 0.8, 90)})
            return pose

        out = record(self, end, at)
        out["glow"] = [[0, 1.0], [0.3, 1.0], [0.8, 0.7], [1.0, 0.95], [1.5, 0.55], [1.8, 0.75], [2.7, 0.12], [3.3, 0.0]]
        return out


class Leviathan(Actor):
    """
    It lives in the water it stands in: it bursts out of the pool and roars, and in the end sinks back. The poses are put together from its own
    attacks: the raised anchor of the slam, the raised claw of the call, the head thrown back before the breath.
    """
    LIMBS = {"tent_r_a": 1.75, "tent_l_a": 1.9, "tent_b_a": 2.05, "tail_a": 1.65}  # when each comes up
    DEEP = 118.0

    def __init__(self):
        self.rig = Rig("ocean_leviathan")
        self.rest = self.quiet(self.rig.played("idle", 0.0))
        self.last = self.rest.copy()
        up = self.rest.copy()
        borrow(up, self.rig.played("slam", 0.85), self.rig.under("right_arm"))
        borrow(up, self.rig.played("summon", 1.15), self.rig.under("left_arm"))
        borrow(up, self.rig.played("breath", 0.8), [n for n in self.rig.under("head") if not n.startswith("fx_")])
        self.up = up

    def quiet(self, pose):
        for n in self.rig.effects:
            pose.set(n, "scale", GONE)
        return pose

    def water(self, pose, plan):
        """Columns of water: effect: (to its right, ahead, how high, how wide)."""
        for n, (side, ahead, high, wide) in plan.items():
            effect(pose, n, [-side, FLOOR, -ahead], [wide, high, wide] if high > 0.02 else 0.0)

    def limp(self, pose, share):
        """Head, jaw and arms hanging."""
        pose.add("head", "rotation", [34 * share, 0, 9 * share])
        pose.add("jaw", "rotation", [10 * share, 0, 0])
        pose.add("right_arm", "rotation", [-26 * share, 0, -14 * share])
        pose.add("left_arm", "rotation", [-20 * share, 0, 14 * share])
        pose.add("right_forearm", "rotation", [-14 * share, 0, 0])
        pose.add("left_forearm", "rotation", [-12 * share, 0, 0])

    def spawn(self):
        end = 4.3

        def at(t):
            raised = float(curve(t, (0, 1), (2.0, 1), (2.45, 0.25), (2.75, 1), (3.35, 1), (4.1, 0)))
            pose = self.quiet(self.rest.mixed(self.up, raised))
            depth = float(curve(t, (1.0, 1), (1.65, -0.08, "out"), (2.15, 0.03), (2.45, 0)))
            pose.add("body", "position", [0, 1.35 * self.DEEP * depth, 0])  # the raised anchor must be under water as well
            roar = float(curve(t, (2.75, 0), (2.95, 1, "out"), (3.35, 1), (3.7, 0)))
            pose.add("belly", "rotation", [float(curve(t, (1.2, 0), (1.7, -9), (2.45, 10), (2.8, -8), (3.35, -6), (4.0, 0))), 0, 0])
            pose.add("head", "rotation", [2.5 * roar * math.sin(48 * t), 3 * roar * math.sin(31 * t), 0])
            pose.add("jaw", "rotation", [-9 * roar, 0, 0])
            for n, start in self.LIMBS.items():
                rise = float(curve(t, (start, 0), (start + 0.5, 1, "back")))
                pose.add(n, "position", [0, 56 * (1 - rise), 0])
            wet = float(curve(t, (0, 0), (0.9, 0.75), (1.1, 1.0), (1.4, 1.35, "out"), (2.4, 1))) * (1 + 0.05 * math.sin(17 * t) * float(curve(t, (0.2, 1), (2.4, 0))))
            pose.set("splash", "scale", [wet - 1, wet * float(curve(t, (0, 0.4), (1.1, 0.6), (1.4, 1.7, "out"), (2.2, 1))) - 1, wet - 1])
            first = float(curve(t, (0.95, 0), (1.25, 1.5, "out"), (1.6, 1.3), (2.0, 0, "in")))
            crash = float(curve(t, (2.4, 0), (2.6, 1.1, "out"), (2.9, 0.9), (3.3, 0, "in")))
            self.water(pose, {"fx_burst_a": (30, 6, first, 1.0), "fx_burst_b": (-32, 2, first * 0.9, 0.9),
                              "fx_gate_r": (34, 34, crash, 1.0), "fx_gate_l": (-34, 34, crash, 1.0)})
            return pose

        out = record(self, end, at, backwards=True)
        out["glow"] = [[0, 0.35], [1.0, 0.5], [1.7, 0.7], [2.7, 0.7], [2.9, 1.0], [end, 1.0]]
        return out

    def death(self):
        end = 5.2

        def at(t):
            hurt = float(curve(t, (0, 0), (0.2, 0.75, "out"), (0.75, 0.6), (1.5, 0)))
            pose = self.quiet(self.rest.mixed(self.up, hurt))
            limp = float(curve(t, (0.7, 0), (1.7, 1, "in"), (1.95, 0.88), (2.3, 1)))
            self.limp(pose, limp)
            sway = float(curve(t, (0, 0), (0.3, -8, "out"), (0.8, 7), (1.3, -4), (1.8, 3), (3.0, 8)))
            pose.add("belly", "rotation", [-10 * hurt + 16 * limp, 0, sway])
            pose.add("chest", "rotation", [8 * limp, 0, sway * 0.5])
            pose.add("head", "rotation", [0, 14 * hurt * math.sin(9 * t), 0])
            sink = float(curve(t, (2.35, 0), (2.7, 0.06), (4.6, 1.05, "smooth")))
            pose.add("body", "rotation", [10 * sink, 0, 12 * min(1.0, sink * 1.6)])
            pose.add("body", "position", [0, self.DEEP * sink, 0])
            for i, n in enumerate(self.LIMBS):
                slip = float(curve(t, (2.0 + 0.22 * i, 0), (3.6 + 0.2 * i, 1, "in")))
                pose.add(n, "rotation", [0, 0, 10 * hurt * math.sin(11 * t + i)])
                pose.add(n, "position", [0, 58 * slip, 0])
            wet = float(curve(t, (2.2, 1), (3.0, 1.4), (4.4, 1.3), (end, 0, "in")))
            pose.set("splash", "scale", [wet - 1, wet * float(curve(t, (2.2, 1), (3.0, 1.25), (4.4, 0.7))) - 1, wet - 1])
            foam = float(curve(t, (3.0, 0), (3.5, 0.75, "out"), (4.2, 0.6), (4.8, 0, "in"))) * (1 + 0.08 * math.sin(21 * t))
            self.water(pose, {"fx_burst_a": (24, 4, foam, 0.8), "fx_burst_b": (-24, 0, foam, 0.8)})
            return pose

        out = record(self, end, at)
        out["glow"] = [[0, 1.0], [0.4, 1.0], [0.9, 0.6], [1.1, 0.9], [1.6, 0.4], [2.6, 0.12], [3.4, 0.0]]
        return out


class StormLord(Colossus):
    """
    He comes and goes with lightning. His own attacks are what everything here is put together from: he lands with the blow of the slam and
    greets with the call; the rush and the three quick cuts are his sweep played faster, to and fro, with more of the body in it.
    """
    CHAIN = [f"chain_{i}" for i in range(1, 8)]

    def __init__(self):
        Actor.__init__(self, "storm_swordmaster")

    def bolts(self, pose, t, plan):
        """Lightning: effect: (when, how long, to its right, ahead, size). It stands there at once and gets thin."""
        for n, strikes in plan.items():
            pose.set(n, "scale", GONE)
            for start, lasts, side, ahead, size in strikes:
                if start <= t < start + lasts:
                    wide = size * (1 - smooth((t - start - lasts * 0.4) / (lasts * 0.6)))
                    effect(pose, n, [-side, FLOOR, -ahead], [wide, size, wide] if wide > 0.05 else 0.0, [0, 70 * start * 10, 0])

    def spawn(self):
        land, up, call = 0.9, 1.7, 2.6
        length = call + 2.8

        def at(t):
            if t < land + 0.05:
                pose = self.rig.played("slam", 1.05)
            elif t < up:
                pose = self.rig.played("slam", 1.1 + 0.25 * smooth((t - land) / 0.5))
            elif t < call:
                pose = self.rig.played("slam", float(curve(t, (up, 1.35), (call - 0.05, 2.5))))
            else:
                pose = self.rig.played("summon", t - call)
            if t < land + 0.5:
                shift(pose, self.BODY, [0, float(curve(t, (0.55, -230), (land, 0, "in"))), 0])
            for n in self.BODY:
                pose.set(n, "scale", GONE if t < 0.6 else ZERO)
            if t < call:
                for n in ("fx_gate_r", "fx_gate_l", *(("fx_burst_a", "fx_burst_b") if t < land or t > up else ())):
                    pose.set(n, "scale", GONE)
            if t < land - 0.01:
                self.bolts(pose, t, {"fx_gate_r": [(0.10, 0.25, 40, 10, 4.0), (0.50, 0.30, 22, 44, 4.5)], "fx_gate_l": [(0.30, 0.25, -42, 4, 4.0), (0.70, 0.15, -14, -6, 4.5)]})
            elif t < up:
                self.bolts(pose, t, {"fx_burst_a": [(land, 0.35, 0, 0, 5.0)], "fx_burst_b": [(land, 0.45, 4, 86, 4.0)]})
            return pose

        out = record(self, length, at, backwards=True)
        out["glow"] = [[0, 0.3], [land - 0.05, 0.4], [land, 1.0], [1.3, 0.35], [1.6, 0.2], [2.3, 0.5], [2.5, 0.25], [call + 1.2, 1.0]]
        return out

    def chained(self, pose, ball):
        """The ball lies at a place whatever the hand does, and the chain hangs between them without going through the floor."""
        def wanted(p):
            m = p.world("ball")
            off = [((m @ [0, 11.0, 0, 1])[:3] - ball)]
            links = [p.world(n)[1, 3] for n in (*self.CHAIN[1:], "ball")]
            off.append([max(0.0, y - (FLOOR - 1.5)) * 0.8 for y in links])
            return np.concatenate(off)

        pose.solve([(n, (0, 2)) for n in (*self.CHAIN, "ball")], wanted, self.last, keep=0.05, rounds=5)

    def death(self):
        flash, end = 4.2, 5.0
        roots = ("body", "right_leg", "left_leg")

        def at(t):
            pose = self.begin()
            down = float(curve(t, (0.5, 0), (1.1, 1, "in")))
            jolt = math.exp(-6 * max(0, t - 1.1)) * math.sin(22 * max(0, t - 1.1))
            hit = sum(math.exp(-9 * (t - s)) * math.cos(26 * (t - s)) for s in (2.8, 3.2, 3.55, 3.85) if t >= s)  # the lightning breaks out of him
            lean = float(curve(t, (0, 0), (0.22, -14, "out"), (0.5, -9), (1.1, 16, "in"), (1.7, 8), (2.1, 0), (2.7, 20), (3.7, 12), (flash, -16))) + 4 * jolt + 5 * hit
            self.body(pose, [0, 17 * down, 4 * down], [lean * 0.55, 0, float(curve(t, (0, 0), (0.25, -5), (0.8, 4), (1.2, 0)))])
            self.foot(pose, "right", [0, -5 * down, 15 * down], 64 * down)
            self.foot(pose, "left", [0, -5 * down, 13 * down], 60 * down)
            pose.add("chest", "rotation", [lean * 0.45, 6 * hit, 0])
            pose.set("head", "rotation", curve(t, (0, (0, 0, 0)), (0.2, (-24, -12, 0), "out"), (1.1, (24, 0, 0)), (1.7, (10, 6, 0)), (2.1, (-14, 6, 0)), (2.7, (32, 0, 5)), (3.6, (20, 0, 0)), (flash, (-34, 0, 0))))
            pose.add("head", "rotation", [-8 * hit, 7 * hit, 0])
            pose.add("cloth_front", "rotation", [-lean - 30 * down, 0, 0])
            pose.add("cape", "rotation", [-lean * 0.5, 0, 0])
            pose.add("cape_low", "rotation", [30 * down, 0, 0])
            limp = float(curve(t, (0.4, 0), (1.3, 1)))
            open_ = float(curve(t, (3.6, 0), (flash, 1)))
            pose.add("right_arm", "rotation", [-lean * 0.8 * limp, 0, 6 * limp + 26 * open_])
            pose.add("right_forearm", "rotation", [46 * limp, 0, 0])
            pose.add("left_arm", "rotation", [-lean * 0.8 * limp, 0, -6 * limp - 30 * open_])
            pose.add("left_forearm", "rotation", [14 * limp, 0, 0])
            hanging = (self.rest.world("ball") @ [0, 11.0, 0, 1])[:3]
            fallen = np.array([hanging[0] - 6, FLOOR - 9.0, hanging[2] + 4])
            self.chained(pose, hanging * (1 - down) + fallen * down)
            self.solved = pose.copy()
            for n in self.rig.effects:
                pose.set(n, "scale", GONE)
            self.bolts(pose, t, {"fx_burst_a": [(2.8, 0.3, 24, 14, 2.6), (3.85, 0.3, -26, 16, 3.2), (flash, 0.5, 0, 0, 5.0)], "fx_burst_b": [(flash, 0.55, 0, 0, 5.0)],
                                 "fx_gate_r": [(3.2, 0.3, -30, 4, 3.0)], "fx_gate_l": [(3.55, 0.3, 28, -8, 3.2)]})
            if t > flash:  # and carries him off
                s = (t - flash) / 0.3
                thin = max(0.0, 1 - s) ** 1.5
                for n in roots:
                    pose.set(n, "scale", [thin - 1, (1 + 1.4 * min(1.0, s)) * (1 if s < 1 else 0) - 1, thin - 1])
            return pose

        out = record(self, end, at)
        out["glow"] = [[0, 1.0], [0.12, 0.2], [0.3, 1.0], [0.9, 0.5], [1.1, 0.1], [1.7, 0.4], [2.1, 0.9], [2.65, 0.1], [2.8, 1.0], [3.0, 0.3], [3.2, 1.0], [3.4, 0.4], [3.55, 1.0], [end, 1.0]]
        return out

    def cuts(self, length, knots, body):
        """His sweep, played from one of these moments (time, time in the sweep) to the next; {body}(pose, t) puts his weight into it."""
        def at(t):
            pose = self.rig.played("slash", float(curve(t, *((a, b, "linear") for a, b in knots))))
            body(pose, t)
            for n in self.rig.effects:
                pose.set(n, "scale", GONE)
            return pose

        return record(self, length, at)

    def stride(self, pose, step, low, lean):
        """{step}: how far the feet are apart, the left one in front."""
        self.body(pose, [0, low, 0], [lean * 0.5, 0, 0])
        pose.add("chest", "rotation", [lean * 0.5, 0, 0])
        pose.add("head", "rotation", [-lean * 0.8, 0, 0])
        pose.add("cape", "rotation", [abs(lean) * 0.55, 0, 0])
        self.foot(pose, "right", [0, -3.0 * step, 15.0 * step], 42.0 * step)
        self.foot(pose, "left", [0, 0, -17.0 * step])

    def dash(self):
        """The blow, from which on he rushes, at 1.2; he stands at 1.4."""
        def body(pose, t):
            low = float(curve(t, (0, 0), (0.7, 8), (1.15, 10), (1.3, 7), (1.6, 7), (2.2, 0)))
            self.stride(pose, float(curve(t, (0, 0), (0.6, 0.55), (1.15, 0.7), (1.3, 1.15), (1.6, 0.9), (2.2, 0))), low,
                        float(curve(t, (0, 0), (0.8, 10), (1.15, 14), (1.25, 34), (1.4, 30), (1.7, 12), (2.2, 0))))

        return self.cuts(2.2, [(0, 0), (0.75, 0.62), (1.15, 0.8), (1.2, 0.86), (1.28, 0.95), (1.4, 1.12), (1.65, 1.35), (2.2, 2.3)], body)

    def flurry(self):
        """Cuts at 0.8, 1.15 and 1.5; for the last he steps forward."""
        def body(pose, t):
            shift(pose, self.BODY, [0, 0, float(curve(t, (0.3, 0), (0.7, 7), (1.32, 9), (1.5, -9, "in"), (1.9, -7), (2.4, 0)))])
            self.stride(pose, float(curve(t, (0, 0), (0.6, 0.5), (1.35, 0.5), (1.5, 0.95), (1.9, 0.7), (2.4, 0))), float(curve(t, (0, 0), (0.6, 5), (1.35, 5), (1.5, 8), (1.9, 6), (2.4, 0))),
                        float(curve(t, (0, 0), (0.7, 4), (1.3, 0), (1.5, 20), (1.9, 12), (2.4, 0))))

        return self.cuts(2.4, [(0, 0), (0.62, 0.74), (0.72, 0.84), (0.8, 0.96), (0.88, 1.08), (0.97, 1.2), (1.03, 1.2), (1.1, 1.06), (1.15, 0.96), (1.21, 0.86), (1.32, 0.74), (1.42, 0.84), (1.5, 0.96),
                               (1.6, 1.1), (1.75, 1.3), (2.4, 2.3)], body)


class Reaper(Colossus):
    """
    He comes up inside a ring of crystal, which bursts, and cleaves the floor and the air. In the end the mountain on his back grows
    until it has swallowed him, and flies to pieces.
    """
    SHELL = {"fx_gate_r": (30, 2, 20), "fx_gate_l": (-30, 2, 200), "fx_quake": (0, 28, 0), "fx_rift_1": (20, -24, 70), "fx_rift_2": (-20, -26, 160), "fx_rift_3": (0, -30, 250)}

    def __init__(self):
        Actor.__init__(self, "blood_reaper")

    def shell(self, pose, size, near=1.0):
        """Crystals all around him; {size}: by part, or one for all."""
        for i, (n, (x, z, yaw)) in enumerate(self.SHELL.items()):
            effect(pose, n, [-x * near, FLOOR, -z * near], size[i] if np.ndim(size) else size, [0, yaw, 0])

    def quiet(self, pose):
        for n in self.rig.effects:
            pose.set(n, "scale", GONE)

    def spawn(self):
        bursts = 2.2

        def at(t):
            if t >= bursts:
                return self.rig.played("slash", t - bursts)
            pose = self.begin()
            self.quiet(pose)
            up = float(curve(t, (0.85, 0), (1.9, 1, "out")))
            low = float(curve(t, (1.3, 1), (bursts, 0)))
            self.body(pose, [0, 7 * low, 0], [15 * low, 0, 0])
            self.foot(pose, "right")
            self.foot(pose, "left")
            pose.set("head", "rotation", [float(curve(t, (1.5, 26), (2.05, -14), (bursts, 0))), 0, 0])
            shake = float(curve(t, (0.85, 0), (1.0, 1), (1.7, 1), (1.95, 0)))
            self.solved = pose.copy()
            shift(pose, self.BODY, [1.0 * shake * noise(t, 1, 4), 104 * (1 - up), 0])
            self.shell(pose, [float(curve(t, (0.1 + 0.1 * i, 0), (0.35 + 0.1 * i, 6.6, "back"), (2.1, 7.0), (bursts, 0, "in"))) for i in range(6)])
            return pose

        out = record(self, bursts + 2.2, at, backwards=True)
        out["glow"] = [[0, 0.2], [1.6, 0.25], [2.1, 0.6], [2.2, 1.0]]
        return out

    def death(self):
        bursts, end = 3.7, 4.8
        roots = ("body", "right_leg", "left_leg")
        axe = Loose(self, "axe", 0.75, (30, -40, -10), rot([90, 40, 0]), 0.5, bounce=0.15)
        beats = (1.5, 2.0, 2.4, 2.75, 3.05, 3.3, 3.5)

        def at(t):
            pose = self.begin()
            self.quiet(pose)
            for n in roots:  # from the start: a value holds before its first key, too
                pose.set(n, "scale", [0, 0, 0])
            down = float(curve(t, (0.5, 0), (1.1, 1, "in")))
            jolt = math.exp(-6 * max(0, t - 1.1)) * math.sin(22 * max(0, t - 1.1))
            pain = sum(math.exp(-7 * (t - b)) for b in beats if t >= b)
            lean = float(curve(t, (0, 0), (0.22, -14, "out"), (0.5, -8), (1.1, 18, "in"), (1.6, 12), (2.6, 30), (3.5, 38), (bursts, -10, "out"))) + 4 * jolt - 6 * pain
            self.body(pose, [0, 17 * down, 4 * down], [lean * 0.5, 0, float(curve(t, (0, 0), (0.25, 5), (0.8, -4), (1.2, 0))) + 2 * pain * noise(t, 2, 4)])
            self.foot(pose, "right", [0, -5 * down, 15 * down], 64 * down)
            self.foot(pose, "left", [0, -5 * down, 13 * down], 60 * down)
            pose.add("chest", "rotation", [lean * 0.5, 4 * pain * noise(t, 3, 3), 0])
            pose.set("head", "rotation", curve(t, (0, (0, 0, 0)), (0.2, (-22, 12, 0), "out"), (1.1, (22, 0, 0)), (1.6, (4, 0, 0)), (3.4, (-16, 0, 0)), (bursts, (-34, 0, 0), "out")))
            pose.add("jaw", "rotation", [-14 * min(1.0, pain) * down, 0, 0])
            pose.add("cloth_front", "rotation", [-lean * 0.6 - 28 * down, 0, 0])
            pose.add("cloth_back", "rotation", [20 * down, 0, 0])
            limp = float(curve(t, (0.4, 0), (1.3, 1)))
            pose.add("right_arm", "rotation", [-lean * 0.8 * limp, 0, 6 * limp])
            pose.add("left_arm", "rotation", [-lean * 0.8 * limp, 0, -4 * limp])
            # what is on his back beats like a heart and gets bigger every time
            grown = 1 + 0.62 * smooth((t - 1.4) / 2.2) + 0.13 * pain
            pose.set("crag", "scale", np.full(3, grown - 1))
            self.solved = pose.copy()
            where = axe.step(pose, t)
            if where is not None:
                pose.place("axe", where, self.rig.turn["axe"] + self.last.get("axe", "rotation"))
            over = [float(curve(t, (1.95 + 0.22 * i, 0), (2.2 + 0.22 * i, 5.0, "back"), (3.5, 8.2), (bursts - 0.02, 8.6), (bursts, 0))) for i in range(6)]
            self.shell(pose, over, float(curve(t, (2.0, 1.0), (3.5, 0.55))))
            if t >= bursts:
                s = t - bursts
                left = max(0.0, 1 - smooth((s - 0.35) / 0.7))
                for n in roots:  # all that is left of him lies around in pieces
                    pose.set(n, "scale", GONE)
                for i in range(6):
                    a = math.radians(60 * i + 25)
                    high = max(4.0, 44 + 95 * s - 190 * s * s)
                    out = 14 + 78 * min(s, 0.72)
                    effect(pose, f"fx_fly_{i + 1}", [math.cos(a) * out, FLOOR - high, math.sin(a) * out], 5.5 * left, [260 * min(s, 0.72) + 40 * i, 60 * i, 190 * min(s, 0.72)])
            return pose

        out = record(self, end, at)
        glow = [[0, 1.0], [0.12, 0.2], [0.3, 1.0], [1.1, 0.3]]
        for b in beats:
            glow += [[b - 0.02, 0.3], [b + 0.05, 1.0]]
        out["glow"] = [*glow, [end, 1.0]]
        return out


class AbyssLord(Actor):
    """Leaning on the sword he has driven into the floor he comes up and takes his fire; leaning on it he burns away."""
    FIRES = ("crown_fire", "right_wingfire", "left_wingfire")
    ROOTS = ("body", "right_leg", "left_leg")
    LEANS = 1.5  # when he does in his slam

    def __init__(self):
        super().__init__("abyss_king")
        self.leaning = self.rig.played("slam", self.LEANS)
        for n in self.rig.effects:
            self.leaning.set(n, "scale", GONE)

    def burn(self, pose, size, t):
        """His fires: 0 out, 1 as always."""
        for i, n in enumerate(self.FIRES):
            wide = size * (1 + 0.10 * noise(t, i + 1, 2))
            pose.set(n, "scale", np.array([min(wide, 1.35), wide, min(wide, 1.35)]) - 1)
        for i in range(1, 8):  # and the sparks around him
            pose.set(f"spark_{i}", "scale", GONE * (1 - min(1.0, size)))

    def spawn(self):
        lit, turns = 2.75, 2.4  # the wave of his heart runs {turns} behind this animation
        wakes = 3.0
        end = turns + self.rig.animations["wave"]["length"]

        def at(t):
            pose = self.leaning.copy()
            pose.add("head", "rotation", [curve(t, (2.3, 40), (lit + 0.15, -4, "out")), 0, 0])
            shift(pose, self.ROOTS, [0, curve(t, (0.35, 128), (2.2, 0, "out")), 0])
            if t > wakes:
                pose = pose.mixed(self.rig.played("wave", t - turns), smooth((t - wakes) / 0.5))
            if t < end - 0.8:
                self.burn(pose, float(curve(t, (lit, 0), (lit + 0.2, 1.7, "out"), (lit + 0.7, 1.0))), t)
            if t < 3.35:
                ring = curve(t, (0.05, 0), (0.5, 4.4, "out"), (2.6, 4.0), (3.3, 0, "in"))
                effect(pose, "fx_wave", [0, FLOOR, 0], [ring, ring * 0.45, ring], [0, -70 * t, 0])
            return pose

        out = record(self, end, at, backwards=True)
        out["glow"] = [[0, 0.0], [2.3, 0.0], [lit, 0.9], [lit + 0.2, 0.5], [3.6, 1.0]]
        return out

    def death(self):
        falls, out_, end = 1.0, 2.7, 5.5
        # what the fire takes, one after the other: the part, when, for how long
        burns = (("left_cape", 2.9, 0.7), ("right_cape", 3.0, 0.7), ("cloth_back", 3.05, 0.7), ("cloth_left", 3.1, 0.6), ("cloth_right", 3.15, 0.6), ("cloth_front", 3.2, 0.6),
                 ("left_crown", 3.1, 0.5), ("right_crown", 3.2, 0.5), ("left_leg", 3.3, 0.7), ("right_leg", 3.4, 0.7), ("left_pauldron", 3.55, 0.6), ("left_arm", 3.6, 0.7),
                 ("right_pauldron", 3.75, 0.6), ("right_arm", 3.9, 0.7), ("body", 4.45, 0.65))

        def at(t):
            pose = self.rest.copy()
            stagger = curve(t, (0, 0), (0.25, 1, "out"), (0.55, 0.7), (falls, 0, "in"))
            self.body(pose, [0, 0, 5 * stagger], [-9 * stagger, 0, 4 * stagger])
            for side in SIDES:
                self.foot(pose, side, [0, 0, (7 if side == "left" else 0) * smooth(t / 0.3)])
            self.solved = pose.copy()
            pose = pose.mixed(self.leaning, float(curve(t, (0.35, 0), (falls, 1, "in"))))
            jolt = math.exp(-6 * max(0, t - falls)) * math.sin(22 * max(0, t - falls))
            pose.add("chest", "rotation", [2.5 * jolt + curve(t, (out_ - 0.3, 0), (out_ + 0.4, 9)), 0, 0])
            pose.add("head", "rotation", curve(t, (0, (0, 0, 0)), (0.2, (-22, 10, 0), "out"), (falls, (14, 0, 0)), (1.7, (-14, -5, 0)), (2.1, (-14, -5, 0)), (out_ + 0.1, (40, 0, 4), "in")))
            # it flares up once more and goes out
            self.burn(pose, max(0.0, float(curve(t, (0, 1), (0.2, 1.8, "out"), (0.8, 0.8), (1.7, 0.55), (2.0, 1.2), (out_, 0, "in")))), t)
            shift(pose, self.ROOTS, [0, -9 * smooth((t - 3.0) / 2.0), 0])
            for part, start, lasts in burns:
                left = 1 - smooth((t - start) / lasts)
                if left < 1:
                    pose.set(part, "scale", GONE * (1 - left))
            soul = curve(t, (4.7, 0), (4.95, 4.0, "out"), (5.2, 2.6), (end, 0, "in"))
            effect(pose, "fx_orb", [0, FLOOR - 62 - 34 * smooth((t - 4.8) / 0.7), -4], soul, [0, 200 * t, 0])
            return pose

        out = record(self, end, at)
        out["glow"] = [[0, 1.0], [0.3, 1.0], [0.9, 0.6], [1.7, 0.5], [2.0, 0.9], [out_, 0.0]]
        return out


class Regent(Actor):
    """The master of the clock tower. His last pose of "stagger", on his knees, is where he lands and where he ends."""
    ROOTS = ("body", "right_leg", "left_leg")
    KNEELS = 1.6  # when he does in "stagger"
    RISES = 3.3

    def __init__(self):
        super().__init__("clockwork_regent")
        self.kneeling = self.rig.played("stagger", self.KNEELS)
        self.guarding = self.rig.played("guard", 0.0)
        for pose in (self.kneeling, self.guarding):
            for n in self.rig.effects:
                pose.set(n, "scale", GONE)

    def hands(self, pose, long, short):
        """The hands of the dial on his back, in degrees."""
        pose.set("hand_long", "rotation", [0, 0, long])
        pose.set("hand_short", "rotation", [0, 0, short])

    def spawn(self):
        lands, rises, strikes = 1.9, 2.9, 4.2
        end = 5.0

        def at(t):
            # down from the dark in his pose, the hands of his dial racing; on his knees; up, and the dial strikes
            pose = self.guarding.mixed(self.kneeling, float(curve(t, (lands - 0.25, 0), (lands + 0.05, 1, "in"))))
            if t > rises:
                pose = self.rig.played("stagger", min(4.0, self.RISES + (t - rises) * 0.8))
                for n in self.rig.effects:
                    pose.set(n, "scale", GONE)
                pose = pose.mixed(self.rest, smooth((t - rises - 0.8) / 0.5))
            shift(pose, self.ROOTS, [0, curve(t, (0, -190), (lands, 0, "in"), (lands + 0.1, 3, "out"), (lands + 0.35, 0)), 0])
            shown = smooth(t / 0.3)
            if shown < 1:
                for n in self.ROOTS:
                    pose.set(n, "scale", GONE * (1 - shown))
            race = float(curve(t, (0, -2160), (lands, -720, "linear"), (strikes, 0, "out")))
            self.hands(pose, race, race / 12.0)
            for n, way in (("gear_1", 1), ("gear_2", -1), ("gear_3", 1)):
                pose.set(n, "rotation", [0, 0, way * race / 3.0])
            jolt = math.exp(-5 * max(0, t - strikes)) * math.sin(20 * max(0, t - strikes))
            if t > strikes:
                pose.add("halo", "rotation", [2.5 * jolt, 0, 0])
                pose.add("head", "rotation", [-5 * math.exp(-4 * (t - strikes)) * (1 - math.exp(-20 * (t - strikes))), 0, 0])
            wave = curve(t, (lands - 0.02, 0), (lands + 0.3, 1.0, "out"), (lands + 0.6, 0, "in"))
            effect(pose, "fx_wave", [0, FLOOR - 2, 0], [2.2 * wave, 0.6 * wave, 2.2 * wave], [0, 80 * t, 0])
            burst = curve(t, (strikes - 0.02, 0), (strikes + 0.12, 1.3, "out"), (strikes + 0.4, 0, "in"))
            effect(pose, "fx_burst", [0, FLOOR - 67, 10], burst, [0, 0, 160 * t])
            return pose

        out = record(self, end, at, backwards=True)
        out["glow"] = [[0, 0.2], [lands, 0.5], [lands + 0.1, 1.0], [lands + 0.5, 0.35], [strikes - 0.1, 0.5], [strikes, 1.0]]
        return out

    def death(self):
        falls, stops, end = 0.9, 2.5, 5.4
        flat = {  # what comes off, when, how fast, how it lies, how long it turns
            "gear_1": (1.0, (46, -90, 40), rot([88, 0, 30]), 0.7),
            "gear_3": (1.35, (-20, -70, 60), rot([92, 0, -50]), 0.7),
            "gear_2": (1.7, (-60, -80, 30), rot([88, 0, 80]), 0.7),
            "sword_short": (2.55, (16, -4, -6), rot([0, 60, 88]), 0.4),
            "sword_long": (2.75, (-16, -4, -6), rot([0, -50, -88]), 0.4),
            "halo": (3.0, (0, -14, 34), rot([88, 0, 12]), 0.75),
        }
        loose = [Loose(self, n, s, v, lie, d) for n, (s, v, lie, d) in flat.items()]
        # what crumbles to dust, one after the other: the part, when, for how long
        dust = (("cloth_front", 3.5, 0.6), ("cloth_back", 3.5, 0.6), ("cloth_left", 3.6, 0.5), ("cloth_right", 3.6, 0.5), ("left_leg", 3.8, 0.6), ("right_leg", 3.9, 0.6),
                ("left_arm", 4.0, 0.6), ("right_arm", 4.1, 0.6), ("left_pauldron", 4.2, 0.5), ("right_pauldron", 4.25, 0.5), ("head", 4.45, 0.5))
        wrecks = (("gear_1", 4.5), ("gear_3", 4.55), ("gear_2", 4.6), ("sword_short", 4.6), ("sword_long", 4.65), ("halo", 4.75))

        def at(t):
            pose = self.rig.played("stagger", min(t * 1.05, self.KNEELS))
            for n in self.rig.effects:
                pose.set(n, "scale", GONE)
            pose = self.rest.mixed(pose, smooth(t / 0.2))
            jolts = sum(math.exp(-7 * (t - s)) * math.sin(26 * (t - s)) for s in (falls, 1.35, 1.7, stops) if t > s)
            pose.add("chest", "rotation", [2.5 * jolts + curve(t, (stops, 0), (stops + 0.6, 10)), 0, 1.5 * jolts])
            pose.add("head", "rotation", curve(t, (falls, (0, 0, 0)), (1.6, (-16, -6, 0)), (2.2, (-18, -6, 0)), (stops + 0.3, (24, 0, 5), "in")))
            # his dial runs backwards, slower and slower, and stands still
            run = float(curve(t, (0, 0), (0.5, -200, "in"), (stops, -2100, "out")))
            self.hands(pose, run, run / 12.0)
            self.solved = pose.copy()
            for piece in loose:
                where = piece.step(pose, t)
                if where is not None:
                    left = 1.0
                    for n, s in wrecks:
                        if n == piece.name:
                            left = 1 - smooth((t - s) / 0.5)
                    pose.place(piece.name, where, self.rig.turn[piece.name] + self.last.get(piece.name, "rotation"))
                    if left < 1:
                        pose.set(piece.name, "scale", (1 + pose.get(piece.name, "scale")) * max(left, 0.001) - 1)
            for part, start, lasts in dust:
                left = 1 - smooth((t - start) / lasts)
                if left < 1:
                    pose.set(part, "scale", GONE * (1 - left))
            sink = smooth((t - 4.6) / 0.8)
            burst = curve(t, (4.95, 0), (5.1, 1.2, "out"), (end, 0, "in"))
            effect(pose, "fx_burst", [0, FLOOR - 30, 0], burst, [0, 0, 160 * t])
            pose.add("body", "position", [0, 50 * sink ** 1.5, 0])
            return pose

        out = record(self, end, at)
        out["glow"] = [[0, 1.0], [0.3, 0.5], [0.6, 1.0], [falls, 0.4], [1.5, 0.9], [stops, 0.5], [stops + 0.15, 0.0]]
        return out


class Pharaoh(Actor):
    """The master of the trial corridor. He rises out of the sand on his knees, stands and spreads his wings; in the end the tablets fall
    and he crumbles to sand from the feet up."""
    ROOTS = ("body", "right_leg", "left_leg")

    def __init__(self):
        super().__init__("trial_pharaoh")

    def shown(self, animation, t):
        pose = self.rig.played(animation, t)
        for n in self.rig.effects:
            pose.set(n, "scale", GONE)
        return pose

    def spawn(self):
        rises, stands, spreads, ready, end = 1.8, 2.7, 3.3, 4.4, 5.0

        def at(t):
            if t < stands:
                pose = self.shown("stagger", 1.6 if t < rises else 3.3 + (t - rises) / (stands - rises) * 0.7)
            elif t < ready:
                pose = self.shown("pose", min(1.5, (t - stands) / (spreads - stands + 0.9) * 1.5)).mixed(self.shown("stagger", 4.0), 1 - smooth((t - stands) / 0.3))
            else:
                pose = self.shown("guard", t - ready).mixed(self.rest, smooth((t - ready - 0.2) / 0.35))
            # out of the floor, shaking
            deep = curve(t, (0, 85), (rises - 0.1, 0, "out"))
            shake = math.sin(t * 40) * 1.2 * (1 - smooth((t - rises + 0.3) / 0.4))
            shift(pose, self.ROOTS, [shake, deep, 0])
            for side, way in (("right", -1), ("left", 1)):  # his wings are folded until he stands
                pose.add(f"{side}_wing", "rotation", [0, way * 45 * (1 - smooth((t - stands + 0.2) / 0.8)), 0])
            wave = curve(t, (0, 0.3), (rises, 1.6, "out"), (rises + 0.35, 0, "in"))
            effect(pose, "fx_wave", [0, FLOOR - 1, 0], [wave, 0.5 * wave, wave], [0, 70 * t, 0])
            burst = curve(t, (spreads + 0.5, 0), (spreads + 0.65, 1.3, "out"), (spreads + 1.0, 0, "in"))
            effect(pose, "fx_burst", [0, FLOOR - 70, 10], burst, [0, 0, 120 * t])
            return pose

        out = record(self, end, at, backwards=True)
        out["glow"] = [[0, 0.15], [rises, 0.5], [stands, 0.7], [spreads + 0.55, 1.0], [end, 1.0]]
        return out

    def death(self):
        falls, end = 1.6, 5.4
        flat = {  # what comes off, when, how fast, how it lies, how long it turns
            "tablet_1": (0.9, (-50, -40, 20), rot([85, 0, 30]), 0.7),
            "tablet_2": (1.2, (46, -30, 24), rot([92, 0, -40]), 0.7),
            "tablet_3": (1.5, (-40, -20, -30), rot([-88, 0, 60]), 0.6),
            "tablet_4": (1.8, (50, -10, -20), rot([-90, 0, -20]), 0.6),
            "sceptre": (2.5, (-20, -6, 10), rot([0, 40, 88]), 0.5),
            "khopesh": (2.7, (22, -6, 8), rot([0, -40, -88]), 0.5),
        }
        loose = [Loose(self, n, s, v, lie, d) for n, (s, v, lie, d) in flat.items()]
        # what turns to sand, one after the other: the part, when, for how long
        dust = (("cloth_front", 3.0, 0.7), ("cloth_back", 3.0, 0.7), ("cloth_left", 3.1, 0.6), ("cloth_right", 3.1, 0.6), ("left_leg", 3.3, 0.6), ("right_leg", 3.4, 0.6),
                ("right_wing", 3.6, 0.8), ("left_wing", 3.7, 0.8), ("right_arm", 3.9, 0.6), ("left_arm", 4.0, 0.6), ("head", 4.4, 0.5))

        def at(t):
            pose = self.shown("stagger", min(t * 1.05, 1.6))
            pose = self.rest.mixed(pose, smooth(t / 0.2))
            jolts = sum(math.exp(-7 * (t - s)) * math.sin(26 * (t - s)) for s in (0.9, 1.2, 1.5, 1.8) if t > s)
            pose.add("chest", "rotation", [2.0 * jolts + curve(t, (falls + 0.6, 0), (falls + 1.4, 9)), 0, 1.2 * jolts])
            pose.add("head", "rotation", curve(t, (falls, (0, 0, 0)), (falls + 0.6, (-18, 0, 0)), (falls + 1.0, (-20, 0, 0)), (falls + 1.7, (26, 0, 4), "in")))
            droop = smooth((t - 1.9) / 1.2)
            for side, way in (("right", -1), ("left", 1)):
                pose.add(f"{side}_wing", "rotation", [droop * 12, way * droop * 30, way * droop * 22])
            sinking = []
            for piece in loose:
                where = piece.step(pose, t)
                if where is not None:
                    left = 1 - smooth((t - 4.3) / 0.6)
                    pose.place(piece.name, where, self.rig.turn[piece.name] + self.last.get(piece.name, "rotation"))
                    if left < 1:
                        pose.set(piece.name, "scale", (1 + pose.get(piece.name, "scale")) * max(left, 0.001) - 1)
            for part, start, lasts in dust:
                left = 1 - smooth((t - start) / lasts)
                if left < 1:
                    pose.set(part, "scale", GONE * (1 - left))
            sink = smooth((t - 4.5) / 0.9)
            burst = curve(t, (4.9, 0), (5.05, 1.2, "out"), (end, 0, "in"))
            effect(pose, "fx_burst", [0, FLOOR - 30, 0], burst, [0, 0, 160 * t])
            for n in self.ROOTS:
                pose.add(n, "position", [0, 55 * sink ** 1.5, 0])
            return pose

        out = record(self, end, at)
        out["glow"] = [[0, 1.0], [0.3, 0.6], [1.6, 0.7], [3.0, 0.35], [4.4, 0.9], [4.6, 0.0]]
        return out


class Sovereign(Actor):
    """The master of the mist corridor. Its four lights come first and circle where nothing is, then it forms out of the mist between
    them and raises its lantern. In the end it sinks, the lights drop, it goes to mist from the hem up and the lantern is left to fall."""

    def __init__(self):
        super().__init__("mist_sovereign")

    def shown(self, animation, t):
        pose = self.rig.played(animation, t)
        for n in self.rig.effects:
            pose.set(n, "scale", GONE)
        return pose

    def spawn(self):
        forms, formed, raises, ready, end = 1.8, 2.6, 3.0, 4.4, 5.0

        def at(t):
            if t < raises:  # the second half of its blink, where it comes back, drawn out
                pose = self.shown("blink", 0.4 if t < forms else 0.4 + (t - forms) / (raises - forms) * 0.8)
            elif t < ready:
                pose = self.shown("pose", min(1.5, t - raises)).mixed(self.shown("blink", 1.2), 1 - smooth((t - raises) / 0.3))
            else:
                pose = self.shown("guard", t - ready).mixed(self.rest, smooth((t - ready - 0.2) / 0.35))
            body = smooth((t - forms) / (formed - forms))
            if body < 1:
                pose.set("body", "scale", GONE * (1 - body))
                for i in range(1, 5):
                    pose.set(f"mist_{i}", "scale", GONE * (1 - body))
            for i in range(1, 5):  # the lights, one after another
                lit = smooth((t - 0.25 * i) / 0.3)
                pose.set(f"orb_{i}", "scale", GONE * (1 - lit))
            for i, start in enumerate((0.3, 0.9, 1.5, 1.9), 1):
                swirl = curve(t, (start, 0), (start + 0.35, 3.5, "out"), (start + 0.8, 0, "in"))
                effect(pose, f"fx_mist_{i}", [(-1) ** i * 10, FLOOR - 12 - 14 * i, 0], swirl, [0, 90 * t, 0])
            burst = curve(t, (raises + 0.8, 0), (raises + 0.95, 1.4, "out"), (raises + 1.4, 0, "in"))
            effect(pose, "fx_burst", [0, FLOOR - 66, 0], burst, [0, 0, 120 * t])
            return pose

        out = record(self, end, at, backwards=True)
        out["glow"] = [[0, 0.3], [forms, 0.4], [formed, 0.7], [raises + 0.9, 1.0], [end, 1.0]]
        return out

    def death(self):
        falls, end = 1.6, 5.4
        flat = {  # what comes off, when, how fast, how it lies, how long it turns
            "staff": (2.9, (-14, -8, -10), rot([0, 25, 90]), 0.7),
            "head": (4.1, (6, -16, -12), rot([20, -30, 0]), 0.6),
        }
        loose = [Loose(self, n, s, v, lie, d) for n, (s, v, lie, d) in flat.items()]
        # what goes to mist, one after the other: the part, when, for how long
        gone = (("robe_front", 2.0, 0.8), ("robe_back", 2.1, 0.8), ("right_leg", 2.3, 0.7), ("left_leg", 2.4, 0.7), ("robe_core", 2.6, 0.6),
                ("rib_c_1", 2.0, 0.5), ("rib_d_1", 2.1, 0.5), ("rib_e_1", 2.2, 0.5), ("rib_f_1", 2.3, 0.5), ("rib_a_1", 2.9, 0.6), ("rib_b_1", 3.0, 0.6),
                ("right_arm", 3.3, 0.7), ("left_arm", 3.4, 0.7), ("veil_back", 3.5, 0.7), ("chest", 4.0, 0.8),
                ("mist_1", 3.6, 0.8), ("mist_2", 3.8, 0.8), ("mist_3", 4.0, 0.8), ("mist_4", 4.2, 0.8))

        def at(t):
            pose = self.shown("stagger", min(t * 1.05, 1.6))
            pose = self.rest.mixed(pose, smooth(t / 0.2))
            for i in range(1, 5):  # its lights go out where they lie
                out = smooth((t - 1.4 - 0.25 * i) / 0.4)
                if out > 0:
                    pose.set(f"orb_{i}", "scale", pose.get(f"orb_{i}", "scale") * (1 - out) + GONE * out)
            pose.add("head", "rotation", curve(t, (falls, (0, 0, 0)), (falls + 0.6, (-16, 0, 0)), (falls + 1.4, (24, 0, 4), "in")))
            for piece in loose:
                where = piece.step(pose, t)
                if where is not None:
                    left = 1 - smooth((t - 4.7) / 0.5)
                    pose.place(piece.name, where, self.rig.turn[piece.name] + self.last.get(piece.name, "rotation"))
                    if left < 1:
                        pose.set(piece.name, "scale", (1 + pose.get(piece.name, "scale")) * max(left, 0.001) - 1)
            for part, start, lasts in gone:
                left = 1 - smooth((t - start) / lasts)
                if left < 1:
                    pose.set(part, "scale", GONE * (1 - left))
            for i, start in enumerate((2.1, 2.9, 3.6, 4.2), 1):
                swirl = curve(t, (start, 0), (start + 0.35, 4.0, "out"), (start + 0.9, 0, "in"))
                effect(pose, f"fx_mist_{i}", [(-1) ** i * 9, FLOOR - 10 - 11 * i, 0], swirl, [0, 70 * t, 0])
            return pose

        out = record(self, end, at)
        out["glow"] = [[0, 1.0], [0.3, 0.6], [1.6, 0.7], [3.0, 0.35], [4.4, 0.2], [4.8, 0.0]]
        return out


class Gaoler(Actor):
    """The master of the abyssal gaol. He falls out of the dark at the ceiling, lands crouching, straightens up and beats the floor with the
    butt of his hammer. Only away from his dungeon does he die at this size: he sinks, his fire goes out and the iron falls apart."""

    def __init__(self):
        super().__init__("gaoler_king")

    def shown(self, animation, t):
        pose = self.rig.played(animation, t)
        for n in self.rig.effects:
            if not np.any(pose.get(n, "scale")):
                pose.set(n, "scale", GONE)
        return pose

    def crouch(self, pose, deep, lean):
        self.body(pose, [0, deep, deep * 0.25], [lean, 0, 0])
        for side in SIDES:
            self.foot(pose, side, np.zeros(3), 0.0)
        for side, way in (("right", -1), ("left", 1)):
            pose.add(f"{side}_arm", "rotation", [-lean * 0.5, 0, -way * lean * 0.6])
        for n, way in (("cloth_front", -1), ("cloth_back", 1)):
            pose.add(n, "rotation", [way * lean * 1.2, 0, 0])
        pose.add("head", "rotation", [-lean * 0.6, 0, 0])

    def spawn(self):
        lands, up, strikes, end = 1.3, 2.7, 2.9, 5.0

        def at(t):
            if t < strikes:
                pose = self.begin()
                self.crouch(pose, curve(t, (lands - 0.4, 3), (lands + 0.1, 13, "out"), (lands + 0.5, 12), (up, 0)), curve(t, (lands - 0.4, 6), (lands + 0.12, 34, "out"), (lands + 0.5, 30), (up, 0)))
                pose.add("base", "position", [0, curve(t, (0.6, -290), (lands, 0, "in")), 0])
                loose = 1 - smooth((t - lands) / 0.3)  # what hangs on him flies up as he falls
                for i in range(1, 5):
                    pose.add(f"hang_{i}", "rotation", [loose * 120, 0, 0])
            else:
                pose = self.shown("slam", min(1.8, t - strikes)).mixed(self.rest, smooth((t - 4.65) / 0.3))
            return pose

        out = record(self, end, at, backwards=True)
        out["glow"] = [[0, 0.5], [lands, 0.6], [2.2, 0.7], [4.0, 1.0], [end, 1.0]]
        return out

    def death(self):
        sinks, end = 1.1, 5.0
        flat = {  # what comes off, when, how fast, how it lies, how long it turns
            "hammer": (1.3, (-10, -6, -14), rot([88, 30, 0]), 0.6),
            "right_pauldron": (2.3, (-34, -20, 6), rot([10, 20, -70]), 0.6),
            "left_pauldron": (2.6, (34, -20, 6), rot([10, -20, 70]), 0.6),
            "head": (3.1, (4, -26, -30), rot([30, -24, 10]), 0.7),
        }
        loose = [Loose(self, n, s, v, lie, d) for n, (s, v, lie, d) in flat.items()]
        gone = (("right_arm", 2.8, 0.6), ("left_arm", 3.0, 0.6), ("cloth_front", 3.0, 0.6), ("cloth_back", 3.0, 0.6), ("cloth_right", 3.1, 0.6), ("cloth_left", 3.1, 0.6),
                ("cage", 3.2, 0.6), ("hang_1", 3.1, 0.5), ("hang_2", 3.1, 0.5), ("hang_3", 3.2, 0.5), ("hang_4", 3.2, 0.5), ("right_leg", 3.5, 0.6), ("left_leg", 3.6, 0.6), ("body", 3.8, 0.6))

        def at(t):
            pose = self.begin()
            jolts = math.exp(-5 * t) * math.sin(24 * t) * 4
            self.crouch(pose, curve(t, (0.3, 0), (sinks, 15, "in"), (2.4, 15), (3.6, 17)), curve(t, (0.2, 0), (0.45, -8, "out"), (sinks, 26, "in"), (2.2, 30)) + jolts)
            for piece in loose:
                where = piece.step(pose, t)
                if where is not None:
                    left = 1 - smooth((t - 4.2) / 0.6)
                    pose.place(piece.name, where, self.rig.turn[piece.name] + self.last.get(piece.name, "rotation"))
                    if left < 1:
                        pose.set(piece.name, "scale", (1 + pose.get(piece.name, "scale")) * max(left, 0.001) - 1)
            for part, start, lasts in gone:
                left = 1 - smooth((t - start) / lasts)
                if left < 1:
                    pose.set(part, "scale", GONE * (1 - left))
            return pose

        out = record(self, end, at)
        out["glow"] = [[0, 1.0], [0.4, 0.5], [1.1, 0.8], [2.0, 0.3], [3.0, 0.1], [4.2, 0.0]]
        return out


class Archbishop(Actor):
    """The master of the cathedral. He comes down from the height of the nave, spreads his wings and beats the floor with his crosier. In the
    end his wings break one after the other, the crosier slips from his hand, his robes fall in and the mask is the last thing left of him."""
    WINGS = (("red", 5, -1), ("yellow", 4, 1), ("violet", 4, -1), ("blue", 5, 1))

    def __init__(self):
        super().__init__("judgment_archbishop")

    def shown(self, animation, t):
        pose = self.rig.played(animation, t)
        for n in self.rig.effects:
            if not np.any(pose.get(n, "scale")):
                pose.set(n, "scale", GONE)
        return pose

    def spawn(self):
        lands, stands, end = 1.9, 3.1, 5.0  # the last 1.8 seconds are his own slam, which strikes the floor at 1.1

        def at(t):
            if t < lands:
                pose = self.shown("judge_idle", t)
                pose = pose.mixed(self.shown("descend", 0.0), smooth((t - lands + 0.4) / 0.35))
                pose.add("base", "position", [0, curve(t, (0, -250), (lands, 0, "out")), 0])
            elif t < stands:
                pose = self.shown("descend", t - lands)
            elif t < end - 1.8:
                pose = self.shown("descend", 1.2).mixed(self.shown("slam", 0.0), (t - stands) / (end - 1.8 - stands))
            else:
                pose = self.shown("slam", t - end + 1.8)
            return pose

        out = record(self, end, at, backwards=True)
        out["glow"] = [[0, 0.4], [lands, 0.7], [4.2, 0.8], [4.35, 1.0], [end, 1.0]]
        return out

    def death(self):
        end = 5.4
        staff = Loose(self, "crosier", 2.2, (-16, -6, -12), rot([84, 30, 0]), 0.7)
        mask = Loose(self, "head", 3.7, (5, -22, -22), rot([-62, 24, 8]), 0.7, solid=["head"])

        def at(t):
            pose = self.begin()
            jolt = sum(math.exp(-7 * (t - s)) * math.sin(26 * (t - s)) * 5 for s in (0.0, 0.6, 1.0, 1.4, 1.8) if t >= s)
            falls = curve(t, (2.3, 0), (3.5, 1, "in"))
            pose.add("body", "position", [0, curve(t, (0, 0), (0.6, -3), (2.2, -2), (3.5, 20, "in")), 0])
            pose.add("chest", "rotation", [curve(t, (0, 0), (0.4, -10, "out"), (2.2, 4), (3.5, 30, "in")) + jolt, 0, jolt * 0.5])
            pose.add("head", "rotation", [curve(t, (0, 0), (0.4, 14, "out"), (2.2, 6), (3.4, 22)), 0, 0])
            for side, way in (("right", -1), ("left", 1)):
                pose.add(f"{side}_arm", "rotation", [curve(t, (0, 0), (0.5, -18, "out"), (2.0, -8), (3.2, 20)), 0, -way * curve(t, (0, 0), (0.5, 16, "out"), (2.2, 10), (3.2, 0))])
            for i, (colour, feathers, way) in enumerate(self.WINGS):  # one window after the other
                breaks = 0.6 + 0.4 * i
                for f in range(1, feathers + 1):
                    s = (t - breaks - 0.03 * f) / 0.34
                    if s > 0:
                        pose.add(f"wing_{colour}_{f}", "rotation", [0, 0, way * smooth(s) * (12 + 9 * f)])
                        pose.set(f"wing_{colour}_{f}", "scale", GONE * smooth(s * 1.2 - 0.2))
                pose.set(f"wing_{colour}", "scale", GONE * smooth((t - breaks - 0.3) / 0.25))  # with what held them
            pose.set("halo", "scale", GONE * smooth((t - 2.3) / 0.4))
            pose.set("clasp", "scale", GONE * smooth((t - 2.4) / 0.4))
            pose.set("orbit", "scale", GONE * smooth((t - 2.2) / 0.5))
            for n in ("skirt", "cloth_rf", "cloth_right", "cloth_lf", "cloth_left", "cloth_front", "train_1"):  # there was nothing in them
                pose.set(n, "scale", [0.28 * falls, -0.88 * falls, 0.28 * falls])
            gone = smooth((t - 3.7) / 0.7)
            if gone > 0:
                for n in ("right_arm", "left_arm", "right_pauldron", "left_pauldron", "skirt", "cloth_rf", "cloth_right", "cloth_lf", "cloth_left", "cloth_front", "train_1"):
                    pose.set(n, "scale", (1 + pose.get(n, "scale")) * max(1 - gone, 0.001) - 1)
                pose.set("body", "scale", GONE * min(0.99, smooth((t - 3.9) / 0.6)))
                pose.add("body", "position", [0, 4 * smooth((t - 3.9) / 0.6), 0])
            for piece in (staff, mask):
                where = piece.step(pose, t)
                if where is not None:
                    left = max(1 - smooth((t - (4.3 if piece is staff else 4.8)) / 0.5), 0.001)
                    size = np.linalg.norm(np.linalg.inv(pose.world(self.rig.parent[piece.name]))[:3, 0])  # whatever it hung on is gone, it is not
                    pose.place(piece.name, where, self.rig.turn[piece.name] + self.last.get(piece.name, "rotation"))
                    pose.set(piece.name, "scale", np.ones(3) * (size * left - 1))
            return pose

        out = record(self, end, at)
        out["glow"] = [[0, 1.0], [0.3, 0.6], [1.8, 0.5], [2.4, 0.3], [3.6, 0.15], [4.8, 0.0]]
        return out


class LightEater(Actor):
    """The master of the palace without lights. He rises out of a pool of darkness and draws the last light of the hall into the mouth in his
    belly. In the end, still on his knees, he cannot hold what he has eaten: it bursts out of him, and his own mouth draws him in. Only the
    crowned mask is left lying there."""

    def __init__(self):
        super().__init__("light_eater")

    def shown(self, animation, t):
        pose = self.rig.played(animation, t)
        for n in self.rig.effects:
            if not np.any(pose.get(n, "scale")):
                pose.set(n, "scale", GONE)
        return pose

    def spawn(self):
        rises, eats, end = 1.6, 2.6, 5.0  # his own two motions, one after the other

        def at(t):
            if t < rises:  # only the pool he will rise from, which grows
                pose = self.shown("vanish", 1.0)
                pose.set("base", "scale", GONE)
                return pose
            return self.shown("appear", t - rises) if t < eats else self.shown("devour", t - eats)

        out = record(self, end, at, backwards=True)
        out["glow"] = [[0, 1.0], [end, 1.0]]
        return out

    def death(self):
        rears, empties, eaten, end = 1.4, 2.0, 3.1, 5.4
        mask = Loose(self, "head", eaten + 0.25, (3, -30, -34), rot([-70, 18, 10]), 0.7, solid=["head"])

        def at(t):
            pose = self.shown("exposed", t)
            shakes = curve(t, (0, 0), (1.2, 1), (rears + 0.2, 0))
            pose.add("chest", "rotation", [shakes * 3 * math.sin(31 * t), shakes * 2 * math.sin(23 * t), 0])
            if t > rears:  # thrown back, everything he ate leaves him
                pose = pose.mixed(self.shown("burned", 0.24 + min(t - rears, 0.45) * 0.8), smooth((t - rears) / 0.22))
                pose.add("chest", "rotation", [2.5 * math.sin(29 * t) * (1 - smooth((t - empties) / 1.0)), 0, 0])
            if t > empties + 0.6:
                pose = pose.mixed(self.shown("devour", 1.2 + (t - empties - 0.6) * 0.45), smooth((t - empties - 0.6) / 0.5))
                if t < eaten - 0.1:
                    for i in (1, 2, 3):
                        pose.set(f"fx_pull_{i}", "scale", GONE)
            light = curve(t, (0, 0), (0.9, 0.25), (rears, 0.55, "in"), (rears + 0.25, 0.8, "out"), (eaten, -0.97))
            pose.set("belly_light", "scale", np.ones(3) * light)
            left = max(1 - smooth((t - eaten - 0.2) / 0.95), 0.02)
            pose.set("base", "scale", np.ones(3) * (left - 1))
            pose.add("base", "position", [0, -20 * (1 - left), 0])  # into the mouth, not into the floor
            where = mask.step(pose, t)
            if where is not None:
                stays = max(1 - smooth((t - 4.75) / 0.5), 0.001)
                size = np.linalg.norm(np.linalg.inv(pose.world(self.rig.parent["head"]))[:3, 0])  # whatever it hung on is gone, it is not
                pose.place("head", where, self.rig.turn["head"] + self.last.get("head", "rotation"))
                pose.set("head", "scale", np.ones(3) * (size * stays - 1))
            if t > eaten + 1.15:  # nothing is left of the rest
                for n in self.rig.effects:
                    pose.set(n, "scale", GONE)
            return pose

        out = record(self, end, at)
        out["glow"] = [[0, 1.0], [end, 1.0]]
        return out


class StormSoldier:
    """Rushes past somebody: low behind the raised sword until 0.5, the cut in full run until 0.7. It is its own cut, played slower."""

    def __init__(self):
        self.rig = Rig("storm_soldier")
        self.rest = self.last = self.rig.played("idle", 0.0)

    def dash(self):
        def at(t):
            pose = self.rig.played("attack", float(curve(t, (0, 0, "linear"), (0.38, 0.22, "linear"), (0.5, 0.29, "linear"), (0.6, 0.36, "linear"), (0.7, 0.42, "linear"), (0.85, 0.5, "linear"), (1.1, 0.8, "linear"))))
            apart = float(curve(t, (0, 0), (0.3, 26), (0.5, 30), (0.56, 52), (0.72, 52), (0.9, 30), (1.1, 0)))
            low = 8 * (1 - math.cos(math.radians(apart)))
            lean = float(curve(t, (0, 0), (0.35, 14), (0.5, 18), (0.57, 40), (0.7, 36), (0.9, 14), (1.1, 0)))
            legs = 1 - min(1.0, apart / 20)
            for n, way in (("right_leg", 1), ("left_leg", -1)):
                pose.set(n, "rotation", pose.get(n, "rotation") * legs + [way * apart, 0, 0])
            shift(pose, ("body", "right_leg", "left_leg"), [0, low, 0])
            pose.add("body", "rotation", [lean, 0, 0])
            pose.add("head", "rotation", [-lean * 0.8, 0, 0])
            for n in ("cloth_front", "cloth_back"):
                pose.add(n, "rotation", [-lean if n == "cloth_front" else lean * 0.6, 0, 0])
            return pose

        return record(self, 1.1, at)


def main():
    os.makedirs(f"{ASSETS}/monster_animations", exist_ok=True)
    # python3 tools/gen_boss_animations.py ocean_leviathan  makes only that one's
    for boss in (King, Colossus, ForgeKing, Leviathan, StormLord, StormSoldier, Reaper, AbyssLord, Regent, Pharaoh, Sovereign, Gaoler, Archbishop, LightEater):
        boss = boss()
        if len(sys.argv) > 1 and boss.rig.name not in sys.argv[1:]:
            continue
        animations = {}
        for name in ("spawn", "death", "dash", "flurry"):
            if hasattr(boss, name):
                boss.last = boss.rest.copy()
                animations[name] = getattr(boss, name)()
        path = f"{ASSETS}/monster_animations/{boss.rig.name}.json"
        with open(path, "w", encoding="utf-8") as f:
            json.dump({"animations": animations}, f, separators=(",", ":"))
            f.write("\n")
        print(os.path.relpath(path, ROOT), os.path.getsize(path) // 1024, "KB", {n: a["length"] for n, a in animations.items()})


if __name__ == "__main__":
    main()
