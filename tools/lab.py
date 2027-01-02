"""Private, disposable test runner for the released intermediary JAR. Python 3.10+, Java 21."""
import argparse, hashlib, json, os, re, shutil, subprocess, tempfile, urllib.request, zipfile
import xml.etree.ElementTree as ET
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
LOCAL = ROOT / "local"
CACHE = Path(os.environ.get("GRADLE_USER_HOME", Path.home() / ".gradle")) / "caches" / "fabric-loom"
LOCK = json.loads((ROOT / "reference/test-deps.json").read_text(encoding="utf8"))
VERSION = next(line.split("=", 1)[1].strip() for line in (ROOT / "gradle.properties").read_text().splitlines()
               if line.startswith("mod_version="))
JAR = ROOT / "build/libs" / f"companions-{VERSION}.jar"
CONFIGS = {"C1": "cobblestrike-common.toml", "C2": "fightorflight.json5"}

def config(profile):
    return ROOT / "profiles" / profile / "config" / CONFIGS[profile]

def fetch(group, name):
    item = LOCK[group][name]
    dst = LOCAL / name
    if not dst.exists():
        tmp = dst.with_suffix(".part")
        print("Fetching", name, flush=True)
        with urllib.request.urlopen(item["url"], timeout=150) as src, tmp.open("wb") as out:
            shutil.copyfileobj(src, out)
        if hashlib.sha512(tmp.read_bytes()).hexdigest() != item["sha512"]:
            raise RuntimeError("SHA-512 mismatch in " + str(tmp))
        tmp.replace(dst)
    if hashlib.sha512(dst.read_bytes()).hexdigest() != item["sha512"]:
        raise RuntimeError("The local copy differs from the manifest. Check " + str(dst))
    return dst

def java(name):
    if "JAVA_HOME" in os.environ:
        return str(Path(os.environ["JAVA_HOME"]) / "bin" / (name + (".exe" if os.name == "nt" else "")))
    return name

def expected_gametests(src):
    """Count @GameTest (@class_6302) methods declared in the GameTest source folder."""
    total = 0
    for path in sorted(Path(src).glob("*.java")):
        text = path.read_text(encoding="utf8")
        code = re.sub(r"/\*.*?\*/|//[^\n]*", "", text, flags=re.S)
        total += len(re.findall(r"@class_6302\b", code))
    if total == 0:
        raise RuntimeError(f"No GameTest annotations found in {src}")
    return total

def tail_log(path, lines=40):
    """Return the last lines of a log file for immediate failure diagnostics."""
    p = Path(path)
    if not p.is_file():
        return f"(missing log: {p})"
    content = p.read_text(encoding="utf8", errors="replace").splitlines()
    return "\n".join(content[-lines:])

