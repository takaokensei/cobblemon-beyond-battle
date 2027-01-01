"""Film selected field moves with the disposable Minecraft client. No auto-publication."""
import argparse
import json
import math
import os
import re
import zipfile
from pathlib import Path
import subprocess
import sys

from catalog import JAR, ROOT, SITE, catalog, read

sys.path.insert(0, str(ROOT / "tools"))
import lab


LEDGER = Path(__file__).with_name("reviews.json")


# History length at the owner's camera reset, and additional casts authorized.
RETAKES = {
    "blastoise-surf": (3, 3), "dragonite-hyperbeam": (3, 3),
    "eevee-quickattack": (2, 3), "gyarados-hydropump": (2, 3),
    "breloom-drainpunch": (2, 3), "greninja-watershuriken": (3, 1),
    "dragonite-dracometeor": (3, 1), "zapdos-thunder": (3, 1),
}


def eligible(pair, reviews):
    history = reviews.get(pair, [])
    start, budget = RETAKES.get(pair, (0, 3))
    return len(history) < start + budget and (
        not history or len(history) == start or history[-1]["status"] == "redo")


def check_queue(pairs, reviews):
    if not 1 <= len(pairs) <= 4 or len(set(pairs)) != len(pairs):
        raise ValueError("Select one to four distinct pairs")
    for pair in pairs:
        if not eligible(pair, reviews):
            raise RuntimeError(f"Check {pair} in {LEDGER} before another attempt")


def save_attempt(reviews, pair, build, error=None):
    history = reviews.setdefault(pair, [])
    entry = dict(build=build, status="redo" if error else "pending",
                 reason=error or "Awaiting visual review")
    history.append(entry)
    if error and not eligible(pair, reviews):
        entry["status"] = "blocked"
    tmp = LEDGER.with_suffix(".tmp")
    tmp.write_text(json.dumps(reviews, indent=2) + "\n")
    tmp.replace(LEDGER)


def frame_count(pair):
    # Leave room for long airborne particles and the partner's initial turn.
    if pair.endswith(("-dracometeor", "-willowisp")):
        return 200
    return 160 if pair.endswith("-thunder") else 120


def camera(actor, move, box, length, family):
    """Fit a 16:9 frustum around the body, husk and main effect in blocks."""
    sky = {
        "thunder": 26, "dracometeor": 18, "blizzard": 7, "eruption": 12,
        "lavaplume": 9, "pyroball": 5.5, "horndrill": 6, "seismictoss": 14,
        "rockslide": 9,
    }.get(move)
    close = move in ("quickattack", "drainpunch") or family in ("claws", "punch", "teeth", "dash")
    large = actor in ("moltres", "flygon", "aggron", "charizard")
    depth = 14 if sky else 9
    offset = 1.8 if move == "surf" else -2 if close else -.6
    rise = 3 if close else 0
    actor_x = -2.45

    # Project near corners, allowing for tails during turns and raised props.
    radius = max(box["width"] * .65, length * (.95 if actor == "gyarados" else .5))
    spread = 1.65 if family in ("wave", "beam", "bolt") or move == "surf" else .85
    height = max(2.2, box["height"] * 1.15, sky or 2 * spread)
    if actor in ("dragonite", "volcarona", "ninetales", "slowbro", "mamoswine"):
        radius = max(radius, 3.2)
    if large or actor == "articuno":
        radius = max(radius, 5)
    if large:
        height = max(height, 6.5)
    if large or actor == "gyarados":
        offset = 2

    # Species-specific clearance observed in the disposable client.
    if actor in ("eevee", "garchomp", "furret"):
        offset = .5
    if actor == "tinkaton":
        offset, radius, height, spread = -.6, 5, 6, 3
    elif actor == "walrein":
        offset, rise, depth = -3.5, 5, 11
    elif actor == "mamoswine":
        offset, rise = 1, 0
    elif actor == "grimmsnarl":
        radius, height = 5, max(height, 7)
    elif actor == "furret":
        radius, rise, depth = 5, 1, 13
    elif actor in ("hypno", "talonflame"):
        depth, offset = 6, -.3
    elif actor in ("mimikyu", "sandslash"):
        depth, offset, rise = 6, -.5, 0
    elif actor in ("kirlia", "clefairy"):
        depth, offset, actor_x = 5, -.4, -.45
        if actor == "clefairy":
            rise = 0
    elif actor == "pikachu":
        depth, offset, actor_x, rise = 6, -.8, -1.2, 2
    elif actor == "unown":
        depth, offset, actor_x = 5, 3, -.8

    # Frame the move itself. Screens disappear edge-on, and ground effects
    # need room above the actor as well as between the two subjects.
    if move in ("sing", "leer", "growl", "kinesis"):
        depth, offset, actor_x = 5, -.3, .55
        if move == "leer":
            rise = 3
    elif move == "doubleteam":
        rise = 2
    elif move in ("lightscreen", "reflect"):
        depth, offset, actor_x = 5, 1.5, .5
    elif move == "mudsport":
        height, radius, actor_x = 4.3, 2.8, -.8
    elif move in ("watersport", "bulldoze"):
        radius, height = max(radius, 3.5), max(height, 5)
    elif move == "present":
        actor_x = -.7
    elif move == "surf" and actor in ("totodile", "dewpider", "mew", "skrelp", "surskit", "kabuto"):
        depth, offset, actor_x = 6, -.5, -1.8
    eye = rise + 1.62
    left = (actor_x - radius) / (depth + offset)
    right = (2.5 + spread) / depth
    yaw = (math.atan(left) + math.atan(right)) / 2
    half = math.atan(right) - yaw
    near = min(depth, depth + offset)
    low, high = math.atan(-eye / near), math.atan((height - eye) / near)
    pitch = (low + high) / 2
    # Minecraft takes vertical FOV. Aim for 70% width, reserving 15% vertically.
    tangent = max(math.tan(half) / (16/9 * .70), math.tan(high - pitch) / .85)
    fov = max(30, min(110, math.ceil(math.degrees(2 * math.atan(tangent)))))
    return depth, eye + depth * math.tan(pitch), fov, depth * math.tan(yaw), offset, rise, actor_x


