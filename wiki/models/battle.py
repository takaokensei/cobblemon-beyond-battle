"""Resolve base-form learners against the pinned JAR and existing painted GLBs."""
from pathlib import Path
import hashlib, json, re, struct, subprocess, zipfile
from collections import Counter

jar = Path('../local/cobblemon.jar')
pin = json.loads(Path('../reference/test-deps.json').read_text())['main'][jar.name]
with jar.open('rb') as stream:
    assert hashlib.file_digest(stream, 'sha512').hexdigest() == pin['sha512']
z = zipfile.ZipFile(jar)
# The demo links to a row of the species page, so it needs a listed species.
moves, listed = json.loads(subprocess.check_output(['node','--input-type=module','-e',
    "import {moves,species} from './src/data/mod.mjs';console.log(JSON.stringify([moves,species.map(s=>s.id)]))"]))
effects = json.loads(Path('src/data/moves-index.json').read_text())
data = {}
for path in sorted(Path('public/previews').glob('*.glb')):
    name = path.stem
    if name not in listed: continue
    species = next((k for k in z.namelist() if k.startswith('data/cobblemon/species/') and k.endswith('/'+name+'.json')), None)
    if not species: continue
    # Do not conflate a regional form's moves with the default model.
    learnset = json.loads(z.read(species)).get('moves', [])
    root = 'assets/cobblemon/bedrock/pokemon/'
    anim = next((k for k in z.namelist() if k.startswith(root+'animations/') and k.endswith(('/'+name+'.animation.json','/'+name+'_male.animation.json'))), None)
    if not anim: continue
    folder = anim.split('/')[-2]
    license_path = root+'models/'+folder+'/license'
    if license_path not in z.NameToInfo or b'noncommercial' not in z.read(license_path).lower(): continue
    poser = root+'posers/'+folder+'/'+name+'.json'
    aliases = json.loads(z.read(poser)).get('animations',{}) if poser in z.NameToInfo else {}
    d = path.read_bytes()
    doc = json.loads(d[20:20+struct.unpack_from('<I', d, 12)[0]])
    nodes = {n.get('name') for n in doc['nodes']}
    clips = {}
    for key, clip in json.loads(z.read(anim))['animations'].items():
        bones = clip.get('bones',{})
        if not bones or not clip.get('animation_length') or set(bones)-nodes: continue
        if not any(isinstance(c,dict) and len(c)>1 for b in bones.values() for c in b.values()): continue
        if re.search(r'query\.|q\.|math\.|variable\.',json.dumps(bones)): continue
        clips[key.split('.')[-1]] = key
    data[name] = (species, learnset, nodes, clips, aliases, anim)

def resolve():
    used = Counter()
    out = {}
    ranges = {}
    for move in moves:
        key = move['id']
        if not effects[key].get('effectOnly'): continue
        action = 'data/cobblemon/action_effects/moves/'+key+'.json'
        timeline = json.loads(z.read(action))['timeline'] if action in z.NameToInfo else []
        original = next((v['animation'] for v in timeline if v.get('type')=='animation' and 'false' not in v.get('entityCondition','')),[])
        if isinstance(original,str): original = [original]
        # AttackMotion.candidates, preferring the original category over cross-category fallback.
        categories = ['physical','special','status'] if move['contact'] else ['special','physical','status']
        if move['status'] and not original: original = ['status']
        choices = [x for x in original if x not in ('cry','battle_cry')] + categories + ['cry','battle_cry']
        candidates = []
        for name,(source,learnset,nodes,clips,aliases,anim) in data.items():
            learned = next((x for x in learnset if not x.startswith('legacy:') and x.split(':')[-1]==key),None)
            if not learned: continue
            loc = next((x for x in ['special','mouth','head','face','eye'] if 'locator_'+x in nodes),None)
            if not loc: continue
            # A learner with a valid socket can still use the local anticipation pose.
            fallback = dict(id=name, learned=learned, species=source, socket=loc, kind='procedural',
                            track='anticipation', clip='anticipation')
            candidates.append(((999,False,False,used[name],False,name),fallback))
            for order,candidate in enumerate(choices):
                alias = re.search(r"bedrock_(?:primary|stateful)\('([^']+)',\s*'([^']+)'",str(aliases.get(candidate,'')))
                actual = alias[2] if alias and alias[1]==name else candidate
                if actual not in clips: continue
                rank = (order, not bool(alias), loc not in ('special','mouth'), used[name], not learned.split(':')[0].isdigit(), name)
                row = dict(id=name,learned=learned,species=source,animation=anim,clip=clips[actual],choice=candidate,
                           socket=loc,track='battle_'+actual,kind='original' if actual==key else 'generic')
                candidates.append((rank,row))
                break
        if candidates:
            best = min(candidates,key=lambda x:x[0])[1]
            used[best['id']] += 1
            if 'animation' in best:
                path=best['animation']
                entry=z.getinfo(path)
                with jar.open('rb') as f:
                    f.seek(entry.header_offset+26)
                    start=entry.header_offset+30+sum(struct.unpack('<HH',f.read(4)))
                ranges[best['id']]=[start,start+entry.compress_size-1,entry.compress_type,hashlib.sha256(z.read(path)).hexdigest()]
            out[key] = best
    Path('src/data/battle-index.json').write_text(json.dumps(dict(url=pin['url'],assets=ranges),indent=2,sort_keys=True)+'\n')
    return out

if __name__ == '__main__':
    result = resolve()
    Path('src/data/battle.json').write_text(json.dumps(result,indent=2,sort_keys=True)+'\n')
    print(len(result),Counter(x.get('choice','anticipation') for x in result.values()))
    print('Unmatched:',[n for n,m in effects.items() if m.get('effectOnly') and n not in result])
    print('Actors:',Counter(x['id'] for x in result.values()))
