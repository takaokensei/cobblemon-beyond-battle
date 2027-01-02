"""Run from wiki after lab.py prepare. No archive entries are redistributed."""
import hashlib, json, re, struct, subprocess, zipfile
from pathlib import Path

jar = Path('../local/cobblemon.jar')
pin = json.loads(Path('../reference/test-deps.json').read_text())['main'][jar.name]
assert hashlib.sha512(jar.read_bytes()).hexdigest() == pin['sha512']
z = zipfile.ZipFile(jar)
catalog, tracks, bites = json.loads(subprocess.check_output(['node','--input-type=module','-e',
    "import {moves,previews,sharedBites} from './src/data/mod.mjs';console.log(JSON.stringify([moves,previews,sharedBites.flatMap(b=>b.moves)]))"]))
active = {p['track'] for p in tracks if p['kind']=='attack'}
sounds = json.loads(z.read('assets/cobblemon/sounds.json'))
assets = {}
def asset(path):
    entry = z.getinfo(path)
    with jar.open('rb') as f:
        f.seek(entry.header_offset+26)
        start = entry.header_offset+30+sum(struct.unpack('<HH',f.read(4)))
    assert entry.compress_type in (0,8)
    return [start, start+entry.compress_size-1, entry.compress_type, hashlib.sha256(z.read(path)).hexdigest()]

particles={}
for entry in z.namelist():
    if '/bedrock/particles/' in entry and entry.endswith('.json'):
        try:
            obj=json.loads(z.read(entry))['particle_effect']
            particles[obj['description']['identifier'].split(':')[-1]]=(entry,obj)
        except (KeyError,ValueError):
            continue

sprites={}
def texture(path):
    path=path.replace('textures/particles/','textures/particle/')
    # The two Thunder bolts in 1.8.4 point to textures/textures/moves.
    if path in ('textures/textures/moves/thunder_actorbolt','textures/textures/moves/thunder_bigbolt'):
        path=path.replace('textures/textures/', 'textures/particle/')
    key='assets/cobblemon/'+path+'.png'
    if key in z.NameToInfo:
        sprites[path]=asset(key)
        return path

def repair(key, obj):
    # Only these pinned definitions have a surplus final parenthesis. Keep the
    # runtime grammar strict. Powder has the bounds of a missing outer clamp.
    if isinstance(obj, dict): return {k: repair(key, v) for k,v in obj.items()}
    if isinstance(obj, list): return [repair(key, v) for v in obj]
    if not isinstance(obj, str) or not obj.endswith(')') or obj.count(')') != obj.count('(')+1:
        return obj
    if key == 'powder_cloud' and obj.endswith(',0.75,1.35)'):
        return 'math.clamp('+obj
    if key in {'dragonrage_targetcover', 'flamecharge_actor', 'flamecharge_actorcharge',
               'flamecharge_actorspiral', 'flamecharge_targetcover', 'flamewheel_actoraura',
               'flamewheel_targetcover', 'sandattack_actor', 'sandattack_impactresidual', 'sandattack_residual'}:
        return obj[:-1]
    return obj

def particle(key, at):
    if key in definitions or key not in particles: return
    entry,obj=particles[key]
    params=obj['description']['basic_render_parameters']
    components={k.split(':')[-1]:v for k,v in obj['components'].items()}
    events=obj.get('events',{})
    definitions[key]=dict(source=entry,texture=texture(params['texture']),components=repair(key,components),
                          curves=obj.get('curves',{}),events=events)
    # Index descendants even when the birth time depends on a simulated particle.
    # Such descendants cannot schedule a fixed sound cue during extraction.
    timeline=components.get('emitter_lifetime_events',{})
    for delay,event in [(0,timeline.get('creation_event')),*timeline.get('timeline',{}).items()]:
        for event_id in event if isinstance(event,list) else [event]:
            if not isinstance(event_id,str): continue
            child=events.get(event_id,{})
            if at is not None and 'sound_effect' in child: cue(at+float(delay),child['sound_effect']['event_name'])
            if 'particle_effect' in child: particle(child['particle_effect']['effect'].split(':')[-1],None if at is None else at+float(delay))

    for event in events.values():
        if 'particle_effect' in event:
            particle(event['particle_effect']['effect'].split(':')[-1], None)

