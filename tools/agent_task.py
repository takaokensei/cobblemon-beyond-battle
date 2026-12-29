"""Keeps agents started from GitHub Actions apart: reserves paths and checks what each one changed."""
import argparse, json, os, re, subprocess, sys

LABEL = "ai-running"
# An agent may not change its own rules, the pipeline that checks it or the pinned versions.
PROTECTED = [".github", ".agents", ".claude", "AGENTS.md", "CLAUDE.md", "tools/agent_task.py",
             "reference/versions.lock.json", "reference/test-deps.json"]

def parse_paths(text):
    paths = [p.rstrip("/") for p in re.split(r"[\s,]+", text.strip()) if p]
    if not paths:
        raise ValueError("Declare at least one path.")
    for p in paths:
        if not re.fullmatch(r"[\w.+-]+(/[\w.+-]+)*", p) or {".", ".."} & set(p.split("/")):
            raise ValueError(f"Invalid path: {p!r}. Use files or folders relative to the root, without wildcards.")
        if hits(p, PROTECTED):
            raise ValueError(f"{p} contains or is a protected path.")
    return paths

def inside(path, parent):
    return path == parent or path.startswith(parent + "/")

def hits(path, others):
    """Returns the paths in `others` that are the same as, inside or around `path`."""
    return [o for o in others if inside(path, o) or inside(o, path)]

def conflicts(wanted, reserved):
    return sorted({f"{p} ({owner})" for owner, paths in reserved.items() for p in paths if hits(p, wanted)})

def outside(changed, allowed):
    return [p for p in changed if not any(inside(p, a) for a in allowed) or any(inside(p, x) for x in PROTECTED)]

def gh(path, *args):
    out = subprocess.run(["gh", "api", f"repos/{os.environ['GITHUB_REPOSITORY']}/{path}", *args],
                         check=True, capture_output=True, text=True).stdout
    return json.loads(out) if out.strip() else None

def pages(path):
    return [item for page in gh(path, "--paginate", "--slurp") for item in page]

def claimed(body):
    block = re.search(r"<!-- paths: (.*?) -->", body or "")
    return [p.rstrip("/") for p in re.split(r"[\s,]+", block[1]) if p] if block else []

def reserved_now():
    taken = {}
    for pr in pages("pulls?state=open&per_page=100"):
        files = pages(f"pulls/{pr['number']}/files?per_page=100")
        taken[f"PR #{pr['number']}"] = [f[k] for f in files for k in ("filename", "previous_filename") if k in f] + claimed(pr["body"])
    for issue in pages(f"issues?state=open&labels={LABEL}&per_page=100"):
        taken[f"running task #{issue['number']}"] = claimed(issue["body"])
    return taken

def reserve():
    env = os.environ
    task = env["TASK"].strip()
    if not task:
        raise ValueError("Describe the task.")
    paths = parse_paths(env["PATHS"])
    busy = conflicts(paths, reserved_now())
    if busy:
        raise ValueError("Already in use, wait or choose other paths: " + "; ".join(busy))
    run = f"{env['GITHUB_SERVER_URL']}/{env['GITHUB_REPOSITORY']}/actions/runs/{env['GITHUB_RUN_ID']}"
    body = (f"{task}\n\n**Agent:** {env['AGENT']}\n**May change:** {', '.join(f'`{p}`' for p in paths)}\n"
            f"**Base:** {env['GITHUB_SHA']}\n**Run:** {run}\n\n<!-- paths: {' '.join(paths)} -->")
    title = f"[{env['AGENT']}] {task.splitlines()[0][:80]}"
    issue = gh("issues", "-f", "title=" + title, "-f", "body=" + body, "-f", "labels[]=" + LABEL)
    with open(env["GITHUB_OUTPUT"], "a", encoding="utf8") as out:
        out.write(f"issue={issue['number']}\npaths={' '.join(paths)}\n")
    print("Reserved in issue", issue["number"])

def prompt():
    print(f"""Read AGENTS.md first and follow it.

Task (issue #{os.environ['ISSUE']}):
{os.environ['TASK'].strip()}

You may only change: {os.environ['PATHS']}
Anything changed outside those paths discards the whole result. If the task cannot be done within them, change
nothing and explain why. Only edit the files. Do not commit, push or open a PR, since the workflow does it.
Run `bash gradlew --offline build` before finishing.""")

def scope():
    names = subprocess.run(["git", "diff", "--cached", "--name-only", "--no-renames", "-z"],
                           check=True, capture_output=True, text=True).stdout
    changed = [n for n in names.split("\0") if n]
    if not changed:
        raise ValueError("The agent changed nothing. Read its log.")
    extra = outside(changed, os.environ["PATHS"].split())
    if extra:
        raise ValueError("Changed outside the reserved paths: " + ", ".join(extra))
    print("In scope:", *changed, sep="\n  ")

if __name__ == "__main__":
    commands = {"reserve": reserve, "prompt": prompt, "scope": scope}
    parser = argparse.ArgumentParser()
    parser.add_argument("command", choices=commands)
    try:
        commands[parser.parse_args().command]()
    except ValueError as e:
        sys.exit(f"::error::{e}")
