"""Instrument a disposable HEAD checkout only. Run after tools/lab.py prepare."""
from pathlib import Path
import json, re, shutil, subprocess, tempfile

root = Path(__file__).resolve().parents[3]
scratch = Path(tempfile.mkdtemp(prefix='battle-trace-'))
print('Capture checkout', scratch, flush=True)
subprocess.run(['git','clone','--local','--quiet',str(root),str(scratch)],check=True)
shutil.copytree(root/'local', scratch/'local')
src = scratch/'src/client/kotlin/dev/companions/spectacle'

def hook(name, marker, line):
    path = src/(name+'.kt')
    code = path.read_text()
    assert marker in code
    path.write_text(code.replace(marker,marker+'\n        '+line,1))

hook('Stage','val time = now + partial', 'println("BBFRAME $time")')
hook('FlameShow','val end = end.at(partial) ?: return',
     'if (sprite == Sprite.PUFF) println("BBAIM ${now - began} $mouth $end")')
hook('Painter','if (!SpriteBudget.allowSprite()) return',
     'println("BBSPRITE $sprite $at $radius $age $turn $rgb")')
hook('Painter','if (!SpriteBudget.allowMark()) return',
     'println("BBQUAD $a $b $c $d $rgb $alpha")')
subprocess.run(['bash','gradlew','build'],cwd=scratch,check=True)
subprocess.run(['python3','tools/lab.py','flame'],cwd=scratch,check=True)
log = next((scratch/'build').glob('fieldlab-*/flame.log'))
frames = []
active = False
for line in log.open(errors='replace'):
    if 'FLAME scene ' in line:
        active = 'FLAME scene wall' in line
    if not active:
        continue
    if 'BBFRAME ' in line:
        frame = {'sprites':[], 'quads':[]}
        frames.append(frame)
    elif frames and 'BBAIM ' in line:
        frame['tick'], *frame['aim'] = map(float,re.sub('[(),]', ' ',line.split('BBAIM ')[1]).split())
    elif frames and 'BBSPRITE ' in line:
        kind,*values = re.sub('[(),]', ' ',line.split('BBSPRITE ')[1]).split()
        frame['sprites'].append([kind,*map(float,values)])
    elif frames and 'BBQUAD ' in line:
        frame['quads'].append(list(map(float,re.sub('[(),]', ' ',line.split('BBQUAD ')[1]).split())))

def relative(row, origin, n):
    for i in range(n):
        row[i] = round(row[i]-origin[i%3],4)
    return [round(x,4) for x in row]

result = {}
for f in frames:
    if 'tick' not in f:
        continue
    origin = f['aim'][:3]
    result[round(f['tick']*2)] = [round(f['tick'],3),relative(f['aim'][3:],origin,3),
        [[kind,*relative(row,origin,3)] for kind,*row in f['sprites']],
        [relative(row,origin,12) for row in f['quads']]]
assert result and any(row[2] for row in result.values())
path = scratch/'trace.json'
path.write_text(json.dumps(list(result.values()),separators=(',',':')))
print(path,len(result),'frames')