def check_client(temp):
    """Turns the probe's log and screenshots into pass or fail. It measures signals, not taste."""
    text = (temp/"client.log").read_text(encoding="utf8", errors="replace")
    def mouth_samples(log):
        return [float(dot) for dot in re.findall(r"FieldLab client phase=FIRE .*?mouthDot=(-?[\d.]+)", log)]
    first, _, repeat = text.partition("PROBE sending real DirectOrder TRIGGER_PRIMARY #2")
    first_fire, repeat_fire = mouth_samples(first), mouth_samples(repeat)
    fire = first_fire + repeat_fire
    # The animated mouth can just clear 0.85 even when the stationary body is still 75 degrees off.
    turns = [abs((float(body) - float(head) + 180) % 360 - 180) for body, head in
             re.findall(r"FieldLab client phase=FIRE .*?bodyYaw=(-?[\d.]+) headYaw=(-?[\d.]+)", repeat)]
    server = [(m[1], float(m[2]), int(m[3]), m[4]) for m in
              re.finditer(r"PROBE_SERVER .*?mon=(\w+) hp=([\d.]+) pp=(\d+) onFire=(\w+)", text)]
    sounds = re.findall(r"FieldAudio play=(\w+)", text)
    stages = re.findall(r"FieldAudio (?:play|stage)=(\w+)", first)
    resolved = re.findall(r"AUDIO_RESOLVED (\S+)", text)
    actor = "cobblemon:sounds/move/flamethrower/flamethrower_actor.ogg"
    target = "cobblemon:sounds/move/flamethrower/flamethrower_target.ogg"
    # On a slow machine the server can reach the target before the probe manages to cancel. Then that impact is right.
    late = "event=contact" in repeat.partition("PROBE sending real DirectOrder CANCEL")[0]
    heard = [actor, target, actor] + [target] * late
    after_cancel = text.partition("PROBE sending real DirectOrder CANCEL")[2]
    _, stopped, after_cancel = after_cancel.partition("FieldAudio disposed")
    shots = [p for p in (temp/"run/screenshots").glob("m2_*.png") if p.stat().st_size > 20_000]
    checks = {
        "client finished": "PROBE finished cleanly" in text,
        "animation, mesh, particles and sounds loaded": "clip=ready snowstorm=true soundsReady=true" in text,
        "jet leaves the animated mouth": "phase=FIRE" in text and "anchor=special" in text and "anchor=fallback" not in text,
        "mouth faces the target while firing": bool(fire) and min(fire) >= 0.85,
        "both casts have mouth samples": bool(first_fire and repeat_fire) and
            "PROBE_PHASE FIRE" in first and "PROBE_PHASE FIRE" in repeat,
        "repeat cast within body and head tolerances": len(turns) == len(repeat_fire) and
            bool(turns) and max(turns) <= 20 + 12,
        "sound order of the full cast": stages == ["actor", "ignite", "follow", "target", "detach", "fade"],
        "only official clips, no second impact": resolved == heard and
            sounds == ["target" if clip == target else "actor" for clip in heard],
        "cancel stops the active actor": "AUDIO_ACTOR active=true" in repeat and
            "AUDIO_ACTOR active=false" in text.partition("PROBE sending real DirectOrder CANCEL")[2],
        "nothing plays after cancel": bool(stopped) and "FieldAudio play=" not in after_cancel and
            "AUDIO_RESOLVED" not in after_cancel and "FieldAudio stage=fade" not in repeat,
        "health and PP unchanged, no fire": len(server) > 2 and
            len(set(server)) == len({s[0] for s in server}) and all(s[3] == "false" for s in server),
        "six screenshots": len(shots) == 6,
        "repeat cast before cancel": any(p.stat().st_size > 20_000
            for p in (temp/"run/screenshots").glob("aim_repeat.png")),
        "partner picked up and delivered one diamond": "PROBE_FETCH delivered" in text,
        "owner shows flower and keeps it": "FLOWER_OK" in text,
        "flower response plays the happy gesture": "FLOWER_CLIP animation.companions_joy.happy" in text,
        "flower before and response": all((temp/"run/screenshots"/f"flower_{name}.png").is_file()
            for name in ("before", "after_6", "after_12", "after_18")),
        "three fetch screenshots": sum(p.stat().st_size > 20_000
            for p in (temp/"run/screenshots").glob("fetch_*.png")) == 3,
        "four presence screenshots": sum(p.stat().st_size > 20_000
            for p in (temp/"run/screenshots").glob("presence_*.png")) == 4,
    }
    # The official moves run last. Each has to start, reach the target and end; the last one is canceled first.
    def part_impact(part):
        return next(iter(re.findall(r"official start move=\w+ impact=(\d+)", part)), None)
    for move in ("thunderbolt", "watergun", "razorleaf", "shadowball", "quickattack"):
        part = text.partition(f"PROBE_OFFICIAL order {move}")[2].partition("PROBE_OFFICIAL order")[0]
        checks[f"official {move} plays to the end"] = (f"official start move={move} " in part
            and f"official target move={move} age={part_impact(part)} " in part and f"official end move={move} canceled=false error=null" in part
            and len([p for p in (temp/"run/screenshots").glob(f"official_{move}_*.png") if p.stat().st_size > 20_000]) >= 4)
    checks["settings open from the wheel"] = ("WHEEL settings opened and closed" in text
        and (temp/"run/screenshots/settings.png").is_file())
    checks["voice sets itself up on the first press"] = "PROBE_VOICE ready" in text
    checks["holding V and speaking gives the order"] = (
        "PROBE_VOICE speaking" in text and "PROBE_OFFICIAL order quickattack (voice)" in text
        and checks["official quickattack plays to the end"])
    canceled = text.partition("PROBE_OFFICIAL cancel\n")[2]
    checks["canceled official move never reaches the target"] = (
        "official canceled move=thunderbolt" in canceled and "official target" not in canceled)
    report = "\n".join(("PASS  " if ok else "FAIL  ") + name for name, ok in checks.items())
    report += f"\n\nmouthDot while firing: {fire}\nsounds: {sounds}\nresolved: {resolved}\nserver samples: {sorted(set(server))}\n"
    report += f"repeat body/head differences in degrees: {[round(t, 1) for t in turns]}\n"
    (temp/"client-report.txt").write_text(report, encoding="utf8")
    print(report)
    if not all(checks.values()):
        raise RuntimeError("Client check failed. See " + str(temp))