def framing(pairs):
    moves = read("moves-index")
    views = {}
    with zipfile.ZipFile(JAR) as jar:
        species = {Path(n).stem: n for n in jar.namelist() if n.startswith("data/cobblemon/species/")}
        for pair in pairs:
            actor, move = pair.split("-")
            data = json.loads(jar.read(species[actor]))
            view = camera(actor, move, data["hitbox"], data["height"] / 10, moves[move]["family"])
            key = "MOVE_LAB_VIEW_" + pair.replace("-", "_")
            views[key] = ",".join(map(str, (*view, frame_count(pair))))
    return views


def validate(text, pairs):
    parts = re.split(r"FLAME scene ([a-z0-9_-]+)", text)
    if parts[1::2] != pairs or "FLAME finished" not in parts[-1]:
        raise RuntimeError("Incomplete or unexpected scenes")
    for pair, part in zip(pairs, parts[2::2]):
        validate_scene(pair, part)


def validate_scene(pair, part):
    move = pair.split("-")[1]
    events = re.findall(r"FieldLab (\S+) event=(\S+) (.*)", part)
    if len({event[0] for event in events}) != 1:
        raise RuntimeError(f"{pair}: missing or mixed sessions")
    kinds = [kind for _, kind, _ in events]
    # Session can log the initial approach destination before announcing the move.
    if (kinds.count("begin") != 1 or "FIRE" not in kinds or
            kinds.index("begin") >= kinds.index("FIRE") or
            not re.search(rf"\bmove={move}\b", events[kinds.index("begin")][2]) or
            kinds.count("end") != 1 or kinds[-1] != "end" or
            not events[-1][2].strip().endswith("phase=DONE fim") or
            any("cancel" in kind.lower() for kind in kinds)):
        raise RuntimeError(f"{pair}: wrong, canceled or unfinished order")
    for _, kind, detail in events:
        if kind == "contact" and not re.search(rf"phase=FIRE {move}\b", detail):
            raise RuntimeError(f"{pair}: unexpected contact")


def encode(shots, pair, out):
    frames = [shots / f"flame_{pair}_{i:03d}.png" for i in range(1, frame_count(pair) + 1)]
    for frame in frames:
        if not frame.is_file() or not frame.stat().st_size:
            raise RuntimeError(f"Missing frame {frame}")
    output = out / f"{pair}.mp4"
    subprocess.run(["ffmpeg", "-loglevel", "error", "-xerror", "-n", "-framerate", "20", "-start_number", "1",
                    "-i", str(shots / f"flame_{pair}_%03d.png"), "-frames:v", str(len(frames)),
                    "-vf", "scale=960:540", "-an", "-c:v", "libx264", "-preset", "slow", "-crf", "23",
                    "-pix_fmt", "yuv420p", "-movflags", "+faststart", str(output)], check=True)
    print("Review the order, body, impact and recovery before publishing", output)


