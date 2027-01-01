"""Discover using only eligibility and file metadata. Never tune the split on poses."""
import hashlib
import json
import re
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[3]
JAR = ROOT / "local/cobblemon.jar"
DOC = ROOT / "docs/experiments/surf-retargeting"
RES = ROOT / "src/main/resources"
ART = RES / "assets/companions/bedrock/animations"
BASE = "assets/cobblemon/bedrock/pokemon/"
SEED = "surf-15-v1"
QUOTAS = {"biped": (6, 2), "quadruped": (4, 2), "floating": (3, 1), "serpentine": (1, 1)}


def digest(data):
    return hashlib.sha256(data).hexdigest()


def authored():
    for path in ART.glob("companions_*.animation.json"):
        group = path.name.split(".")[0]
        if group != "companions_surf" and f"animation.{group}.surf" in json.loads(path.read_text())["animations"]:
            yield group.removeprefix("companions_")


def discover():
    shapes = {name: path.stem for path in (RES / "data/companions/companions/motion").glob("*.txt")
              for name in path.read_text().split()}
    overrides = set(authored())
    pools = {k: [] for k in QUOTAS}
    with zipfile.ZipFile(JAR) as pack:
        files = set(pack.namelist())
        for path in sorted(files):
            if not path.startswith("data/cobblemon/species/") or not path.endswith(".json"):
                continue
            info = json.loads(pack.read(path))
            species = Path(path).stem
            if not info.get("implemented") or species in overrides or info.get("forms"):
                continue
            if not any(m.endswith(":surf") for m in info.get("moves", [])):
                continue
            folder = f"{info['nationalPokedexNumber']:04d}_{species}"
            model = BASE + f"models/{folder}/{species}.geo.json"
            animation = BASE + f"animations/{folder}/{species}.animation.json"
            texture = f"assets/cobblemon/textures/pokemon/{folder}/{species}.png"
            if not {model, animation, texture} <= files:
                continue
            if sum(p.startswith(BASE + f"models/{folder}/") and p.endswith(".geo.json") for p in files) != 1:
                continue
            family = shapes.get(species, "biped")
            if family in pools and re.fullmatch("[a-z0-9]+", species):
                pools[family].append(folder)
    rows = []
    for family, (dev, test) in QUOTAS.items():
        pool = sorted(pools[family], key=lambda x: digest((SEED+x).encode()))
        if len(pool) < dev + test:
            raise ValueError(f"{family}: only {len(pool)} candidates")
        for i, folder in enumerate(pool[:dev+test]):
            rows.append(dict(folder=folder, family=family, split="dev" if i < dev else "test"))
    return dict(seed=SEED, jar=digest(JAR.read_bytes()), controls=sorted(overrides), rows=rows)


if __name__ == "__main__":
    print(json.dumps(discover(), indent=2))