def cue(at, key):
    key = key.removeprefix('cobblemon:')
    for sound in sounds.get(key,{}).get('sounds',[]):
        if isinstance(sound,str): sound={'name':sound}
        path = 'assets/cobblemon/sounds/'+sound['name'].removeprefix('cobblemon:')+'.ogg'
        if path in z.NameToInfo and path.startswith(('assets/cobblemon/sounds/move/','assets/cobblemon/sounds/impact/')):
            assets[key]=asset(path)
            if not any(a[1]==key and abs(a[0]-at)<.06 for a in audio):
                audio.append([round(at,3),key,sound.get('volume',1),sound.get('pitch',1)])
            break

def sequence(steps,t):
    for step in steps:
        kind=step['type']
        if kind=='sequence':
            t=sequence(step['keyframes'],t)
            continue
        if kind=='parallel':
            t=max([t]+[sequence([s],t) for s in step['keyframes']])
            continue
        if kind=='fork':
            uncertain.add(name)
            continue
        target='is_user == false' in step.get('entityCondition','')
        if target: contacts.append(t)
        if 'effect' in step:
            key=step['effect'].split(':')[-1]
            particle(key,t)
            emitters.append([round(t,3),key,step.get('locators',[]),target])
        if 'sound' in step: cue(t,step['sound'])
        for exp in step.get('expressions',[]):
            for key in re.findall(r"q(?:uery)?\.sound\('([^']+)'",exp): cue(t,key)
        delay=step.get('pause',step.get('delay',0))
        if isinstance(delay,(float,int)): t+=delay
        else: uncertain.add(name)
    return t

def contact(path):
    at=0
    for step in json.loads(path.read_text())['timeline']:
        if 'is_user == false' in step.get('entityCondition',''): return round(at,3)
        at+=step.get('pause',step.get('delay',0))

# One species can have its own, longer motion for a move. The web effect waits for its contact.
own={}
for path in sorted(Path('../src/main/resources/data/companions/action_effects').glob('*_*.json')):
    name,_,actor=path.stem.partition('_')
    at=contact(path)
    if name in active and at is not None: own.setdefault(name,{})[actor]=at

index={}
uncertain=set()
root=Path('../src/client/kotlin/dev/companions/spectacle')
renderers={f.stem.lower():f.name for f in root.glob('*.kt')}
renderers.update(flamethrower='FlameShow.kt + Blast.kt',psychic='PsychicWave.kt',stringshot='StringWeb.kt',
                 waterfall='WaterfallShow.kt',surf='SurfWave.kt')
compared={'flamethrower','razorleaf','thunderbolt','shadowball','hydropump','psychic','icebeam'}
inspected=compared|{'scratch','lick','aerialace'}
battle={k:v for k,v in json.loads(Path('src/data/battle.json').read_text()).items() if k not in bites}
report=['# Move preview coverage','',
    'Generated by `python3 models/move-index.py`. Each row represents one catalog move. '
    'Partial means source-derived layers with limitations documented in [the runtime notes](../effects/README.md). '
    'A visual comparison does not certify parity. Unsupported moves have no playable attack preview. '
    'Event names list indexed sound cues, not sound checks. Times are seconds.','',
    '| Move | Minecraft renderer | Web renderer | Data source | Visual verification | Audio | Status | Release / hit |',
    '|---|---|---|---|---|---|---|---|']
