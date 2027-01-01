"""bottle.py <resources made by ../../twist/tools/oil.py> <folder>: the same bottle for this mod. Build with OIL=<folder> to have it instead of the drawn one. The picture is not kept here."""
import json, shutil, sys
from pathlib import Path

come, go = Path(sys.argv[1]) / "assets/twist", Path(sys.argv[2]) / "assets/babyoil"
for kind in ("models/block", "models/item", "textures/block"):
    (go / kind).mkdir(parents=True, exist_ok=True)
    for file in (come / kind).glob("baby_oil*"):
        if file.suffix == ".json":
            (go / kind / file.name).write_text(json.dumps(json.loads(file.read_text().replace("twist:", "babyoil:")) | {"gui_light": "front"}))
        else:
            shutil.copy(file, go / kind / file.name)
