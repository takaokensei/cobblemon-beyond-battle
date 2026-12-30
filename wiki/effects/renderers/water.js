import {Vector3} from 'three';
import {sprites} from '../runtime/sprites.js';

// HydroPump.paint and WaterGun.paint at hold power zero. Jet age is in ticks.
export function water(pivot,world,redraw){
  const batch=sprites(pivot,'textures/particle/generic/water/fishsplash',600,redraw);
  const axis=new Vector3(),u=new Vector3(),v=new Vector3(),p=new Vector3(),edge=new Vector3(),tip=new Vector3();
  const up=new Vector3(0,1,0),unit=.26;
  const foam=(where,r,frame,i,color=0xffffff)=>batch.put(where,r,r,i*Math.PI/2,color,frame/5,0,.2,1);
  return (move,t)=>{
    batch.reset();
    if(!move)return 0;
    const twin=move.family==='pressure' && world.cannons.every(Boolean);
    const age=(t-move.release)*20;
    const flight=move.family==='squirt'?7:6;
    const tail=Math.max(0,(age-(move.family==='squirt'?12:17))/flight),front=Math.min(1,age/flight);
    if(front<tail)return 0;
    for(let i=1;i<=(twin?2:1);i++){
      if(twin)world.position(world.cannons[i-1],tip);
      else tip.copy(world.origin);
      axis.subVectors(world.target,tip);
      const length=axis.length()/unit;
      axis.normalize();
      u.crossVectors(axis,up).normalize();
      v.crossVectors(u,axis);
      const steps=Math.min(200,Math.max(6,Math.ceil(length*10)));
      for(let k=Math.ceil(tail*steps);k<=Math.floor(front*steps);k++){
        const f=k/steps,x=f*length;
        p.lerpVectors(tip,world.target,f);
        if(move.family==='squirt'){
          const wave=.5+.5*Math.cos(2*Math.PI*(x/1.6-age/4));
          const r=unit*(.09+.11*f)*(.82+.48*wave);
          foam(p,r*1.2,0,k,0x82cfff);
          const a=x*2-age*.38;
          for(const sign of [-1,1]){
            edge.copy(p).addScaledVector(u,sign*r*Math.cos(a)).addScaledVector(v,sign*r*Math.sin(a));
            foam(edge,r,sign===1?2:1,k,sign===1?0xffffff:0xb4f8ff);
          }
        }else{
          const crest=x*3.5-t*27+i;
          const r=unit*(.12+.16*f)*(1+.15*Math.sin(crest));
          foam(p,r*1.25,0,k,0x368df5);
          for(let j=0;j<3;j++){
            const a=crest*.47+j*Math.PI*2/3;
            edge.copy(p).addScaledVector(u,.78*r*Math.cos(a)).addScaledVector(v,.78*r*Math.sin(a));
            foam(edge,.76*r,1,k+j,Math.sin(a)>0?0xacf6ff:0x56ccff);
            if((k+j)%4===0 && Math.cos(crest)>0){
              edge.addScaledVector(u,.6*r*Math.cos(a)).addScaledVector(v,.6*r*Math.sin(a));
              foam(edge,r,2,k);
            }
          }
        }
      }
    }
    return batch.flush();
  };
}
