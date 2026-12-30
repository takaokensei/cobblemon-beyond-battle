import {Vector3} from 'three';
import {sprites} from '../runtime/sprites.js';
import {value,curves} from '../runtime/expression.js';
import {chance} from './flame.js';


const clamp=x=>Math.min(1,Math.max(0,x));
const deg=Math.PI/180;
function rgba(c,v){
  if(Array.isArray(c))return c.map(x=>clamp(value(x,v,1)));
  if(typeof c==='string'&&c.startsWith('#')){
    const n=Number.parseInt(c.slice(1),16);
    return [(n>>16&255)/255,(n>>8&255)/255,(n&255)/255,c.length===9?(n>>>24)/255:1];
  }
  if(!c?.gradient)return [1,1,1,1];
  const keys=Object.keys(c.gradient).sort((a,b)=>+a- +b);
  const time=value(c.interpolant,v);
  const i=keys.findIndex(k=>+k>=time);
  if(i<=0)return rgba(c.gradient[keys[i<0?keys.length-1:0]],v);
  const a=keys[i-1],b=keys[i],f=(time-a)/(b-a);
  const to=rgba(c.gradient[b],v);
  return rgba(c.gradient[a],v).map((x,j)=>x+(to[j]-x)*f);
}
function vector(out,values,v){
  return out.set(value(values?.[0],v),value(values?.[1],v),value(values?.[2],v));
}

// Evaluate one bounded emission from its birth time. Dynamic motion integrates
// constant acceleration and linear drag analytically, independent of RAF rate.
function emitter(parent,def,world,at,target,loc,draw){
  const root=loc.includes("root"),eye=loc.includes("eye");
  const c=def.components, bill=c.particle_appearance_billboard;
  if(!bill||!def.texture||def.texture.endsWith('/invisible'))return;
  const batch=sprites(parent,def.texture,96,draw);
  // Tiny eye highlights should stay on the moving face, above the eyelid.
  if(eye){batch.mesh.material.depthTest=false;batch.mesh.material.depthWrite=false}
  const uv=bill.uv||{},flip=uv.flipbook,tw=uv.texture_width||1,th=uv.texture_height||1;
  const shape=c.emitter_shape_sphere||c.emitter_shape_disc||c.emitter_shape_box||c.emitter_shape_point||{};
  const p=new Vector3(),dir=new Vector3(),origin=new Vector3(),acc=new Vector3();
  const v={entity_height:1.6,entity_width:1,entity_radius:.5,entity_size:1,entity_scale:1};
  // Literal author defaults only. Live aim below overrides example target deltas.
  for(const [,key,n] of (c.emitter_initialization?.creation_expression||'').matchAll(/v\.(entity_\w+)=(\d+(?:\.\d+)?);/g))v[key]=Number(n);
  v.emitter_random_1=chance(at+1,7);
  const size=.28;
  const grad=c.particle_appearance_tinting?.color;
  const instant=c.emitter_rate_instant,continuous=c.emitter_rate_steady;
  const spin=c.particle_initial_spin,motion=c.particle_motion_dynamic,param=c.particle_motion_parametric;
  const ttl=c.particle_lifetime_expression?.max_lifetime;
  return {
    batch,
    sample(t,budget){
      batch.reset();
      const elapsed=t-at;
      if(elapsed<0||budget<=0)return 0;
      origin.copy(target?world.target:eye?world.origin:world.launch);
      if(root&&!target)origin.set(0,-world.floor.constant,world.offset);
      if(root && def.source.includes('/tailwhip/') && world.offset){
        origin.y+=world.floor.constant*.6;
        origin.z+=.5;
      }
      const dest=world.target;
      v.target_deltax=(origin.x-dest.x)/size;
      v.target_deltay=(dest.y-origin.y)/size;
      v.target_deltaz=(origin.z-dest.z)/size;
      v.target_distance=origin.distanceTo(dest)/size;
      v.emitter_age=elapsed;
      v.emitter_lifetime=value((c.emitter_lifetime_once||c.emitter_lifetime_looping)?.active_time,v,.1);
      const rate=instant?0:Math.min(240,value(continuous?.spawn_rate,v,1));
      const max=instant?value(instant.num_particles,v,1):Math.min(value(continuous?.max_particles,v,96),Math.ceil(rate*v.emitter_lifetime));
      let used=0;
      for(let i=0;i<Math.min(max,96)&&used<budget;i++){
        const born=rate?i/rate:0,age=elapsed-born;
        if(age<0)break;
        v.emitter_age=born;
        v.particle_age=age;
        for(let j=1;j<=4;j++)v['particle_random_'+j]=chance(i+1,j);
        const life=v.particle_lifetime=value(ttl,v,1);
        if(age>=life)continue;
        curves(def.curves,v);
        vector(p,shape.offset,v);
        const a=v.particle_random_1*Math.PI*2,y=c.emitter_shape_disc?0:2*v.particle_random_2-1;
        const r=Math.sqrt(1-y*y);
        dir.set(Math.cos(a)*r,y,Math.sin(a)*r);
        if(c.emitter_shape_box){
          vector(acc,shape.half_dimensions,v);
          dir.set(2*v.particle_random_1-1,2*v.particle_random_2-1,2*v.particle_random_3-1);
          if(shape.surface_only){
            const side=Math.floor(v.particle_random_4*6);
            dir.setComponent(side%3,side<3?-1:1);
          }
          p.add(dir.multiply(acc));
          dir.normalize();
        }
        if(Array.isArray(shape.plane_normal))dir.applyAxisAngle(new Vector3(1,0,0),Math.atan2(shape.plane_normal[2],shape.plane_normal[1]));
        if(shape.radius)p.addScaledVector(dir,value(shape.radius,v)*(shape.surface_only?1:c.emitter_shape_disc?Math.sqrt(v.particle_random_3):Math.cbrt(v.particle_random_3)));
        if(Array.isArray(shape.direction))vector(dir,shape.direction,v).normalize();
        if(shape.direction==='inwards')dir.negate();
        if(param?.relative_position){
          vector(p,param.relative_position,v);
          // Snowstorm uses a 2.4 multiplier for the actor-to-target delta in the leaf rig.
          if(def.curves['variable.leafrise']){
            const f=clamp(2*age/life-1);
            p.z+=1.4*v.target_deltaz*f;
            p.y-=1.4*v.target_deltay*f;
          }
        }else{
          if(Array.isArray(c.particle_initial_speed))vector(dir,c.particle_initial_speed,v);
          else dir.multiplyScalar(value(c.particle_initial_speed,v));
          const drag=value(motion?.linear_drag_coefficient,v);
          const travel=drag>0?(1-Math.exp(-drag*age))/drag:age;
          p.addScaledVector(dir,travel).addScaledVector(vector(acc,motion?.linear_acceleration,v),drag>0?(age-travel)/drag:age*age/2);
        }
        p.multiplyScalar(size).add(origin);
        const collision=c.particle_motion_collision;
        if(collision && motion && p.y<-world.floor.constant && origin.y>=-world.floor.constant){
          if(collision.expire_on_contact)continue;
          p.y=-world.floor.constant+(-world.floor.constant-p.y)*value(collision.coefficient_of_restitution,v);
        }
        v.emitter_age=elapsed;
        let w=value(bill.size?.[0],v,.12)*size,h=value(bill.size?.[1],v,.12)*size;
        if(def.texture.endsWith('/smallbeam') && bill.facing_camera_mode==='lookat_direction'){
          // Original sheet extends from its midpoint. Anchor the active half
          // between the two stage markers and follow the send curve.
          const f=clamp(v.send??1);
          p.lerpVectors(origin,dest,f*.5);
          w=origin.distanceTo(dest)*f*.5;
        }
        const [red,green,blue,alpha=1]=rgba(grad,v);
        const rgb=(Math.round(red*255)<<16)|(Math.round(green*255)<<8)|Math.round(blue*255);
        const n=Math.max(1,value(flip?.max_frame,v,1));
        const frame=Math.floor(flip?.stretch_to_lifetime?age/life*n:age*value(flip?.frames_per_second,v));
        const idx=flip?.loop?frame%n:Math.min(n-1,frame);
        const base=flip?.base_UV||uv.uv,step=flip?.step_UV,dim=flip?.size_UV||uv.uv_size;
        const x=value(base?.[0],v)+idx*value(step?.[0],v);
        const z=value(base?.[1],v)+idx*value(step?.[1],v);
        const turn=value(spin?.rotation,v)+age*value(spin?.rotation_rate,v)+value(param?.direction?.[2],v);
        batch.put(p,w,h,turn*deg,rgb,x/tw,z/th,value(dim?.[0],v,tw)/tw,value(dim?.[1],v,th)/th,alpha);
        used++;
      }
      return batch.flush();
    }
  };
}