for move in catalog:
    name=move['id']
    definitions={}
    emitters, audio, contacts=[],[],[]
    source=Path('../src/main/resources/data/companions/companions/moves/'+name+'.json')
    # Aura Sphere has no effect in Cobblemon. Its own one is in the mod.
    mine=Path('../src/main/resources/data/companions/action_effects/'+name+'_lucario.json')
    if source.exists():
        data=json.loads(source.read_text())
        release=data['chargeTicks']/20
        hit=release+data['contactDelayTicks']/20
        end=release+data['emitTicks']/20
        if name=='flamethrower':
            cue(0,'move.flamethrower.actor')
            cue(hit,'move.flamethrower.target')
    else:
        action=mine.read_text() if mine.exists() else z.read('data/cobblemon/action_effects/moves/'+name+'.json')
        duration=sequence(json.loads(action)['timeline'],0)
        hit=min(contacts,default=max([e[0] for e in emitters]+[0])*.6)
        hit=max(1,int(hit*20+.5))/20
        release=min([e[0] for e in emitters if not e[3]]+[hit])
        end=max([e[0] for e in emitters]+[hit])+.3
        if name in active and not audio and not move['status'] and name!='rockslide' and move['type'] and name not in ('hypnosis','stringshot'):
            cue(hit,'impact.'+move['type'].lower())
        if name=='hydropump' and abs(hit-1.55)<.05: release,end=1.25,2.1
        if name=='psychic': end=hit+2.2
        if name=='icebeam': end=hit+1.1
        if name=='thunderbolt': release=max(0,hit-.12)
        if name=='aurasphere': release,end=hit-.3,hit+.9
    # Registered actor/target pairs without timeline sound instructions.
    # Match the authored emission and contact, never guess numbered variants.
    if not audio and not source.exists() and any(e[3] for e in emitters):
        actor, target = ('move.'+name+'.'+suffix for suffix in ('actor','target'))
        if actor in sounds and target in sounds:
            cue(release,actor)
            cue(hit,target)
    # Animation events can carry the entire effect outside the action timeline.
    motion=None
    if name in ('tailwhip','growl'):
        path=f'assets/cobblemon/bedrock/generic/animations/moves/{name}.animation.json'
        anim=next(iter(json.loads(z.read(path))['animations'].values()))
        for delay,event in anim.get('particle_effects',{}).items():
            at=release+float(delay)
            particle(event['effect'],at)
            emitters.append([at,event['effect'],[event.get('locator','root')],False])
        if name=='growl':
            motion=[[float(k),v[0]] for k,v in anim['bones']['root_part']['position'].items()]
        end=release+anim['animation_length']
    # Keep the timeline open through the last seed's delayed sprout.
    if name=='leechseed': release,hit,end=1.25,1.85,3.05
    if name=='thunder': hit=3.3
    if name=='doubleteam': end=1.75
    family=next((k for k,ids in {
        'flame':'flamethrower','leaves':'razorleaf magicalleaf','pressure':'hydropump','frost':'icebeam',
        'bolt':'thunderbolt thundershock','rings':'psychic hypnosis confusion disarmingvoice','wave':'surf','column':'waterfall',
        'squirt':'watergun','boulder':'rockslide','claws':'scratch dragonclaw shadowclaw',
        'teeth':'bite crunch icefang firefang thunderfang superfang',
        'punch':'bulletpunch thunderpunch icepunch firepunch closecombat',
        'beam':'hyperbeam psybeam','drain':'absorb','arc':'acid mudbomb sludgebomb rockthrow eggbomb',
        'flash':'quickattack pound bodyslam stomp','swirl':'flamecharge flamewheel',
        'spray':'ember dragonbreath powdersnow icywind fairywind bubblebeam',
        'web':'stringshot','orb':'shadowball aurasphere','spike':'hornattack','quake':'bulldoze',
        'dust':'playrough','dash':'seismictoss','cut':'aerialace','tongue':'lick',
    }.items() if name in ids.split()),None)
    if name not in active or not family:
        family={'solarbeam':'solar','growl':'recoil'}.get(name,'snowstorm' if definitions else None)
    supported=family and name not in uncertain
    status='Partially supported' if supported else 'Unsupported'
    if supported:
        file=Path('effects/generated/particles')/(name+'.json')
        file.parent.mkdir(exist_ok=True)
        if definitions:
            file.write_text(json.dumps(definitions,sort_keys=True,separators=(',',':'))+'\n')
        index[name]=dict(release=round(release,3),hit=round(hit,3),end=round(end,3),
            family=family if supported else None,emitters=emitters,sounds=sorted(audio),source=str(source) if source.exists() else str(mine) if mine.exists() else 'data/cobblemon/action_effects/moves/'+name+'.json',status=status)
    renderer=renderers.get(name,'Bedrock')
    web=' + '.join(filter(None,[family if family in ('flame','pressure','squirt','beam','web','frost','rings','wave','column','quake','boulder','solar','recoil') or name in ('thunderbolt','aurasphere') else '', 'Snowstorm' if definitions else ''])) if supported else '—'
    visual='Compared with game' if name in compared else 'Browser still' if name in inspected else 'Unverified'
    data_source='Move JSON' if source.exists() else 'Mod action' if mine.exists() else 'Cobblemon 1.8.4 action'
    if supported:
        if name not in active and name not in bites:
            index[name]['effectOnly']=True
            if motion: index[name]['recoil']=motion
        if name in own and not mine.exists(): index[name]['own']=own[name]
        index[name].update(renderer=renderer,web=web,timing='ticks' if source.exists() else 'action timeline + contact estimate')
    if name in battle:
        b=battle[name]
        web+=f" ({b['kind']} · {b['id']} · {b['learned']} · {b['clip']})"
    elif supported and name in bites: web+=' (shared bite)'
    elif supported and name not in active: web+=' (effect only)'
    cues=', '.join(a[1] for a in audio) if supported else ''
    report.append(f"| {name} | {renderer} | {web} | {data_source} `{name}.json` | {visual} | {cues or '—'} | {status} | {release:.2f} / {hit:.2f} |")