def microphone():
    """Gives the game a silent speaker and a microphone that only hears what the probe plays."""
    if not shutil.which("pactl"):
        raise RuntimeError("Install pulseaudio for the client check.")
    if subprocess.run(["pactl","info"],capture_output=True).returncode:
        subprocess.run(["pulseaudio","--start","--exit-idle-time=-1"],check=True)
    if "fieldlab_mic" not in subprocess.check_output(["pactl","list","short","sinks"],text=True):
        for sink in ("fieldlab_speaker","fieldlab_mic"):
            subprocess.run(["pactl","load-module","module-null-sink","sink_name="+sink],check=True,stdout=subprocess.DEVNULL)
    subprocess.run(["pactl","set-default-sink","fieldlab_speaker"],check=True)
    subprocess.run(["pactl","set-default-source","fieldlab_mic.monitor"],check=True)

def run(profile, scene_path=None):
    LOCAL.mkdir(exist_ok=True)
    if profile=="client":
        microphone()
        gradle = ["cmd", "/c", "gradlew.bat"] if os.name=="nt" else ["bash", "gradlew"]
        for last in (False, True):
            temp = run("probe")
            client_log = temp / "client.log"
            try:
                with client_log.open("wb") as log:
                    subprocess.run([*gradle,"probeClient","-PprobeDir="+str(temp)],cwd=ROOT,stdout=log,
                        stderr=subprocess.STDOUT,timeout=900)
            except subprocess.TimeoutExpired:
                print(f"--- tail of {client_log} ---\n{tail_log(client_log)}", flush=True)
                raise
            try:
                return check_client(temp)
            except RuntimeError:
                # Timings mean nothing when the machine froze in the middle of a cast. Only then, and only once, try again.
                stalls = re.findall(r"PROBE_STALL .*", client_log.read_text(encoding="utf8", errors="replace"))
                if last or not stalls:
                    print(f"--- tail of {client_log} ---\n{tail_log(client_log)}", flush=True)
                    raise
                print("The machine froze during a cast, so this run is not valid. Trying once more.", *stalls, sep="\n", flush=True)
    if profile=="work":
        temp = run("probe")
        gradle = ["cmd", "/c", "gradlew.bat"] if os.name=="nt" else ["bash", "gradlew"]
        work_log = temp / "work.log"
        # Every day only one scene of each kind runs: a move, a harvest, a cancel and an order from the wheel.
        # WORK_SCENES=all runs all of them, and the ghost ones, before a release.
        wanted = os.environ.get("WORK_SCENES") or "fire,water,grass,electric,cancel_dark,help"
        full = wanted=="all"
        names = re.findall(r'new Scene\("(\w+)"', (ROOT/"tools/work/WorkProbe.java").read_text(encoding="utf8"))
        only = names if full else wanted.split(",")
        if unknown := set(only)-set(names):
            raise ValueError(f"Unknown WORK_SCENES {sorted(unknown)}. Choose from {names}")
        try:
            with work_log.open("wb") as log:
                subprocess.run([*gradle,"workClient","-PprobeDir="+str(temp),*([] if full else ["-x","ghostClient"])],cwd=ROOT,stdout=log,
                    stderr=subprocess.STDOUT,timeout=600,env={**os.environ,"WORK_SCENES":",".join(only)})
        except subprocess.TimeoutExpired:
            print(f"--- tail of {work_log} ---\n{tail_log(work_log)}", flush=True)
            raise
        text = work_log.read_text(encoding="utf8", errors="replace")
        shots = temp/"run/screenshots"
        checks = {"finished": "WORK finished" in text}
        for kind, did in (("fire","smelt"),("water","hydrate"),("grass","harvest"),("electric","toggle_bulb")):
            if kind not in only: continue
            part = text.partition(f"WORK scene {kind}")[2].partition("WORK scene")[0]
            checks[f"{kind} partner does its work"] = bool(re.search(rf"work {kind} {did} done=[1-9]", part))
            checks[f"{kind} pictures"] = len([p for p in shots.glob(f"work_{kind}_*.png") if p.stat().st_size>20_000])>=10
        for name in only:
            if name not in ("fire","water","grass","electric"): checks[f"{name} verified"] = f"WORK verified {name}\n" in text
        print("\n".join(("PASS  " if ok else "FAIL  ")+name for name, ok in checks.items()))
        if not all(checks.values()):
            print(f"--- tail of {work_log} ---\n{tail_log(work_log)}", flush=True)
            # The tail of a crash is only system details. The reason is at the top of the report.
            for report in sorted(temp.glob("*run/crash-reports/*.txt")):
                print(f"--- {report} ---", *report.read_text(encoding="utf8", errors="replace").splitlines()[:30], sep="\n", flush=True)
            raise RuntimeError("Field work check failed. See "+str(temp))
        return
    if profile=="flame":
        temp = run("probe")
        with (temp/"flame.log").open("wb") as log:
            subprocess.run([*(["cmd","/c","gradlew.bat"] if os.name=="nt" else ["bash","gradlew"]),"flameClient","-PprobeDir="+str(temp)],
                cwd=ROOT,stdout=log,stderr=subprocess.STDOUT,timeout=600)
        if "FLAME finished" not in (temp/"flame.log").read_text(encoding="utf8", errors="replace"):
            raise RuntimeError("The film did not finish. See "+str(temp))
        print("Pictures in", temp/"run/screenshots")
        return
    if profile=="scene":
        scene_file = Path(scene_path).resolve() if scene_path else ROOT/"tools/scene-harness/examples/ghost.json"
        if not scene_file.is_file():
            raise FileNotFoundError(f"Scene file not found: {scene_file}")
        temp = run("probe")
        scene_log = temp/"scene.log"
        try:
            with scene_log.open("wb") as log:
                subprocess.run(
                    [*(["cmd","/c","gradlew.bat"] if os.name=="nt" else ["bash","gradlew"]),
                     "sceneClient", "-PprobeDir="+str(temp), "-PsceneFile="+str(scene_file)],
                    cwd=ROOT, stdout=log, stderr=subprocess.STDOUT, timeout=600, check=True)
        except (subprocess.CalledProcessError, subprocess.TimeoutExpired):
            print(f"--- tail of {scene_log} ---\n{tail_log(scene_log)}", flush=True)
            raise
        if "SCENE finished " not in scene_log.read_text(encoding="utf8", errors="replace"):
            print(f"--- tail of {scene_log} ---\n{tail_log(scene_log)}", flush=True)
            raise RuntimeError("Scene harness did not finish. See "+str(temp))
        print("Pictures in", temp/"run/screenshots")
        return
    if profile=="trip":
        temp = run("probe")
        with (temp/"trip.log").open("wb") as log:
            subprocess.run([*(["cmd","/c","gradlew.bat"] if os.name=="nt" else ["bash","gradlew"]),"tripClient","-PprobeDir="+str(temp)],
                cwd=ROOT,stdout=log,stderr=subprocess.STDOUT,timeout=600)
        text = (temp/"trip.log").read_text(encoding="utf8", errors="replace")
        checks = {}
        only = [n for n in os.environ.get("TRIP_SCENES", "").split(",") if n]
        for name, far in (("chase", 20), ("eyes", 20), ("stone", 0), ("pidgeot", 20), ("dragonite", 20), ("canopy", 16), ("thicket", 12), ("edge", 12), ("birch", 4), ("birchmob", 4), ("pillar", 4), ("run", 24)):
            if only and name not in only: continue
            part = text.partition(f"TRIP scene {name}")[2].partition("TRIP scene")[0]
            away = max([0.0] + [float(d) for d in re.findall(r"away=([\d.]+)", part)])
            checks[f"{name}: went {away:.0f} blocks away and brought it"] = f"TRIP delivered {name} " in part and away > far
        checks["finished"] = "TRIP finished" in text
        for name in ("chase", "pidgeot", "dragonite", "canopy", "thicket", "edge"):
            if only and name not in only: continue
            part = text.partition(f"TRIP scene {name}")[2].partition("TRIP scene")[0]
            checks[f"{name}: took off and shot forward on the way out"] = "trip GO takeoff" in part and "trip GO boost" in part
            checks[f"{name}: flew back without a teleport"] = "teleport home" not in part
        print("\n".join(("PASS  " if ok else "FAIL  ")+name for name, ok in checks.items()))
        if not all(checks.values()):
            raise RuntimeError("Trip check failed. See "+str(temp))
        return
    if profile=="voice":
        # The accent in the folder is on purpose: Windows user names often have one.
        libs = [JAR, fetch("test","kotlin-stdlib-2.2.20.jar"), *(fetch("voice",n) for n in LOCK["voice"])]
        subprocess.run([java("java"),"-cp",os.pathsep.join(map(str,libs)),str(ROOT/"tools/voice/VoiceCheck.java"),
            str(ROOT/"tools/voice/samples"),str(ROOT/"build/voz do Cauã")],check=True)
        return
    cobble = fetch("main","cobblemon.jar")
    if profile=="prepare":
        print("Cobblemon 1.8.4 verified.")
        return
    if not JAR.exists():
        raise RuntimeError("Run gradlew build first.")
    kotlin = fetch("test", "kotlin-stdlib-2.2.20.jar")
    if profile=="bench":
        subprocess.run([java("java"),"-cp",os.pathsep.join(map(str,[JAR,kotlin])),
            str(ROOT/"tools/IntentBench.java"),str(ROOT/"build/intent.tsv")],check=True)
        return
    temp = Path(tempfile.mkdtemp(prefix="fieldlab-"+profile+"-",dir=ROOT/"build"))
    print("Disposable world", temp, flush=True)
    mods = temp/"mods"
    mods.mkdir()
    if profile in CONFIGS:
        (temp/"config").mkdir()
        shutil.copy2(config(profile), temp/"config")
    classes = temp/"classes"
    classes.mkdir()
    runtime = [fetch("loader",n) for n in LOCK["loader"]]
    gt = fetch("test",next(n for n in LOCK["test"] if n.startswith("fabric-gametest-")))
    # LAB_WITH=M adds Mega Showdown to a check in the real game. Its own start-up crashes a GameTest server.
    for f in [JAR,cobble,fetch("main","fabric-api.jar"),gt]+[fetch(group,n) for group in {profile, os.environ.get("LAB_WITH")} for n in LOCK.get(group,{})]:
        shutil.copy2(f,mods)
    # Use only server libraries supplied by the Loom download. Never access the player's worlds.
    with zipfile.ZipFile(CACHE/"1.21.1"/"minecraft-server.jar") as z:
        for n in z.namelist():
            if n.startswith("META-INF/libraries/") and n.endswith(".jar"):
                p = temp / Path(n).name
                p.write_bytes(z.read(n))
                runtime.append(p)
    server = CACHE/"1.21.1"/"minecraft-extracted_server.jar"
    inter = next((CACHE/"minecraftMaven/net/minecraft/minecraft-common-intermediary").glob("1.21.1-*/*.jar"))
    if profile=="probe":
        src = ROOT/"tools/demo"
        (mods/gt.name).unlink()
        client = next((CACHE/"minecraftMaven/net/minecraft/minecraft-clientonly-intermediary").glob("1.21.1-*/*.jar"))
        nested = []
        with zipfile.ZipFile(mods/"fabric-api.jar") as api:
            for name in api.namelist():
                if name.startswith("META-INF/jars/") and name.endswith(".jar"):
                    part = temp / Path(name).name
                    part.write_bytes(api.read(name))
                    nested.append(part)
        cp = os.pathsep.join(map(str,[inter,client,JAR,cobble,kotlin,*nested,*runtime]))
        subprocess.run([java("javac"),"-proc:none","-encoding","UTF-8","-cp",cp,"-d",str(classes),str(src/"Probe.java")],check=True)
        with zipfile.ZipFile(mods/"fieldlabprobe.jar","w",compression=zipfile.ZIP_DEFLATED) as z:
            z.write(src/"fabric.mod.json","fabric.mod.json")
            for f in classes.rglob("*.class"):
                z.write(f,f.relative_to(classes))
        print("Demo probe ready. See tools/demo/README.md.")
        return temp
    src = ROOT/"tools/gametest"
    # The mock client declares the same receiving channel as the real client.
    # The checks also stand in for a claim mod, through the block-break event.
    modules = []
    with zipfile.ZipFile(mods/"fabric-api.jar") as api:
        for wanted in ("fabric-networking-api-v1", "fabric-events-interaction-v0", "fabric-api-base"):
            module, = [name for name in api.namelist() if name.startswith(f"META-INF/jars/{wanted}-")]
            modules.append(temp / f"{wanted}.jar")
            modules[-1].write_bytes(api.read(module))
    cp = os.pathsep.join(map(str,[inter,JAR,cobble,kotlin,gt,*modules,*runtime]))
    subprocess.run([java("javac"),"-proc:none","-encoding","UTF-8","-cp",cp,"-d",str(classes),*map(str,sorted(src.glob("*.java")))],check=True)
    with zipfile.ZipFile(mods/"fieldchecks.jar","w",compression=zipfile.ZIP_DEFLATED) as z:
        z.write(src/"fabric.mod.json","fabric.mod.json")
        for f in classes.rglob("*.class"):
            z.write(f,f.relative_to(classes))
    cmd = [java("java"),"-XX:ActiveProcessorCount=4","-Xmx3600m","-Djava.awt.headless=true",
        "-Dcompanions.trace=true","-Dcompanions.searchRange=14","-Dfabric-api.gametest","-Dfabric-api.gametest.report-file="+str(temp/"result.xml"),
        "-cp",os.pathsep.join(map(str,[*runtime,server])),"net.fabricmc.loader.impl.launch.knot.KnotServer","nogui"]
    server_log = temp / "server.log"
    try:
        with server_log.open("wb") as log:
            subprocess.run(cmd,cwd=temp,stdout=log,stderr=subprocess.STDOUT,timeout=300,check=True)
    except (subprocess.CalledProcessError, subprocess.TimeoutExpired):
        print(f"--- tail of {server_log} ---\n{tail_log(server_log)}", flush=True)
        raise
    expected = expected_gametests(src)
    cases = ET.parse(temp/"result.xml").findall(".//testcase")
    if len(cases) != expected or any(list(c) for c in cases):
        print(f"--- tail of {server_log} ---\n{tail_log(server_log)}", flush=True)
        raise RuntimeError(f"Expected {expected}/{expected} passing GameTests, got {len(cases)}. See {temp}")
    print(profile, f"{expected}/{expected} GameTests")

if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("profile",choices=("prepare","bench","A","C1","C2","probe","client","work","flame","trip","scene","voice"))
    parser.add_argument("--scene", help="Path to JSON suite for the 'scene' profile")
    args = parser.parse_args()
    run(args.profile, args.scene)