export function snowstorm(parent,world,redraw,signal,sources){
  let active=[],generation=0,loaded='';
  function clear(){
    generation++;
    loaded='';
    for(const e of active){
      const {mesh}=e.batch;
      mesh.removeFromParent();
      mesh.geometry.dispose();
      mesh.material.dispose();
    }
    active=[];
  }
  signal.addEventListener('abort',clear);
  return {
    async load(name,move){
      clear();
      const read=sources['../../effects/generated/particles/'+name+'.json'];
      if(!move||!read)return;
      const current=generation;
      const defs=await read();
      if(signal.aborted||generation!==current)return;
      function add(at,key,loc,target,depth=0){
        const def=defs[key];
        if(!def||depth>3||active.length>=12)return;
        if(key.endsWith('eggmiss')||key==='icebeam_actorpilot'||(name==='hydropump'&&world.cannons.every(Boolean)&&key.startsWith('hydropump_actor')))return;
        const e=emitter(parent,def,world,at,target,loc,redraw);
        if(e)active.push(e);
        const events=def.components.emitter_lifetime_events;
        const births=events?.creation_event ? [[0,events.creation_event]] : [];
        if(events?.expiration_event && def.components.emitter_lifetime_once){
          births.push([value(def.components.emitter_lifetime_once.active_time,{}),events.expiration_event]);
        }
        for(const [delay,event] of [...births,...Object.entries(events?.timeline||{})]){
          for(const id of [event].flat()){
            const child=def.events[id]?.particle_effect?.effect;
            if(child)add(at+Number(delay),child.split(':').pop(),loc,target,depth+1);
          }
        }
      }
      for(const args of move.emitters)add(...args);
      loaded=name;
      redraw();
    },
    draw(name,t,enabled){
      let count=0;
      for(const e of active){
        if(!enabled)e.batch.reset();
        else count+=e.sample(t,320-count);
      }
      return {count,available:loaded===name && active.length>0};
    }
  };
}
