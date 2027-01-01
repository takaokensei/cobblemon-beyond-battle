// The sphere of AuraSphere.kt: it grows between the paws in two pulses, flies, and breaks into pixels.
const tau=2*Math.PI, clamp=x=>Math.max(0,Math.min(1,x));
const sizes=[[8,0],[9,.035],[14,.05],[17,.17],[20,.13],[24,.34],[28,.31],[34,.43],[41,.42],[46,.3],[49,.46]];
const size=tick=>{
  for(let i=1;i<sizes.length;i++){
    const [b,y]=sizes[i],[a,x]=sizes[i-1];
    if(tick<=b){const u=clamp((tick-a)/(b-a));return x+(y-x)*u*u*(3-2*u)}
  }
  return .46;
};
const tints=[0xf2fdff,0x9fe6ff,0x3fa9f5,0x1d5fd1];
export function aura(put,chance,origin,end,move,t){
  const tick=t*20,flight=(t-move.release)/(move.hit-move.release),impact=t-move.hit;
  if(impact<0){
    const r=size(tick)*.34,f=clamp(flight);
    if(r<=0)return;
    const x=origin.x+(end.x-origin.x)*f,y=origin.y+(end.y-origin.y)*f,z=origin.z+(end.z-origin.z)*f;
    // Boxes of four sizes crossed at angles read as a round sphere from every side.
    for(let i=0;i<3;i++)put(x,y,z,r*1.5,r*1.5,r*1.5,tints[0],i*tau/12);
    for(let i=0;i<46;i++){
      const h=1-2*(i+.5)/46,w=Math.sqrt(1-h*h),a=i*2.4+t*5,s=r*(.3+.1*chance(i,1));
      put(x+w*Math.cos(a)*r,y+h*r,z+w*Math.sin(a)*r,s,s,s,tints[1+i%3],a);
    }
    for(let i=0;i<22;i++){
      const u=(chance(i,2)+t*1.1)%1,a=tau*chance(i,3)+u*3;
      if(f>0)put(x+(origin.x-x)*u+Math.cos(a)*r*.7*(1-u),y+(origin.y-y)*u+Math.sin(a)*r*.7*(1-u),z+(origin.z-z)*u,.03*(1-u),.03*(1-u),.03*(1-u),tints[1+i%3]);
      else if(tick<41)put(x+Math.cos(a)*(r+.45*(1-u)),y+(chance(i,4)-.45)*.7*(1-u),z+Math.sin(a)*(r+.45*(1-u)),.02*u,.02*u,.02*u,tints[1+i%3]);
    }
    return;
  }
  const open=1-(1-clamp((impact*20+.8)/7))**3;
  for(let i=0;i<90;i++){
    const life=.35+.5*chance(i,5),left=1-impact/life;
    if(left<=0)continue;
    const h=1-2*(i+.5)/90,w=Math.sqrt(1-h*h),a=i*2.4,r=.42*open*(.85+.5*chance(i,6));
    put(end.x+w*Math.cos(a)*r,end.y+h*r,end.z+w*Math.sin(a)*r,.065*left,.065*left,.065*left,tints[i%4],a);
  }
}