def collect(temp, reviews, pairs, build, text, interrupted=False):
    """Salvage completed takes even when a later scene or the client fails."""
    parts = re.split(r"FLAME scene ([a-z0-9_-]+)", text)
    names = parts[1::2]
    failures = []
    for pair in pairs:
        if names.count(pair) != 1:
            failures.append(f"{pair}: missing or ambiguous scene")
            continue
        i = names.index(pair)
        part = parts[2*i+2]
        closed = i+1 < len(names) or "FLAME finished" in part
        shots = temp / "run/screenshots"
        if not closed and (not interrupted or not all(
                (shots / f"flame_{pair}_{j:03d}.png").is_file()
                for j in range(1, frame_count(pair)+1))):
            failures.append(f"{pair}: interrupted capture")
            continue
        # An overloaded server can still be executing the order after the
        # client took every frame. Do not charge the pair for this lost take.
        final_shot = f"FLAME_SHOT flame_{pair}_{frame_count(pair):03d}.png"
        if ("Can't keep up!" in part and final_shot in part and
                "event=end " not in part.split(final_shot, 1)[0]):
            failures.append(f"{pair}: server stalled before recovery")
            continue
        try:
            validate_scene(pair, part)
        except RuntimeError as exc:
            if closed:
                save_attempt(reviews, pair, build, str(exc))
            failures.append(str(exc))
            continue
        try:
            encode(shots, pair, temp)
        except (OSError, subprocess.SubprocessError, RuntimeError) as exc:
            # Missing frames, disk and encoder failures say nothing about the cast.
            failures.append(f"{pair}: {exc}")
            continue
        save_attempt(reviews, pair, build)
    return failures


def record(pairs):
    check_queue(pairs, json.loads(LEDGER.read_text()))
    build = subprocess.check_output(["git", "rev-parse", "HEAD"], cwd=ROOT, text=True).strip()
    temp = lab.run("probe")
    env = dict(os.environ, MOVE_LAB_CASTS=",".join(pairs), **framing(pairs))
    for name in ("HYDRO_PROBE", "THUNDER_PROBE", "THUNDER_HOLD"):
        env.pop(name, None)
    gradle = ["cmd", "/c", "gradlew.bat"] if os.name == "nt" else ["bash", "gradlew"]
    log = temp / "replays.log"
    print("Capture log", log, flush=True)
    try:
        with log.open("wb") as stream:
            subprocess.run([*gradle, "flameClient", "-PprobeDir="+str(temp)], env=env, cwd=ROOT,
                           stdout=stream, stderr=subprocess.STDOUT, timeout=600, check=True)
    except (subprocess.SubprocessError, OSError):
        collect(temp, json.loads(LEDGER.read_text()), pairs, build, log.read_text(errors="replace"), interrupted=True)
        raise
    # Preserve decisions on earlier takes made while this client was running.
    errors = collect(temp, json.loads(LEDGER.read_text()), pairs, build, log.read_text(errors="replace"))
    if errors:
        raise RuntimeError("\n".join(errors))


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("pairs", nargs="*", help="actor-move, or all missing pairs with --missing")
    parser.add_argument("--missing", action="store_true")
    parser.add_argument("--plan", action="store_true", help="List batches without launching Minecraft")
    args = parser.parse_args()
    keys = [f"{r['actor']}-{r['move']}" for r in catalog() if r["registered"]]
    published = json.loads((SITE / "recordings.js").read_text().split("=", 1)[1].strip().rstrip(";"))
    if args.missing == bool(args.pairs):
        parser.error("Specify either pairs or --missing")
    reviews = json.loads(LEDGER.read_text())
    pairs = [k for k in keys if k not in published and eligible(k, reviews)] if args.missing else list(dict.fromkeys(args.pairs))
    for pair in pairs:
        if pair not in keys:
            parser.error(f"Unknown or unregistered pair {pair}")
    if not args.plan and len(pairs) > 4:
        parser.error("Review one batch at a time. Choose up to four pairs from --missing --plan.")
    for i in range(0, len(pairs), 4):
        batch = pairs[i:i+4]
        print(*batch, flush=True)
        if not args.plan:
            record(batch)


if __name__ == "__main__":
    main()
