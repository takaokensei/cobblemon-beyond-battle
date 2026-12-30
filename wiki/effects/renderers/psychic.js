import {Vector3} from 'three';
import {sprites} from '../runtime/sprites.js';

// PsychicWave.paintRings1/2. Uncharged, one stage unit per 4.5 blocks.
export function psychic(parent,world,redraw){
  const first=sprites(parent,'textures/particle/generic/psychic/psyring1',22,redraw);
  const echo=sprites(parent,'textures/particle/generic/psychic/psyring2',5,redraw);
  const p=new Vector3(),unit=.22;
  function ring(batch,r,f,i,tint){
    batch.put(p,r*unit,r*unit,i*Math.PI/2,tint,Math.min(8,Math.floor(f*9))/9,0,1/9,1);
  }
  return (move,time)=>{
    first.reset();
    echo.reset();
    if(!move)return 0;
    const age=time*20,impact=(time-move.hit)*20;
    const {origin,target}=world;
    if(time<move.release){
      p.copy(origin);
      for(let i=0;i<3;i++){
        const f=(age*.10+i/3)%1;
        ring(first,.85*(1-f)+.12,f,i,0xf5b5ff);
      }
    }else if(time<move.hit+.35){
      const n=Math.min(22,Math.max(5,Math.floor(origin.distanceTo(target)/unit*1.1)));
      for(let i=0;i<n;i++){
        const f=(i/n+age*.13)%1;
        p.lerpVectors(origin,target,f);
        ring(first,.22+.34*Math.sin(f*Math.PI),f*.85+.1,i,0xf08cff);
      }
      for(let i=0;i<4;i++){
        const f=(i/4+age*.09)%1;
        p.lerpVectors(origin,target,f);
        ring(echo,.36+.22*f,f*.9,i,0xff9df7);
      }
    }
    if(impact>=0 && impact<44){
      p.copy(target).addScaledVector(world.normal,.08*unit);
      ring(echo,.35+impact/44*1.55,impact/44,0,0xd96bff);
    }
    return first.flush()+echo.flush();
  };
}
