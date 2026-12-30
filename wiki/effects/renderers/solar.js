// SolarBeam.kt, Ray.paint and Ray.sparks. The miniature has no solid wall
// for the residual block mark. Use the stage's shared instanced cube batch.
import {Vector3} from 'three';
const sun=0xfff065, gold=0xffae17, lime=0x7cd837, white=0xffffeb;
const unit=.28, p=new Vector3(), q=new Vector3();
const {cos,sin,PI}=Math;

export function solar(put,segment,start,end,move,time) {
  const t=(time-move.release)*20, hit=(time-move.hit)*20;
  function star(center,size,age){
    for(let i=0;i<8;i++){
      const angle=i*PI/4;
      const length=size*(i%2?1.1:1.9)*(1+.13*cos(age*2+i));
      for(let k=1;k<=4;k++){
        const d=k*length/4;
        put(center.x+d*cos(angle),center.y+d*sin(angle),center.z,
          length*2/7,size*(5-k)/6,.01,k<3?sun:gold,angle);
      }
    }
    put(center.x,center.y,center.z,size,size,size,white);
  }
  if(t<0){
    const age=time*20;
    star(start,unit*(.085+.061*Math.floor(Math.min(20,age)/7)+.015*sin(age*1.8)),age);
    for(let i=0;i<36;i++){
      const f=((age+i*3.78)%11)/11, a=i*2.4+f*.65;
      const r=unit*(1-f)*(.7+i%4*.26), w=unit*(.045+.05*f);
      put(start.x+r*cos(a),start.y+unit*(1-f)*(.38+i%5*.31),start.z+r*sin(a),w,w,w,i%3?sun:lime);
    }
    return;
  }
  if(time<move.end){
    const reach=Math.min(1,t/((move.hit-move.release)*20));
    const radius=unit*(.35+.072*cos(t*1.4))*Math.min(1,(move.end-time)*20/3);
    const n=Math.ceil(start.distanceTo(end)*reach*7/unit);
    for(let i=0;i<n;i++){
      const wave=cos(i*.46-t*1.32), w=radius*(.44+.63*i/n+.12*wave);
      p.lerpVectors(start,end,i/n*reach);
      q.lerpVectors(start,end,(i+1)/n*reach);
      segment(p,q,w*1.04,white);
      for(const sign of [-1,1]){
        const dy=sign*w;
        p.y+=dy; q.y+=dy;
        segment(p,q,w*.85,wave>.5?sun:gold);
        p.y+=dy*.5; q.y+=dy*.5;
        segment(p,q,w*.23,lime);
        p.y-=dy*1.5; q.y-=dy*1.5;
      }
    }
    star(start,radius*.78,t);
  }
  if(hit<0||hit>23)return;
  if(hit<12)star(end,unit*(.55+.53*Math.exp(-hit*.32))*(1-hit/12),hit);
  for(let i=0;i<60;i++){
    const f=(hit-i%7)/(9+i%9);
    if(f<0||f>1)continue;
    const a=i*2.4,r=unit*(2*f-f*f)*(.48+i%8*.18), w=unit*(.118-.068*f);
    put(end.x+r*cos(a),end.y+r*sin(a),end.z+unit*(.08+sin(PI*f)*(.12+i%6*.11)),w,w,w,[lime,sun,white][i%3]);
  }
}
