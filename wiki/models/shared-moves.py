"""Run from wiki with Blender's Python. Lists the moves that play a shared motion, read from SharedMotion.kt."""
import json
from pathlib import Path
import re
import sys

sys.path.insert(0, '../tools/blender/retarget')
from bite import learners

ANIMATIONS = Path('../src/main/resources/assets/companions/bedrock/animations')
code = Path('../src/main/kotlin/dev/companions/SharedMotion.kt').read_text()
beats = {k.lower(): int(b or 24) for k, b in re.findall(r'\b([A-Z]+)\((?:true|false)(?:, (\d+))?\)', code.split('val group')[0])}
moves = {}
for kind, body in re.findall(r'put\(SharedKind\.(\w+),(.*?)"\)\n', code, re.S):
    for tick, names in re.findall(r'(\d+) to ((?:"[^"]*"?(?:\s*\+\s*)?)+)', body + '"'):
        for name in ''.join(re.findall(r'[a-z ]+', names)).split():
            moves[name] = dict(kind=kind.lower(), tick=int(tick))
# Flamethrower takes its ticks from Timing.
moves['flamethrower'] = dict(kind='breath', tick=8)
assert len(beats) == 7 and len(moves) == 127, (beats, len(moves))

clips = {k: {n.split('.')[-1] for n in json.loads((ANIMATIONS/f'companions_{k}.animation.json').read_text())['animations']}
         for k in beats}
count = dict.fromkeys(moves, 0)
for name, *_, known in learners(None, None):
    for move in known:
        if move in moves and name in clips[moves[move]['kind']]:
            count[move] += 1
path = Path('src/data/shared-moves.json')
# The bodies whose preview model shows the shared motion of some moves. This list is written by hand.
# Choose bodies without a `physical` or `special` clip from Cobblemon, because the game plays that one first.
shown = json.loads(path.read_text())['shown']
for name, move in ((n, m) for n, names in shown.items() for m in names.split()):
    assert name in clips[moves[move]['kind']], name
for name, info in moves.items():
    info['count'] = count[name]
line = json.dumps
rows = ',\n'.join(f'  {line(k)}: {line(v)}' for k, v in sorted(moves.items()))
text = f'{{\n "beats": {line(beats)},\n "moves": {{\n{rows}\n }},\n "shown": {json.dumps(shown, indent=2)[:-1]} }}\n}}\n'
json.loads(text)
path.write_text(text)
print(len(moves), 'moves,', len(shown), 'shown bodies')
