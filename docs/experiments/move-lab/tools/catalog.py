"""Deterministic queue order, followed by uncovered field moves."""
import json
import re
from pathlib import Path

ROOT = Path(__file__).resolve().parents[3]
SITE = ROOT / "wiki/public/move-lab"
OUT = ROOT / "build/lab"
JAR = ROOT / "local/cobblemon.jar"
ART = ROOT / "src/main/resources/assets/companions/bedrock/animations"
ROAD = "surf waterfall earthquake hyperbeam aurasphere moonblast xscissor".split()
EXTRA = {"earthquake":("Ground",1.,1.), "aurasphere":("Fighting",1.07,1.5),
         "moonblast":("Fairy",1.18,1.62), "xscissor":("Bug",.86,1.12)}
# Stable source list. Never overwrite an authored resource in the checkout.
AUTHORED = set("lapras.surf blastoise.surf gyarados.waterfall golem.earthquake dragonite.hyperbeam lucario.aurasphere charizard.flamethrower golem.rockslide garchomp.bulldoze blastoise.hydropump pikachu.thunderbolt gengar.shadowball lapras.icebeam".split())


def read(name):
    return json.loads((ROOT / f"wiki/src/data/{name}.json").read_text())


def catalog():
    index, types = read("moves-index"),read("move-types")
    rows = []
    seen = set()

    def add(species, move, group, impact=None):
        actor = species.lower()
        if (actor,move) in seen:
            return
        seen.add((actor,move))
        if move in EXTRA:
            kind,release,hit = EXTRA[move]
        else:
            m = index[move]
            kind,release,hit = types[move],m["release"],m["hit"]
        hit = impact or hit
        # Very short or simultaneous casts need an anticipation and a visible
        # projectile flight on the turntable. Preserve queue contact times.
        hit = max(.55, hit)
        release = min(hit, max(.24,release))
        rows.append(dict(actor=actor,move=move,group=group,type=kind,release=release,hit=hit,
                         registered=move in index,authored=actor+"."+move in AUTHORED))

    def queue(name):
        for line in (ROOT/f"docs/queue/{name}.md").read_text().splitlines():
            if line.startswith("| ") and "ai/" in line:
                yield [part.strip().strip(chr(96)) for part in line.split("|")[1:-1]]

    for label,move,*_ in sorted(queue("moves"),key=lambda x: ROAD.index(x[1]) if x[1] in ROAD else 99):
        for actor in label.split(", "):
            add(actor,move,"roadmap" if move in ROAD else "signature")
    for label,move,branch,impact,*_ in queue("strikes"):
        add(label.split(" (")[0],move,"strike",float(impact))
    for pair in sorted(AUTHORED):
        add(*pair.split("."),"field")
    choices = {key.split("/")[0]:key.split("/")[1] for key in read("cast-bounds")}
    choices.update({m:r["id"] for m,r in read("battle").items()})
    choices.update(hiddenpower="unown",spore="breloom",powder="vivillon",bulletpunch="scizor",
                   disarmingvoice="sylveon")
    for m in sorted(set(index)-{r["move"] for r in rows}):
        add(choices[m],m,"field")
    for actor in json.loads(Path(__file__).with_name("surf.json").read_text()):
        add(actor,"surf","pilot")
    return rows


if __name__=="__main__":
    print(json.dumps(catalog(),indent=2))
