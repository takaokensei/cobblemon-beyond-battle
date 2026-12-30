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
  for(let i=0;i<(move.end+.4)*30;i++){
    const t=i/30;
    snow.draw(name,t,true);
    let score=0;
    for(const mesh of pivot.children.filter(o=>o.isMesh && o.visible)){
      const {centerTurn:p,extentUV:s,tileAlpha:a}=mesh.geometry.attributes;
      for(let j=0;j<mesh.geometry.instanceCount;j++){
        if(Math.abs(p.getY(j))<.95 && Math.abs(p.getZ(j))<1.7 && a.getZ(j)>.1)
          score+=Math.min(.04,s.getX(j)*s.getY(j))*a.getZ(j);
      }
    }
    if(score>best){best=score;move.still=Number(t.toFixed(3))}
  }
  controller.abort();
  if(!best) throw Error('No visible frame: '+name);
}
writeFileSync(path,JSON.stringify(moves,null,2)+'\n');
