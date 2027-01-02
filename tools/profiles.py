"""Build local Modrinth profiles from pinned artifacts. Never export B or a game directory."""
import argparse
import hashlib
import io
import json
import shutil
import zipfile
from pathlib import Path
from urllib.parse import unquote, urlsplit

from lab import CONFIGS, JAR, LOCAL, LOCK, ROOT, VERSION, config, fetch

REF = json.loads((ROOT / "reference/versions.lock.json").read_text(encoding="utf8"))
DEPS = {"minecraft": REF["minecraft"], "fabric-loader": REF["fabric_loader"]["version"]}
OUT = ROOT / "build/profiles"
EXTRAS = {
    "C1": {"cobblestrike": "0.6.3", "kopperlib": "1.6.0", "forgeconfigapiport": "21.1.6"},
    "C2": {"fightorflight": "0.12.0", "architectury": "13.0.11", "cloth-config": "15.0.140"},
    "M": {"mega_showdown": "1.4+1.8.4+1.21.1-release", "accessories": "1.1.0-beta.54+1.21.1",
          "owo": "0.12.15.4+1.21", "architectury": "13.0.11"},
}


def require(ok, label):
    if not ok:
        raise ValueError(label)


def metadata(src):
    with zipfile.ZipFile(src) as z:
        return json.loads(z.read("fabric.mod.json"), strict=False)  # Fabric also accepts line breaks inside a text.


def identity(src):
    meta = metadata(src)
    return meta["id"], meta["version"]


def entry(group, name):
    item = LOCK[group][name]
    url = item["url"]
    parsed = urlsplit(url)
    filename = unquote(parsed.path.split("/")[-1])
    require(parsed.scheme == "https" and parsed.netloc == "cdn.modrinth.com"
            and filename.endswith(".jar") and not any(c in filename for c in "/\\:"),
            "Unexpected URL: " + url)
    path = fetch(group, name)  # Also rechecks SHA-512 on cache hits.
    return {"path": "mods/" + filename, "downloads": [url], "fileSize": path.stat().st_size,
            "env": {"client": "required", "server": "required"},
            "hashes": {"sha1": hashlib.sha1(path.read_bytes()).hexdigest(), "sha512": item["sha512"]}}


def check_core():
    LOCAL.mkdir(exist_ok=True)
    loader = f"fabric-loader-{DEPS['fabric-loader']}.jar"
    require(LOCK["loader"][loader] == {k: REF["fabric_loader"][k] for k in ("sha512", "url")},
            "Loader differs between the two reference files")
    require(identity(fetch("loader", loader)) == ("fabricloader", DEPS["fabric-loader"]), loader)
    files = [entry("main", n) for n in ("fabric-api.jar", "cobblemon.jar")]
    require(files == REF["baseline"], "A base diverge de versions.lock.json")
    require(identity(LOCAL / "fabric-api.jar") == ("fabric-api", "0.116.18+1.21.1"), "Fabric API")
    cobble = LOCAL / "cobblemon.jar"
    require(identity(cobble) == ("cobblemon", "1.8.4+1.21.1"), "Cobblemon")
    with zipfile.ZipFile(cobble) as z:
        kotlin, = [i["file"] for i in metadata(cobble)["jars"] if "fabric-language-kotlin-" in i["file"]]
        require(identity(io.BytesIO(z.read(kotlin))) == ("fabric-language-kotlin", "1.13.6+kotlin.2.2.20"), kotlin)
    require(identity(JAR) == ("companions", VERSION), "Companions version")
    require(metadata(JAR)["depends"]["fabric-language-kotlin"] == ">=1.13.6", "Review Kotlin")
    with zipfile.ZipFile(JAR) as z:
        required = {
            "dev/companions/Companions.class",
            "dev/companions/FieldClient.class",
            "dev/companions/FieldSoundController.class",
            "dev/companions/VoiceInput.class",
            "assets/companions/bedrock/animations/companions_charmeleon.animation.json",
            "assets/companions/sounds.json",
            "data/companions/companions/moves/flamethrower.json",
            "data/companions/companions/moves/cut.json",
        }
        names = set(z.namelist())
        require(required <= names and not any(n.startswith("dev/companions/check/") for n in names), "Wrong JAR")
        require(not any("flamethrower" in n and n.endswith(".ogg") for n in names), "Bundled move audio")
        aliases = json.loads(z.read("assets/companions/sounds.json"))
    with zipfile.ZipFile(cobble) as z:
        events = json.loads(z.read("assets/cobblemon/sounds.json"))
        for role in ("actor", "target"):
            event = "move.flamethrower." + role
            require(aliases[event]["sounds"] == [{"type": "event", "name": "cobblemon:" + event}], event)
            sample = "move/flamethrower/flamethrower_" + role
            require(events[event]["sounds"][0]["name"] == "cobblemon:" + sample, event)
            require(z.read("assets/cobblemon/sounds/" + sample + ".ogg").startswith(b"OggS"), sample)
    return files


