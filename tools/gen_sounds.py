#!/usr/bin/env python3
"""
Makes all sound effects of the mod: sounds/*.ogg, sounds.json, the subtitles, and sound_index.json, which tells the mod
which sounds there are and how many ticks a warning takes. The recipes are in tools/sounds. See docs/SOUND_DESIGN.md.

  tools/gen_sounds.py [part of a name]   only those (the lists are always written in full)
"""
import json, os, subprocess, sys, zlib
from multiprocessing import Pool

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, "sounds"))
import numpy as np
import kit, keen
from book import SOUNDS, LOUD
import thunder_sword, weapons, skills, clockwork_regent, stone_guards, bosses_first, bosses_middle, bosses_last, families, monster_moves, abyss_deep, void_king  # noqa: F401  they fill the book

ASSETS = os.path.join(HERE, "../src/main/resources/assets/delversrealm")


def file_of(name, v):
    return name.replace(".", "/") + (f"_{v + 1}" if SOUNDS[name]["variants"] > 1 else "")


def make(job):
    name, v = job
    s = SOUNDS[name]
    kit.seed(zlib.crc32(f"{name}#{v}".encode()))
    exact = s["ticks"] * 0.05 if s["ticks"] and not name.endswith(".swing") else None
    if s["clear"]:
        x = keen.clear(s["make"](v), s["kind"], exact, not s["natural"])
    elif isinstance(s["kind"], str):
        x = kit.finish(s["make"](v), LOUD[s["kind"]], exact)
    else:
        x = kit.finish(s["make"](v), s["kind"], exact, 0.89, kit.loudest, 0.012) if s["natural"] else kit.finish(kit.carry(kit.unit(s["make"](v))), s["kind"], exact, 0.84, kit.loudest)
    path = os.path.join(ASSETS, "sounds", file_of(name, v) + ".ogg")
    os.makedirs(os.path.dirname(path), exist_ok=True)
    subprocess.run(["ffmpeg", "-v", "error", "-y", "-f", "f32le", "-ar", str(kit.SR), "-ac", "1", "-i", "-", "-map_metadata", "-1",
                    "-fflags", "+bitexact", "-flags:a", "+bitexact", "-c:a", "libvorbis", "-q:a", "6" if s["clear"] else "4", path], input=x.astype(np.float32).tobytes(), check=True)
    return name, v, len(x) / kit.SR, kit.loudness(x)


def lists():
    sounds, index = {}, {}
    for name in sorted(SOUNDS):
        s = SOUNDS[name]
        sounds[name] = {"subtitle": "subtitles.delversrealm." + name, "sounds": ["delversrealm:" + file_of(name, v) for v in range(s["variants"])]}
        index[name] = s["ticks"]
    write(os.path.join(ASSETS, "sounds.json"), sounds)
    write(os.path.join(ASSETS, "../../delversrealm_sounds.json"), index)
    for lang in ("ja", "en"):
        path = os.path.join(ASSETS, "lang", {"ja": "ja_jp", "en": "en_us"}[lang] + ".json")
        words = {k: t for k, t in json.load(open(path, encoding="utf-8")).items() if not k.startswith("subtitles.delversrealm.")}
        words.update({"subtitles.delversrealm." + name: SOUNDS[name][lang] for name in sorted(SOUNDS)})
        write(path, words)
    kept = {file_of(name, v) + ".ogg" for name in SOUNDS for v in range(SOUNDS[name]["variants"])}
    base = os.path.join(ASSETS, "sounds")
    for folder, _, files in os.walk(base):
        for f in files:
            if os.path.relpath(os.path.join(folder, f), base) not in kept:
                os.remove(os.path.join(folder, f))


def write(path, what):
    with open(path, "w", encoding="utf-8") as out:
        json.dump(what, out, ensure_ascii=False, indent="\t")
        out.write("\n")


if __name__ == "__main__":
    part = sys.argv[1] if len(sys.argv) > 1 else ""
    jobs = [(name, v) for name in SOUNDS if part in name for v in range(SOUNDS[name]["variants"])]
    with Pool() as pool:
        for name, v, sec, loud in pool.imap(make, jobs):
            print(f"{name:42} {v + 1}  {sec:5.2f}s {loud:6.1f}dB")
    lists()
