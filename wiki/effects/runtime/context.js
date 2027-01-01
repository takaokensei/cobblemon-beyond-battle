import {Box3,Plane,Ray,Vector3} from 'three';

const short=new Set(['teeth','punch','flash','claws','spike','dust','dash','cut','tongue']);
export function stageContext(pivot,model,shade,camera){
  const bones=new Map();
  model.traverse(o=>bones.set(o.name,o));
  const node=name=>bones.get('locator_'+name);
  const position=(socket,p)=>pivot.worldToLocal(socket.getWorldPosition(p));
  const upper=node('jaw_upper'), lower=node('jaw_lower');
  const cannons=[node('cannon1')||node('cannon_left'),node('cannon2')||node('cannon_right')];
  const origin=new Vector3(),target=new Vector3(),other=new Vector3(),launch=new Vector3();
  const floor=new Plane(new Vector3(0,1,0)),normal=new Vector3(0,0,1);
  const box=new Box3(),ray=new Ray(),half=new Vector3(.25,.3,.09);
  let height=1,radius=0,cast;
  let close=false,range=0,offset=0;
  function locate(move){
    const family=move.family;
    const hand=['punch','claws'].includes(family);
    const loc=move.emitters.find(e=>!e[3])?.[2]?.[0];
    const socket=(loc==='eye' && (node('eye')||node('eye_left')||node('eye_right'))) ||
      (hand && (node('hand')||node('hand_primary')||node('physical')||bones.get('hand_right')||bones.get('arm_right3'))) ||
      (family==='leaves' && node('middle')) || (family==='bolt' && (node('special')||node('special1'))) ||
      (loc && !['root','target','middle'].includes(loc) && node(loc)) || node('mouth') || node('special') || node('face') || node('head') ||
      bones.get('jaw') || bones.get('head') || node('eye') || node('face_right') || node('eye_left');
    if(move.renderer==='PsychicWave.kt' && node('hand_primary') && node('hand_secondary'))
      position(node('hand_primary'),origin).lerp(position(node('hand_secondary'),other),.5);
    else if(move.renderer==='AuraSphere.kt' && node('aura_left') && node('aura_right'))
      position(node('aura_left'),origin).lerp(position(node('aura_right'),other),.5);
    else if(loc==='eye' && socket)position(socket,origin);
    else if(upper && lower && !hand && !['leaves','bolt','rings','wave','column','quake','cut','dust'].includes(family))
      position(upper,origin).lerp(position(lower,other),.5);
    else if(socket)position(socket,origin);
    else return null;
    return origin;
  }
  const tailTip=node('tail_tip')||node('tail')||bones.get('tail3')||bones.get('tail2')||bones.get('tail');
  function tail(point){
    if(tailTip)position(tailTip,point).z+=.2;
  }
  function frame(move,extent,envelope){
    cast=envelope;
    // Stable envelope across playback. Reserve space below the actor too.
    height=Math.min(2.4,Math.max(1,move?.framing?.[0]||1));
    radius=Math.min(2.7,(move?.framing?.[1]||0)+(move?.framing && !move.effectOnly ? .52 : 0));
    close=short.has(move?.family);
    offset=move?.effectOnly ? .84 : move?.family?(close?.12:.52):0;
    range=move?.effectOnly ? .84 : move?.family?(close?.69:1.36):0;
    // The rear swipe uses the opposite side of the stage from a projectile.
    if(move?.emitters?.some(e=>e[1]==='tailwhip_actor'))offset=-.22;
    model.position.z+=offset;
    floor.constant=extent.y/2;
    shade.position.set(0,-floor.constant,offset);
    shade.scale.set(Math.max(.36,extent.x*.64),Math.max(.35,extent.z*.55),1);
  }
  function aim(move){
    if(!move?.family || !locate(move))return;
    launch.copy(origin);
    target.set(0,Math.max(-floor.constant+.1,Math.min(.25,origin.y*.42)),-range-half.z);
    if(move.family==='flame')target.y=Math.max(-floor.constant+.14,origin.y-.05);
    box.min.copy(target).sub(half);
    box.max.copy(target).add(half);
    ray.origin.copy(launch);
    ray.direction.subVectors(target,launch).normalize();
    ray.intersectBox(box,target);
  }
  function compose(padding=1){
    if(cast){
      // Each direction lies between two sampled support planes. Blend
      // their distances with sine weights to enclose the intermediate
      // view too. Only rotation and viewport changes affect composition.
      const yaw=pivot.rotation.y, step=Math.PI/6;
      const t=yaw/step, i=Math.floor(t), f=t-i;
      const a=Math.sin((1-f)*step)/Math.sin(step), b=Math.sin(f*step)/Math.sin(step);
      const reach=(band,turn=0)=>{
        const n=((i+turn)%12+12)%12;
        return (cast[band+n]*a+cast[band+(n+1)%12]*b)/100;
      };
      const left=reach(0,6),right=reach(0),top=reach(12),bottom=reach(24);
      pivot.position.x=(left-right)/2;
      pivot.position.y=(bottom-top)/(2*Math.cos(camera.rotation.x));
      const usable=2*.945; // Leave a small margin for motion between samples.
      const zoom=Math.min(1,usable*camera.right/(left+right),usable*camera.top/(top+bottom));
      if(camera.zoom!==zoom){camera.zoom=zoom;camera.updateProjectionMatrix()}
      return;
    }
    const extent=range?Math.max(1,Math.abs(Math.sin(pivot.rotation.y))*range+(close?.18:.41)):1;
    const side=Math.sin(pivot.rotation.y);
    const shift=Math.max(0,(radius-1.55)*.38);
    pivot.position.x=shift*side;
    const zoom=padding*Math.min(1,camera.right/Math.max(extent,radius*1.04-shift*Math.abs(side)),camera.top*2/(height+1));
    pivot.position.y=-(height-1)*.5;
    if(camera.zoom!==zoom){camera.zoom=zoom;camera.updateProjectionMatrix()}
  }
  return {get offset(){return offset},frame,aim,compose,tail,locate,position,cannons,launch,origin,target,box,normal,floor};
}
