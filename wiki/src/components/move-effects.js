import {solar} from '../../effects/renderers/solar.js';
import {psychic} from '../../effects/renderers/psychic.js';
import {aura} from '../../effects/renderers/aura.js';
import {bolt} from '../../effects/renderers/bolt.js';
import {snowstorm} from '../../effects/renderers/snowstorm.js';
import {water} from '../../effects/renderers/water.js';
import {Vector3,PointLight} from 'three';
import {particles} from './particles.js';
import {chance,flame} from '../../effects/renderers/flame.js';

const tau=2*Math.PI, clamp=x=>Math.max(0,Math.min(1,x));
const colors={Fire:0xff7224,Water:0x41beff,Ice:0xb8fff8,Electric:0xffdc37,Grass:0x78dc48,
  Dragon:0x9480ff,Psychic:0xfa80d6,Poison:0xae60dc,Rock:0xbf9269,Ground:0xb68350,
  Dark:0xb7a0d8,Ghost:0x995bd2,Fairy:0xffa6cb,Steel:0xc8e6fa};
// All dimensions here are in the normalized turntable space. Source times are seconds.
export function stageEffects(pivot,world,redraw,signal,solarStudy,sources){
  const {origin,target:end}=world;
  const snow=snowstorm(pivot,world,redraw,signal,
    sources ?? import.meta.glob('../../effects/generated/particles/*.json',{import:'default'}));
  let waterJet,wave;
  const capacity=solarStudy?320:180;
  const pool=particles(pivot,[0xffffff],capacity,false), bits=pool.allocate(capacity);
  const light=new PointLight(0xffffff,0,1.6);
  pivot.add(light);
  let fire;
  const other=new Vector3(),start=new Vector3();

  const forward=new Vector3(0,0,1),dir=new Vector3();
  let count=0;
  function put(x,y,z,w,h,d,color,angle=0){
    if(count>=bits.length)return;
    const b=bits[count++];
    b.visible=true;
    b.position.set(x,y,z);
    b.scale.set(w,h,d);
    b.rotation.set(0,0,angle);
    b.userData.tint.setHex(color);
    return b;
  }
  function segment(a,b,w,c){
    dir.subVectors(b,a);
    const part=put((a.x+b.x)/2,(a.y+b.y)/2,(a.z+b.z)/2,w,w,dir.length()+w*.25,c);
    part?.quaternion.setFromUnitVectors(forward,dir.normalize());
  }
  function ring(p,r,c,n=18){
    for(let i=0;i<n;i++){
      const a=tau*i/n;
      put(p.x+r*Math.cos(a),p.y+r*Math.sin(a),p.z,.017,tau*r/n,.014,c,a);
    }
  }
  function draw(name,m,type,t,enabled){
    const ground=-world.floor.constant;
    count=0;
    light.intensity=0;
    for(const b of bits)b.visible=false;
    const family=enabled && m?.family;
    if(fire && family!=='flame')fire(origin,end,0,false);
    const socket=family && world.locate(m);
    const snowFrame=snow.draw(name,t,enabled);
    if(waterJet)waterJet(null);
    if(wave)wave(null);
    if(!family){pool.upload();return 0}
    const {release,hit,end:cut}=m;
    if(!socket){pool.upload();return 0}
    if(['arc','orb','spray','leaves','drain'].includes(family) && t>=release) origin.copy(world.launch);
    const c=colors[type]||0xffcd68;
    const age=t-release, impact=t-hit, progress=clamp(age/Math.max(.05,hit-release));
    const flash=clamp(1-impact/.32);
    light.color.setHex(c);
    light.position.copy(impact>=0?end:origin);
    if(family==='flame'){
      pool.upload();
      fire??=flame(pivot,.221,redraw);
      light.intensity=t<cut+.2?.42:.28*clamp((3.6-t)/1.8);
      return fire(origin,end,t,true,world.normal);
    }
    if(name==='aurasphere'){
      aura(put,chance,origin,end,m,t);
      light.intensity=impact<0?.3:.5*flash;
    }else if(family==='solar'){
      solar(put,segment,origin,end,m,t);
    }else if(family==='bolt'){
      if(name==='thunderbolt'){
        bolt(origin,end,impact*20,segment);
        if(impact>=0 && impact<.55)light.intensity=.38+.22*Math.sin(t*42);
      }
    }else if(family==='pressure'||family==='squirt'){
      waterJet??=water(pivot,world,redraw);
      pool.upload();
      return waterJet(m,t)+snowFrame.count;
    }else if(['beam','frost','web'].includes(family)){
      if(age>=0 && t<cut){
        const beam=name==='hyperbeam'?0xffcb50:c;
        other.lerpVectors(origin,end,progress);
        segment(origin,other,family==='web'?.013:.048,0xffffed);
        for(let i=0;i<32;i++){
          const f=i/32,a=i*1.8+t*16;
          start.lerpVectors(origin,other,f);
          put(start.x+.045*Math.cos(a),start.y+.045*Math.sin(a),start.z,.024,.024,.048,beam,a);
        }
        if(family==='frost'&&impact>=0)for(let i=0;i<14;i++){
          const a=i*tau/14;
          put(end.x+.12*Math.cos(a),end.y+.12*Math.sin(a),end.z,.04,.24*clamp(impact*6),.052,i%2?0x78b8fa:c,a-Math.PI/2);
        }
      }
    }else if(name==='psychic'){
      wave??=psychic(pivot,world,redraw);
      pool.upload();
      return wave(m,t)+snowFrame.count;
    }else if(family==='rings'){
      for(let j=0;j<4;j++){
        const f=(age-j*.1)/Math.max(.43,hit-release);
        if(f>=0&&f<=1)ring(start.lerpVectors(origin,end,f),.22*(.22+.34*Math.sin(Math.PI*f)),j%2?c:0xfde6ff);
      }
    }else if(family==='wave'||family==='column'||family==='quake'){
      if(age>=0 && t<cut)for(let i=0;i<48;i++){
        const f=i/48,h=(.12+.32*chance(i,0))*Math.sin(Math.PI*clamp(age/(cut-release)));
        const column=family==='column';
        put(f*1.5-.75,ground+h/2,column?-.69:-(.15+.7*progress),.075,column?h*2:h,.16,i%3?c:0xfff5db);
      }
    }else if(family==='boulder'){
      for(let i=0;i<6;i++){
        const f=(impact+.45-i*.09)/.45;
        if(f<0||f>=1)continue;
        put((chance(i,1)-.5)*.72,ground+1.3*(1-f),-.68,.13,.15,.13,c,t*6);
      }
    }
    if(['wave','column','beam','boulder'].includes(family) && impact>=0 && flash>0){
      for(let i=0;i<14;i++){
        const a=tau*i/14,r=(1-flash)*(.12+.18*chance(i,2));
        const y=Math.max(ground,end.y+Math.sin(a)*r-(type==='Water'?impact*impact*3:0));
        put(end.x+Math.cos(a)*r,y,end.z,.021*flash,.12*flash,.021,i%3?c:0xffffff,a-Math.PI/2);
      }
    }
    pool.upload();
    return count+snowFrame.count;
  }
  return {draw,load:snow.load};
}