def write(z, path, data):
    info = zipfile.ZipInfo(path, (1980, 1, 1, 0, 0, 0))
    info.create_system = 3
    info.external_attr = 0o100644 << 16
    z.writestr(info, data, compress_type=zipfile.ZIP_STORED)


def generate(profile, base):
    files = list(base)
    if profile in EXTRAS:
        for name in LOCK[profile]:
            files.append(entry(profile, name))
        actual = dict(identity(LOCAL / name) for name in LOCK[profile])
        require(actual == EXTRAS[profile] and len(files) == len(base) + len(EXTRAS[profile]), "Components of " + profile)
    require(len({f["path"].casefold() for f in files}) == len(files), "Path collision")
    index = {"game": "minecraft", "formatVersion": 1, "versionId": f"{VERSION}-{profile}",
             "name": f"Companions {profile} - " + ("Treino" if profile == "A" else "Laboratorio"),
             "files": files, "dependencies": DEPS}
    dest = OUT / f"Companions-{profile}-{VERSION}.mrpack"
    override = "overrides/mods/" + JAR.name
    contents = {"modrinth.index.json": json.dumps(index, indent=2, sort_keys=True).encode(),
                override: JAR.read_bytes()}
    if profile in CONFIGS:
        cfg = config(profile)
        contents["overrides/config/" + cfg.name] = cfg.read_bytes()
    with zipfile.ZipFile(dest, "w") as z:
        for path, data in contents.items():
            write(z, path, data)
    with zipfile.ZipFile(dest) as z:
        require(z.testzip() is None and z.namelist() == list(contents)
                and all(z.read(p) == data for p, data in contents.items()),
                "Readback failed for " + profile)
    return dest


def windows_kit():
    dest = OUT / f"Companions-B-{VERSION}-Windows.zip"
    info = {"jar": JAR.name, "sha256": hashlib.sha256(JAR.read_bytes()).hexdigest(),
            "output": f"Companions-B-{VERSION}.mrpack", "upstream": REF["mrpack"]}
    with zipfile.ZipFile(dest, "w") as z:
        write(z, "perfil.json", json.dumps(info, indent=2).encode())
        write(z, "Montar-Cobbleverse.ps1", (ROOT / "tools/Montar-Cobbleverse.ps1").read_bytes())
        write(z, JAR.name, JAR.read_bytes())
    return dest


def cobbleverse(base):
    # This private local build includes upstream overrides, including a third-party mod.
    # Keep it outside the directory of distributable packs.
    LOCK["upstream"] = {"cobbleverse.mrpack": REF["mrpack"]}
    original = fetch("upstream", "cobbleverse.mrpack")
    with zipfile.ZipFile(original) as z:
        index = json.loads(z.read("modrinth.index.json"))
        require(index["versionId"] == "1.8.1" and index["dependencies"] == DEPS
                and len(index["files"]) == 164 and all(e in index["files"] for e in base), "B index")
        require([n for n in z.namelist() if n.endswith(".jar")] ==
                ["overrides/mods/cobblemon-battle-positions-1.1.3.jar"], "Overrides B")
    private = ROOT / "build/private"
    private.mkdir(exist_ok=True)
    dest = private / f"Companions-B-{VERSION}.mrpack"
    shutil.copyfile(original, dest)
    with zipfile.ZipFile(dest, "a") as z:
        write(z, "overrides/mods/" + JAR.name, JAR.read_bytes())
    with zipfile.ZipFile(dest) as z:
        require(z.testzip() is None and json.loads(z.read("modrinth.index.json")) == index, "B readback")
    print("B is local only, do not redistribute:", dest)


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("--comparators", action="store_true", help="Also build C1, C2 and M for isolated trials")
    parser.add_argument("--cobbleverse", action="store_true", help="Assemble B locally from the official pack")
    args = parser.parse_args()
    OUT.mkdir(parents=True, exist_ok=True)
    base = check_core()
    outputs = [JAR, generate("A", base), windows_kit()]
    if args.comparators:
        outputs.extend(generate(profile, base) for profile in EXTRAS)
    if args.cobbleverse:
        cobbleverse(base)
    sums = "".join(f"{hashlib.sha256(f.read_bytes()).hexdigest()}  {f.name}\n" for f in outputs)
    (OUT / "SHA256SUMS").write_text(sums, encoding="ascii", newline="\n")
    print(sums, end="")
