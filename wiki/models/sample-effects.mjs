// Pick a visible reduced-motion frame with the actual renderer, without a GL context.
import {readFileSync,writeFileSync} from 'node:fs';
import {Group,Vector3} from 'three';
import {snowstorm} from '../effects/renderers/snowstorm.js';
import {stageContext} from '../effects/runtime/context.js';

const path='src/data/moves-index.json';
const moves=JSON.parse(readFileSync(path));
for (const [name,move] of Object.entries(moves)) {
  if (!move.effectOnly || move.family!=='snowstorm') continue;
  const pivot=new Group(), model=new Group();
  model.name='locator_mouth';
  pivot.add(model);
  const world=stageContext(pivot,model,new Group());
  world.frame(move,new Vector3(1,1,1));
  world.aim(move);
  const controller=new AbortController();
  const file='effects/generated/particles/'+name+'.json';
  const snow=snowstorm(pivot,world,()=>{},controller.signal,{
    ['../../'+file]:()=>JSON.parse(readFileSync(file))
  });
  await snow.load(name,move);
  let best=0;
  const heights=[],radii=[];
  for(let i=0;i<(move.end+.4)*30;i++){
    const t=i/30;
    snow.draw(name,t,true);
    let score=0;
    for(const mesh of pivot.children.filter(o=>o.isMesh && o.visible)){
      const {centerTurn:p,extentUV:s,tileAlpha:a}=mesh.geometry.attributes;
      for(let j=0;j<mesh.geometry.instanceCount;j++){
        if(a.getZ(j)>.15 && s.getX(j)*s.getY(j)>.0001){
          heights.push(p.getY(j)+s.getY(j));
          radii.push(Math.hypot(p.getX(j),p.getZ(j))+s.getX(j));
        }
        if(Math.abs(p.getY(j))<.95 && Math.abs(p.getZ(j))<1.7 && a.getZ(j)>.1)
          score+=Math.min(.04,s.getX(j)*s.getY(j))*a.getZ(j);
      }
    }
    // Prefer a developed flipbook frame over an equally sized first tile.
    if(score>best || (score===best && t-move.still<.15 && t-move.release<.16)){best=score;move.still=Number(t.toFixed(3))}
  }
  const extent=xs=>Number((xs.sort((a,b)=>a-b)[Math.floor(xs.length*.97)]||0).toFixed(3));
  move.framing=[extent(heights),extent(radii)];
  if(name==='swordsdance'){
    const actor=JSON.parse(readFileSync(file)).swordsdance_actor;
    move.end=move.emitters[0][0]+actor.components.emitter_lifetime_once.active_time;
    move.still=move.end-.45;
  }
  const eye=move.emitters.find(e=>e[2].includes('eye'));
  if(eye)move.still=eye[0]+.12;
  if(name==='tailwhip')move.still=1.39;
  if(name==='frustration')move.still=1.39;
  controller.abort();
  if(!best) throw Error('No visible frame: '+name);
}
writeFileSync(path,JSON.stringify(moves,null,2)+'\n');
