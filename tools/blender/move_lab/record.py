"""Film selected field moves with the disposable Minecraft client. No auto-publication."""
import argparse
import json
import os
from pathlib import Path
import subprocess
import sys

from catalog import ROOT, SITE, catalog

sys.path.insert(0, str(ROOT / "tools"))
import lab


def encode(shots, pair, out):
    frames = [shots / f"flame_{pair}_{i:03d}.png" for i in range(1, 121)]
    for frame in frames:
        if not frame.is_file() or not frame.stat().st_size:
            raise RuntimeError(f"Missing frame {frame}")
    output = out / f"{pair}.mp4"
    subprocess.run(["ffmpeg", "-loglevel", "error", "-n", "-framerate", "20", "-start_number", "1",
                    "-i", str(shots / f"flame_{pair}_%03d.png"), "-frames:v", "120",
                    "-vf", "scale=960:-2", "-an", "-c:v", "libx264", "-crf", "19",
                    "-pix_fmt", "yuv420p", "-movflags", "+faststart", str(output)], check=True)
    print("Review the order, body, impact and recovery before publishing", output)


def record(pairs):
    temp = lab.run("probe")
    env = dict(os.environ, MOVE_LAB_CASTS=",".join(pairs))
    for name in ("HYDRO_PROBE", "THUNDER_PROBE", "THUNDER_HOLD"):
        env.pop(name, None)
    gradle = ["cmd", "/c", "gradlew.bat"] if os.name == "nt" else ["bash", "gradlew"]
    log = temp / "replays.log"
    print("Capture log", log, flush=True)
    with log.open("wb") as stream:
        subprocess.run([*gradle, "flameClient", "-PprobeDir="+str(temp)], env=env, cwd=ROOT,
                       stdout=stream, stderr=subprocess.STDOUT, timeout=600)
    text = log.read_text(errors="replace")
    if "FLAME finished" not in text:
        raise RuntimeError(f"Incomplete client session. Inspect {log}")
    for pair in pairs:
        if f"FLAME scene {pair}" not in text:
            raise RuntimeError(f"Scene {pair} missing in {log}")
        encode(temp / "run/screenshots", pair, temp)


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
    for i in range(0, len(pairs), 4):
        batch = pairs[i:i+4]
        print(*batch, flush=True)
        if not args.plan:
            record(batch)


if __name__ == "__main__":
    main()
