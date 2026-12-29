"""Film Mewtwo's Psychic by day, at night and with a cancel, in a disposable client."""
import subprocess
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import lab

if __name__ == "__main__":
    temp = lab.run("probe")
    log = temp / "film.log"
    with log.open("wb") as out:
        subprocess.run(["bash", "gradlew", "-I", "tools/psychic/scene.gradle", "psychicClient", "-PprobeDir=" + str(temp)],
                       cwd=lab.ROOT, stdout=out, stderr=subprocess.STDOUT, check=True, timeout=600)
    text = log.read_text(encoding="utf-8", errors="replace")
    if "PSY finished" not in text or text.count("phase=DONE fim") < 2:
        raise RuntimeError(f"Incomplete film. See {log}")
    if "official canceled move=psychic started=true" not in text.partition("PSY scene cancel")[2]:
        raise RuntimeError(f"Cancellation failed. See {log}")
    print("Pictures in", temp / "psychic-run/screenshots")