partial=sum(bool(i['family']) for i in index.values())
alone=set(bites)-active
report.insert(3,f"\n{len(catalog)} catalog moves · {len(active)} dedicated · {len(battle)} compatible battle poses · {len(alone)} with the shared bite · {partial-len(active)-len(battle)-len(alone)} effect-only studies · {len(catalog)-partial} unsupported · {sum(bool(i['sounds']) for i in index.values())} with sound cues · {len(compared)} visually compared · 0 certified matches.")
leaf=json.loads(z.read('assets/cobblemon/bedrock/particles/moves/razorleaf/razorleaf_actor.particle.json'))['particle_effect']
index['magicalleaf']['curves']=index['razorleaf']['curves']={k.split('.')[1]:v['nodes'] for k,v in leaf['curves'].items()}
painter=(root/'Painter.kt').read_text()
palette=[int(n,16) for n in painter.split('val FIRE = Palette(intArrayOf(')[1].split(')')[0].split(', ')]
for key in ('fire/cloudyfire_white','fire/ember','electricity/electricity_yellow','water/fishsplash','psychic/psyring1','psychic/psyring2'):
    assert texture('textures/particle/generic/'+key)
for filename,data in [('textures',dict(url=pin['url'],assets=sprites)),('flame',dict(palette=palette,**index['flamethrower']))]:
    Path('effects/generated/'+filename+'.json').write_text(json.dumps(data,sort_keys=True,indent=2)+'\n')
for path,data in [('moves',index),('audio',dict(url=pin['url'],assets=assets))]:
    Path('src/data/'+path+'-index.json').write_text(json.dumps(data,ensure_ascii=False,sort_keys=True,indent=2)+'\n')
subprocess.run(['node','models/sample-effects.mjs'],check=True)
subprocess.run(['node','models/sample-framing.mjs'],check=True)
Path('models/move-coverage.md').write_text('\n'.join(report)+'\n')
print(len(catalog),'moves,',len(active),'attacks,',sum(bool(i['family']) for i in index.values()),'partial,',len(assets),'audio ranges')

sources=[*root.glob('*.kt'),*Path('../src/main/resources/data/companions/companions/moves').glob('*.json'),
    *Path('../src/main/kotlin/dev/companions/action').glob('*MoveCatalog.kt'),Path('../src/main/kotlin/dev/companions/OfficialEffect.kt'),
    Path('../src/client/kotlin/dev/companions/FieldSoundController.kt'),Path('../reference/test-deps.json'),Path('models/move-index.py'),Path('models/sample-effects.mjs'),Path('src/data/battle.json'),Path('src/data/battle-index.json'),Path('models/battle.py'),Path('effects/runtime/sprites.js'),Path('effects/runtime/expression.js'),Path('effects/runtime/context.js'),Path('src/components/miniature.js'),
    *(Path('public/previews')/(key.split('/')[1]+'.glb') for key in json.loads(Path('src/data/cast-bounds.json').read_text())),
    Path('src/data/cast-bounds.json'),Path('models/sample-framing.mjs'),Path('src/components/battle.js'),
    Path('src/components/move-effects.js'),Path('src/components/particles.js'),*Path('effects/renderers').glob('*.js'),
    Path('src/data/moves-index.json'),Path('src/data/audio-index.json'),Path('models/move-coverage.md'),*Path('effects/generated').rglob('*.json')]
Path('effects/provenance.json').write_text(json.dumps({str(f):hashlib.sha256(f.read_bytes()).hexdigest() for f in sources},sort_keys=True,indent=2)+'\n')
