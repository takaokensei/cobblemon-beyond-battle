"""Film selected field moves with the disposable Minecraft client. No auto-publication."""
import argparse
import json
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


def check_queue(pairs, reviews):
    if not 1 <= len(pairs) <= 4:
        raise ValueError("Select one to four pairs")
    for pair in pairs:
        history = reviews.get(pair, [])
        if history and (history[-1]["status"] != "redo" or len(history) >= 3):
            raise RuntimeError(f"Check {pair} in {LEDGER} before another attempt")


def save_attempts(reviews, pairs, build, text, error=None):
    for pair in pairs:
        if f"FLAME scene {pair}" not in text:
            continue  # A startup failure is not a cast.
        history = reviews.setdefault(pair, [])
        status = ("blocked" if len(history) >= 2 else "redo") if error else "pending"
        history.append(dict(build=build, status=status, reason=error or "Awaiting visual review"))
    tmp = LEDGER.with_suffix(".tmp")
    tmp.write_text(json.dumps(reviews, indent=2) + "\n")
    tmp.replace(LEDGER)


def frame_count(pair):
    # Leave room for long airborne particles and the partner's initial turn.
    return 160 if pair.endswith(("-thunder", "-dracometeor")) else 120


def framing(pairs):
    """Pick depth and focus height in blocks. Stay inside the trainer's 16-block reach."""
    moves = read("moves-index")
    views = {}
    with zipfile.ZipFile(JAR) as jar:
        species = {Path(n).stem: n for n in jar.namelist() if n.startswith("data/cobblemon/species/")}
        for pair in pairs:
            actor, move = pair.split("-")
            data = json.loads(jar.read(species[actor]))
            box = data["hitbox"]
            size = max(box["height"], box["width"], data["height"] / 10)
            depth = min(12, 5 + size)
            focus = min(3, max(1, size * .55))
            if move in ("dracometeor", "thunder", "blizzard", "eruption"):
                depth, focus = (15, 13) if move == "thunder" else (14, 9)
            elif moves[move]["family"] in ("wave", "beam", "bolt") or move == "surf":
                depth = max(9, depth)
            views["MOVE_LAB_VIEW_" + pair.replace("-", "_")] = f"{depth},{focus},{frame_count(pair)}"
    return views


def validate(text, pairs):
    parts = re.split(r"FLAME scene ([a-z0-9_-]+)", text)
    if parts[1::2] != pairs or "FLAME finished" not in parts[-1]:
        raise RuntimeError("Incomplete or unexpected scenes")
    for pair, part in zip(pairs, parts[2::2]):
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
                    "-vf", "scale=960:540", "-an", "-c:v", "libx264", "-crf", "19",
                    "-pix_fmt", "yuv420p", "-movflags", "+faststart", str(output)], check=True)
    print("Review the order, body, impact and recovery before publishing", output)


def record(pairs):
    reviews = json.loads(LEDGER.read_text())
    check_queue(pairs, reviews)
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
        text = log.read_text(errors="replace")
        validate(text, pairs)
        for pair in pairs:
            encode(temp / "run/screenshots", pair, temp)
    except (subprocess.SubprocessError, RuntimeError) as exc:
        reason = str(exc).replace(str(temp), "<disposable>") if isinstance(exc, RuntimeError) else type(exc).__name__
        save_attempts(reviews, pairs, build, log.read_text(errors="replace"), "Batch failed: " + reason)
        raise
    save_attempts(reviews, pairs, build, text)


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
    pairs = [k for k in keys if k not in published] if args.missing else list(dict.fromkeys(args.pairs))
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
