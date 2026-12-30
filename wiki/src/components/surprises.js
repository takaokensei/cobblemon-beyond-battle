import { MathUtils, Vector3 } from 'three';
import { particles } from './particles.js';
import { waterY } from './pond.js';

export function surprises(model,cast) {
  const mouth=cast.get('squirtle')?.getObjectByName('locator_mouth');
  const moss=cast.get('bulbasaur');
  const start=new Vector3(),end=new Vector3(2.12,0,2.45);
  const water=particles(model,[0x50bdff,0xadebff,0xffffff],24);
  const drops=water.allocate(24);
  const garden=particles(model,[0xff76af,0xffe45e,0xffefd2],18);
  const flowers=garden.allocate(18);
  return (beat,age,t)=>{
    if (mouth && beat==='squirtle') model.worldToLocal(mouth.getWorldPosition(start));
    end.y=waterY(t);
    drops.forEach((o,i)=>{
      const u=(age-.26-(i%16)*.033)/.68;
      o.visible=!!mouth && beat==='squirtle' && u>=0 && u<1.55;
      if (!o.visible) return;
      if (u<1) {
        o.position.lerpVectors(start,end,u);
        o.position.y+=2.3*u*(1-u);
      } else {
        const splash=u-1;
        o.position.copy(end);
        o.position.x+=.59*splash*Math.cos(i*4);
        o.position.z+=.6*splash*Math.sin(i*4);
        o.position.y+=3.3*splash*(.55-splash);
      }
      o.scale.setScalar(.105*(1-MathUtils.smoothstep(u,1,1.55)));
    });
    flowers.forEach((o,i)=>{
      const a=Math.floor(i/3)*Math.PI/3;
      const u=age-.09*Math.floor(i/3);
      const h=MathUtils.smoothstep(u,0,.34)-MathUtils.smoothstep(u,1.6,2.3);
      o.visible=!!moss && beat==='bulbasaur' && h>0;
      if (!o.visible) return;
      const part=i%3;
      o.position.set(moss.position.x+Math.cos(a),(.1+part*.115)*h,moss.position.z+Math.sin(a));
      o.scale.set(.12,.23,.12).multiplyScalar(h);
      if (part) o.scale.setScalar((part===1 ? .245 : .125)*h);
      else o.userData.tint.setHex(0x4aae59);
    });
    garden.upload();
    water.upload();
  };
}
