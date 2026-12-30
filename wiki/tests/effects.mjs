import assert from 'node:assert/strict';
import {readFile} from 'node:fs/promises';
import {Group,Vector3} from 'three';
import {GLTFLoader} from 'three/addons/loaders/GLTFLoader.js';
import {MeshoptDecoder} from 'three/addons/libs/meshopt_decoder.module.js';
import {previews} from '../src/data/mod.mjs';
import moves from '../src/data/moves-index.json' with {type:'json'};
import sounds from '../src/data/audio-index.json' with {type:'json'};
import textures from '../effects/generated/textures.json' with {type:'json'};
import {stageContext} from '../effects/runtime/context.js';
import {flame} from '../effects/renderers/flame.js';
import {compile} from '../effects/runtime/expression.js';
import '../effects/check.mjs';

assert.equal(compile('math.sin(90) * (v.particle_age < 1 ? 3 : 2)')({particle_age:.5}),3);
for(const bad of ['window.alert(1)','v.age=5','math.constructor(1)','v.foo.bar'])assert.throws(()=>compile(bad));
const loader=new GLTFLoader().setMeshoptDecoder(MeshoptDecoder);
let attacks=0;
for(const {id,track,kind} of previews){
  if(kind!=='attack')continue;
  const move=moves[track];
  assert.ok(move.family && move.release<=move.hit && move.hit<=move.end,track);
  const bytes=await readFile('public/previews/'+id+'.glb');
  const {scene}=await loader.parseAsync(bytes.buffer.slice(bytes.byteOffset,bytes.byteOffset+bytes.length),'');
  const pivot=new Group();
  pivot.add(scene);
  const world=stageContext(pivot,scene,new Group());
  world.frame(move,new Vector3(1,1,1));
  assert.ok(world.locate(move),id+' '+track);
  world.aim(move);
  assert.ok(world.launch.distanceTo(world.target)>.01,id+' '+track);
  for(const [at,key] of move.sounds)assert.ok(at>=0 && sounds.assets[key],track+' '+key);
  if(move.emitters.length){
    const definitions=JSON.parse(await readFile('effects/generated/particles/'+track+'.json'));
    for(const [,key] of move.emitters)assert.ok(definitions[key],key);
    for(const def of Object.values(definitions))if(def.texture)assert.ok(textures.assets[def.texture]);
  }
  attacks++;
}
const parent=new Group(),fire=flame(parent,.22);
const start=new Vector3(.1,.2,0),end=new Vector3(0,0,-1.65);
const frames=t=>{
  const count=fire(start,end,t,true);
  assert.ok(count<=432 && count>0);
  return parent.children.filter(o=>o.isMesh).map(({geometry:g})=>{
    const positions=g.attributes.centerTurn.array.slice(0,4*g.instanceCount);
    assert.ok(positions.every(Number.isFinite));
    return positions;
  });
};
const [jet]=frames(.401);
assert.ok(new Vector3().fromArray(jet).distanceTo(start)<.03);
const shot=frames(.89);
frames(1.34);
assert.deepEqual(frames(.89),shot);
assert.equal(fire(start,end,.89,false),0);
assert.ok(parent.children.every(o=>!o.visible));
console.log(attacks,'attack sockets and timelines, indexed assets, expression boundaries and deterministic flame buffers passed');

const studies=Object.entries(moves).filter(([,m])=>m.effectOnly);
for(const [name,m] of studies){
  assert.ok(m.release<=m.hit && m.hit<=m.end,name);
  if(m.family==='snowstorm')assert.ok(m.still>=0 && m.still<m.end+.45,name);
  for(const [,key] of m.sounds)assert.ok(sounds.assets[key],name);
}
console.log(studies.length,'effect-only timelines checked');

// The last seed has expired by 2.55s. Only children at the landing site
// should remain, even if playback jumps straight there from the start.
const {snowstorm}=await import('../effects/renderers/snowstorm.js');
const pivot=new Group(),actor=new Group(),abort=new AbortController();
actor.name='locator_mouth';
pivot.add(actor);
const world=stageContext(pivot,actor,new Group());
world.frame(moves.leechseed,new Vector3(1,1,1));
world.aim(moves.leechseed);
const seeds=snowstorm(pivot,world,()=>{},abort.signal,{
  '../../effects/generated/particles/leechseed.json':async()=>JSON.parse(await readFile('effects/generated/particles/leechseed.json'))
});
await seeds.load('leechseed',moves.leechseed);
function sprouts(){
  const {count}=seeds.draw('leechseed',2.55,true);
  assert.ok(count>0 && count<=320);
  const positions=pivot.children.filter(o=>o.isMesh && o.visible).flatMap(({geometry:g})=>
    Array.from({length:g.instanceCount},(_,i)=>new Vector3().fromBufferAttribute(g.attributes.centerTurn,i)));
  assert.ok(positions.some(p=>p.distanceTo(world.target)<.25));
  return positions;
}
const landed=sprouts();
assert.equal(seeds.draw('leechseed',1,true).count,0);
assert.deepEqual(sprouts(),landed);
assert.equal(seeds.draw('leechseed',2.55,false).count,0);
abort.abort();
assert.deepEqual(pivot.children,[actor]);
for(const bolt of ['actorbolt','bigbolt'])assert.ok(textures.assets['textures/particle/moves/thunder_'+bolt]);
console.log('Seed expiration, reverse seeking, cleanup and both Thunder sheets passed');

// Exercise the sampled support planes through a full rotation. The camera
// should fit both opposing edges, including at negative yaw and after a
// resize, without advancing animation time or moving the contact shadow.
const {default:casts}=await import('../src/data/cast-bounds.json',{with:{type:'json'}});
const {OrthographicCamera}=await import('three');
const {cameraHeight,cameraDistance}=await import('../src/components/miniature.js');
assert.equal(new Set(Object.keys(casts).map(key=>key.split('/')[0])).size,29);
for(const [key,reach] of Object.entries(casts)){
  assert.equal(reach.length,36,key);
  assert.ok(reach.every(Number.isFinite),key);
  const rig=new Group(),body=new Group(),shadow=new Group();
  rig.add(body,shadow);
  const camera=new OrthographicCamera();
  camera.position.set(0,cameraHeight,cameraDistance);
  camera.lookAt(0,0,0);
  const stage=stageContext(rig,body,shadow,camera);
  stage.frame({...moves[key.split('/')[0]],effectOnly:false},new Vector3(1,1,1),reach);
  const contact=shadow.position.clone();
  for(const ratio of [.85,1.5,4]){
    camera.right=Math.max(ratio,1);
    camera.top=Math.max(1,1/ratio);
    for(let i=-6;i<6;i++){
      rig.rotation.y=i*Math.PI/6;
      stage.compose();
      const x=rig.position.x,y=rig.position.y*Math.cos(camera.rotation.x);
      const j=(i+12)%12;
      const horizontal=Math.max(reach[j]/100+x,reach[(j+6)%12]/100-x);
      const vertical=Math.max(reach[j+12]/100+y,reach[j+24]/100-y);
      assert.ok(horizontal*camera.zoom<camera.right && vertical*camera.zoom<camera.top,key);
      assert.ok(camera.zoom>0 && camera.zoom<=1,key);
      assert.deepEqual(shadow.position,contact);
    }
  }
}
console.log(Object.keys(casts).length,'actor-specific casts fit 12 angles at three aspect ratios');
