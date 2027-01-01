// Measure complete casts offline. Never advance a live viewer to find its bounds.
import {readFileSync,writeFileSync,openSync,readSync,closeSync} from 'node:fs';
import {inflateRawSync} from 'node:zlib';
import {createHash} from 'node:crypto';
import {AnimationMixer,Box3,Group,Vector3} from 'three';
import {GLTFLoader} from 'three/addons/loaders/GLTFLoader.js';
import {MeshoptDecoder} from 'three/addons/libs/meshopt_decoder.module.js';
import {stageContext} from '../effects/runtime/context.js';
import {stageEffects} from '../src/components/move-effects.js';
import {frameModel,cameraHeight,cameraDistance} from '../src/components/miniature.js';
import {adapt} from '../src/components/battle.js';
import {previews,moves} from '../src/data/mod.mjs';
import archive from '../src/data/battle-index.json' with {type:'json'};
import battle from '../src/data/battle.json' with {type:'json'};

// Moves with boundary contacts in the 2184d65 browser scan. Include every
// dedicated actor for each, even when the default preview uses only one.
const selected=new Set('blizzard bodyslam bulldoze closecombat crunch dracometeor dragonbreath ember eruption fireblast haze hydropump icebeam icywind lavaplume leafstorm magicalleaf mudbomb playrough powdersnow psychic seismictoss shadowball sludgebomb smokescreen stringshot thunder thundershock thunderbolt'.split(' '));
const output={};
const path='src/data/moves-index.json';
const index=JSON.parse(readFileSync(path));
const jar=openSync('../local/cobblemon.jar','r');
function entry(data,key){
  const [start,end,method,digest]=data.assets[key];
  const raw=Buffer.alloc(end-start+1);
  if(readSync(jar,raw,0,raw.length,start)!==raw.length)throw Error('Incomplete '+key);
  const bytes=method===8?inflateRawSync(raw):raw;
  if(createHash('sha256').update(bytes).digest('hex')!==digest)throw Error('Invalid '+key);
  return bytes;
}
const loader=new GLTFLoader().setMeshoptDecoder(MeshoptDecoder);
for(const {id:name,type} of moves){
  if(!selected.has(name))continue;
  const m=index[name],demo=m.effectOnly ? battle[name] : undefined;
  const actors=demo?[demo]:previews.filter(p=>p.track===name);
  for(const {id} of actors){
    const raw=readFileSync('public/previews/'+id+'.glb');
    const {scene:model,animations}=await loader.parseAsync(raw.buffer.slice(raw.byteOffset,raw.byteOffset+raw.length),'');
    const controller=new AbortController();
    const clip=demo
      ?adapt(model,name,JSON.parse(entry(archive,id)).animations[demo.clip],Math.max(.23,m.release))
      :animations.find(c=>c.name===name);
    if(!clip)throw Error(name+' '+id);
    const pivot=new Group(), mixer=new AnimationMixer(model);
    pivot.add(model);
    const bounds=new Box3();
    mixer.clipAction(clip).play();
    for(let i=0;i<10;i++){
      mixer.setTime(clip.duration*i/10);
      bounds.expandByObject(model);
    }
    const extent=frameModel(model,bounds,1.96);
    const world=stageContext(pivot,model,new Group());
    const move={...m,effectOnly:false};
    world.frame(move,extent);
    const pose=t=>mixer.setTime(Math.min(t,clip.duration-.00001));
    pose(m.release);
    world.aim(move);
    const file='effects/generated/particles/'+name+'.json';
    const fx=stageEffects(pivot,world,()=>{},controller.signal,false,{
      ['../../'+file]:()=>JSON.parse(readFileSync(file))
    });
    await fx.load(name,move);
    // Support distances along the horizontal axis and both vertical
    // directions, including the miniature camera's downward pitch.
    const directions=Array.from({length:12},(_,i)=>{
      const a=Math.PI*i/6;
      return [Math.cos(a),Math.sin(a)];
    });
    const reach=Array(36).fill(-Infinity);
    const pitch=Math.atan2(cameraHeight,cameraDistance),up=Math.cos(pitch),depth=Math.sin(pitch);
    function add(x,y,z,w,h=w){
      for(let i=0;i<12;i++){
        const [c,s]=directions[i];
        const vertical=up*y+depth*(s*x-c*z);
        reach[i]=Math.max(reach[i],c*x+s*z+w);
        reach[i+12]=Math.max(reach[i+12],vertical+h);
        reach[i+24]=Math.max(reach[i+24],-vertical+h);
      }
    }
    // The normalized, animated actor box and the endpoints stay in shot
    // even when the effect itself has no visible particle at that point.
    for(const x of [-1,1])for(const y of [-1,1])for(const z of [-1,1]){
      add(x*extent.x/2,y*extent.y/2,world.offset+z*extent.z/2,0);
    }
    for(const v of [world.launch,world.target])add(v.x,v.y,v.z,.1);
    for(let i=0;i<=Math.ceil(30*(Math.max(clip.duration,m.end+.45)+.24));i++){
      pose(i/30);
      fx.draw(name,move,type,i/30,true);
      for(const mesh of pivot.children){
        if(!mesh.visible||!mesh.geometry)continue;
        if(mesh.isInstancedMesh){
          const a=mesh.instanceMatrix.array;
          for(let j=0;j<mesh.count*16;j+=16){
            add(a[j+12],a[j+13],a[j+14],Math.hypot(...a.subarray(j,j+12))*.5);
          }
        }else{
          const {centerTurn:p,extentUV:s,tileAlpha:a}=mesh.geometry.attributes;
          if(!p)continue;
          for(let j=0;j<mesh.geometry.instanceCount;j++){
            if(a.getZ(j)<.1)continue;
            const w=s.getX(j),h=s.getY(j);
            const defines=mesh.material.defines;
            const r=Math.hypot(w,h);
            const upright=defines.UPRIGHT;
            add(p.getX(j),p.getY(j),p.getZ(j),upright?w:r,upright?h:r);
          }
        }
      }
    }
    if(!reach.every(Number.isFinite))throw Error('Invalid envelope '+name);
    output[name+'/'+id]=reach.map(v=>Math.ceil(v*100));
    controller.abort();
  }
}
closeSync(jar);
const rows=Object.entries(output).map(([key,values])=>'  '+JSON.stringify(key)+': '+JSON.stringify(values));
writeFileSync('src/data/cast-bounds.json','{\n'+rows.join(',\n')+'\n}\n');
