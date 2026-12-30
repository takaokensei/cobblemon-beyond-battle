import {Vector3} from 'three';
import {chance} from './flame.js';

// Thunderbolt.discharge and impact, uncharged. Use instanced line segments
// between the original elbows in place of overlapping camera-facing pixels.
export function bolt(from,to,age,line){
  if(age<0||age>=11)return;
  const axis=new Vector3().subVectors(to,from);
  const side=new Vector3().crossVectors(axis,new Vector3(0,1,0)).normalize();
  const up=new Vector3().crossVectors(side,axis).normalize();
  const unit=.16,span=Math.max(.3*unit,Math.min(1.1*unit,axis.length()*.11));
  const width=unit*(age<2?.2:age>=4&&age<=6?.16:age>=8&&age<=9?.11:.085);
  let seed=1;
  const random=(a,b)=>a+(b-a)*chance(seed++,Math.floor(age/2));
  const point=(t,x,y)=>from.clone().addScaledVector(axis,t).addScaledVector(side,x).addScaledVector(up,y);
  for(let j=0;j<3;j++){
    let last=from;
    for(let i=1;i<=10;i++){
      const t=i/10,a=j*2*Math.PI/3+t*5+Math.floor(age/2);
      const r=span*random(.7,1.6)*Math.sin(t*Math.PI);
      const next=i===10?to:point(t+random(-.03,.03),Math.cos(a)*r,Math.sin(a)*r);
      line(last,next,width*.4,0xffca22);
      last=next;
    }
  }
  let last=from;
  for(let i=1;i<=7;i++){
    const elbow=point(i/8,random(-.6,.6)*span,(i%2?-1:1)*random(.3,.85)*span);
    const bend=elbow.clone().addScaledVector(axis,-.025).addScaledVector(up,random(-.55,.55)*span);
    line(last,elbow,width*2,0xfffbd2);
    line(elbow,bend,width*2,0xfffbd2);
    last=bend;
    if(i===7)break;
    const fork=side.clone().multiplyScalar(random(-1.6,1.6)*span).addScaledVector(up,(i%3?1:-1)*span*random(1.2,2.9));
    const tip=elbow.clone().addScaledVector(axis,.15).add(fork);
    const first=elbow.clone().addScaledVector(fork,.48).addScaledVector(axis,.026);
    const second=tip.clone().addScaledVector(fork,-.54).addScaledVector(axis,-.046);
    line(elbow,first,width*.84,0xffca22);
    line(first,second,width*.6,0xffca22);
    line(second,tip,width*.3,0xfffbd2);
  }
  line(last,to,width*2,0xfffbd2);
  const inner=age<1?0:age/11;
  for(let i=0;i<18;i++){
    const a=i*Math.PI/9;
    const ray=new Vector3(Math.cos(a),Math.sin(a),.1+1.2*chance(i,1)).setLength(unit*(1.3+2.3*chance(i,2)));
    const elbow=to.clone().addScaledVector(ray,.42+inner*.55);
    elbow.x+=unit*.76*(chance(i,3)-.5);
    elbow.y+=unit*.76*(chance(i,4)-.5);
    const thick=unit*(age<1?.105:.075*(1-inner*.75));
    line(to.clone().addScaledVector(ray,inner),elbow,thick*2,0xffffff);
    line(elbow,to.clone().addScaledVector(ray,.85+inner*.22),thick*1.4,0xffca22);
  }
}
