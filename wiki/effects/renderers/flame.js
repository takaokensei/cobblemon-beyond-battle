import {Object3D,Vector3} from 'three';
import {sprites} from '../runtime/sprites.js';
import spec from '../generated/flame.json' with {type:'json'};

export function chance(i,k) {
  let h=(Math.imul(i,374761393)+Math.imul(k,668265263))|0;
  h=Math.imul(h^(h>>>13),1274126177);
  return ((h^(h>>>16))&0xffffff)/16777216;
}
const tau=Math.PI*2, heat=t=>spec.palette[Math.max(0,Math.min(5,Math.floor(t*6)))];
const up=new Vector3(0,1,0),right=new Vector3(1,0,0);
function basis(n,u,v){
  u.crossVectors(n,Math.abs(n.y)<.95?up:right).normalize();
  v.crossVectors(u,n);
}

// FlameShow.paint, Blast.paint and Painter.sprite in the stage's local axes.
// The camp cue shortens the sustain and stops at the existing campfire.
export function flame(parent,unit,redraw,camp=false){
  const fire=sprites(parent,'textures/particle/generic/fire/cloudyfire_white',336,redraw);
  const spark=sprites(parent,'textures/particle/generic/fire/ember',96,redraw);
  const way=new Vector3(),u=new Vector3(),v=new Vector3(),p=new Vector3();
  const normal=new Vector3(),across=new Vector3(),vertical=new Vector3();
  const nozzle=new Object3D(),target=new Object3D();
  nozzle.name=camp?'camp-jet':'jet-start';
  target.name='jet-end';
  nozzle.scale.z=target.scale.z=0;
  parent.add(nozzle,target);
  const fireTick=spec.release*20,hitTick=spec.hit*20,stop=camp?22:spec.end*20;
  function sprite(ember,r,t,i,c=0xffffff){
    if(t<0||t>1)return;
    const frames=ember?5:10,frame=Math.min(frames-1,Math.floor(t*frames));
    (ember?spark:fire).put(p,r*unit,r*unit,(i&3)*Math.PI/2,c,frame/frames,0,1/frames,1);
  }
  function alive(now,start,rate,life,draw){
    const last=Math.floor((Math.min(stop,now)-start)*rate);
    for(let i=Math.max(0,Math.ceil((now-life-start)*rate));i<=last;i++)draw(i,now-start-i/rate);
  }
  function blast(at,age){
    if(age<0||age>101)return;
    for(let i=0;i<74;i++){
      const ember=i>=44;
      const life=ember?14+16*chance(i,11):8+9*chance(i,11);
      const f=age/life;
      if(f>1)continue;
      const gone=ember?age:(1-(1-f)**2.5)*life*.45;
      const a=tau*chance(i,12),r=gone*(ember?.04+.18*chance(i,13):.05+.29*chance(i,13));
      p.copy(at).addScaledVector(normal,unit*(.15+gone*(ember?.08+.22*chance(i,14):.02+.24*chance(i,14))))
        .addScaledVector(across,unit*r*Math.cos(a)).addScaledVector(vertical,unit*r*Math.sin(a));
      p.y+=unit*(.05*gone+(ember?-.009*age*age:.35*f*f));
      sprite(ember,ember?.07+.05*chance(i,15):.24+.22*chance(i,15),ember?f:.1+.9*f,i,ember?0xffffff:heat(f));
    }
    for(let i=0;i<9;i++){
      const left=1-age/(45+i*7);
      if(left<=0)continue;
      for(let k=0;k<3;k++){
        const beat=age/9+k/3+i*.37,t=beat%1;
        const sway=Math.sin(i*2.4+Math.floor(beat)*1.7)*.05;
        p.copy(at).addScaledVector(normal,.05*unit).addScaledVector(across,unit*(chance(i,21)-.5)*1.6)
          .addScaledVector(vertical,unit*(chance(i,22)-.5)*1.6);
        p.x+=sway*unit;p.z+=sway*unit;p.y+=unit*t*.42*Math.sqrt(left);
        sprite(false,(.24-.1*t)*Math.sqrt(left),.2+t*.7,i,heat(.2+t*.75));
      }
    }
  }
  return (from,to,seconds,enabled,face)=>{
    fire.reset();spark.reset();
    const now=seconds*20;
    nozzle.position.copy(from);
    target.position.copy(to);
    from=nozzle.position;
    to=target.position;
    nozzle.visible=enabled && now>fireTick && now<=stop;
    target.visible=enabled && now>=hitTick && now<=stop+4;
    if(!enabled)return 0;
    way.subVectors(to,from);
    const length=way.length()/unit;
    if(length<.05)return 0;
    way.normalize();
    basis(way,u,v);
    normal.copy(face||way).multiplyScalar(face?1:-1);
    basis(normal,across,vertical);
    if(now<fireTick){
      alive(now,0,1.6,9,(i,age)=>{
        const f=age/9,a=chance(i,1)*tau+f*1.2,r=(.5+.7*chance(i,2))*(1-f*f)*unit;
        p.copy(from).addScaledVector(way,r*(.3+chance(i,3))).addScaledVector(u,r*Math.cos(a)).addScaledVector(v,r*Math.sin(a));
        sprite(true,.09,.75-f*.6,i);
      });
      alive(now,0,2.2,7,(i,age)=>{
        const f=age/7,s=.1+.2*now/fireTick;
        p.copy(from).addScaledVector(way,(.1+f*s)*unit).addScaledVector(u,(chance(i,1)-.5)*s*1.6*unit);
        p.y+=f*f*s*2.4*unit;
        sprite(false,s,.15+f*.8,i,heat(.1+f*.8));
      });
    }else{
      alive(now,fireTick,Math.min(46,Math.max(8,length*2.4)),hitTick-fireTick,(i,age)=>{
        const f=age/(hitTick-fireTick),hot=i%3===0,a=chance(i,1)*tau,r=chance(i,2)*(.03+.36*f)*(hot?.4:1);
        const born=fireTick+i*.11,w=.13*f;
        p.lerpVectors(from,to,f).addScaledVector(u,unit*(Math.cos(a)*r+Math.sin(born*.7)*w))
          .addScaledVector(v,unit*(Math.sin(a)*r+Math.cos(born*.9)*w));
        sprite(false,(.17+.36*f)*(.75+.5*chance(i,3)),.22+f*(.18+.25*chance(i,5)),i,
          heat(hot?f*.45:.08+f*(.45+.35*chance(i,4))));
      });
      if(!camp){
        alive(now,hitTick,5,14,(i,age)=>{
          const f=age/(8+6*chance(i,1));
          if(f>=1)return;
          const a=chance(i,2)*tau,r=(.35+1.15*chance(i,3))*(1-(1-f)**2)*unit;
          p.copy(to).addScaledVector(normal,unit*(.18+.3*chance(i,4)*f))
            .addScaledVector(across,Math.cos(a)*r).addScaledVector(vertical,Math.sin(a)*r);
          p.y+=.7*f*f*unit;
          sprite(false,.42-.12*f,.35+f*.6,i,heat(.35+f*.6));
        });
        blast(to,now-hitTick);
      }
      alive(now,fireTick,2.5,16,(i,age)=>{
        const f=age/16,a=chance(i,1)*tau,r=(.15+.9*f)*(.4+chance(i,2))*unit;
        p.lerpVectors(from,to,chance(i,3)*Math.min(1,i/10)+.1*f)
          .addScaledVector(u,Math.cos(a)*r).addScaledVector(v,Math.sin(a)*r);
        p.y+=.9*f*f*unit;
        sprite(true,.09,f,i);
      });
    }
    return fire.flush()+spark.flush();
  };
}
