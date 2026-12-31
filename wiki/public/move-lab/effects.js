// Stateless sampling. Pausing, seeking and replaying a frame must yield the same pixels.
const palette={Fire:'#ff843e',Water:'#48cbff',Ice:'#99f1ff',Dragon:'#a593ff',Psychic:'#ff7cac',
  Grass:'#84df59',Bug:'#b6e35b',Rock:'#ddaa71',Ground:'#e6a369',Ghost:'#b38dff',Fairy:'#ff9ecc',
  Fighting:'#ff9063',Flying:'#a9d7ff',Normal:'#e5dcd1',Steel:'#bddeec',Poison:'#e091fa',
  Electric:'#ffdf51',Dark:'#cbafd2'};
const tau=2*Math.PI;
const sat=x=>Math.max(0,Math.min(1,x));
const ease=x=>sat(x)**2*(3-2*sat(x));
const noise=i=>{const f=Math.sin(i*97.741+2.13)*4634.33;return f-Math.floor(f)};
const near=new Set(['bite','punch','cut','dash']);

function stage(ctx,art,m,t,fx=true,dark=false){
  const {move:id,hit:h,type,kind:k,end}=m;
  const close=near.has(k), color=palette[type], white='#fffce3';
  // Follow the baked pose's drive time. The old 200 ms flight minimum
  // fired short attacks while their bodies were still winding up.
  const r=close?h:Math.min(m.drive??m.release,h-.01), u=sat((t-r)/Math.max(.01,h-r)),d=t-h;
  const emit=t-r, floor=272, dest=493, ty=213;
  function box(x,y,w,size,c,angle=0){
    ctx.fillStyle=c;
    if(angle){
      ctx.save();ctx.translate(x,y);ctx.rotate(angle);ctx.fillRect(-w/2,-size/2,w,size);ctx.restore();
    }else ctx.fillRect(Math.round(x-w/2),Math.round(y-size/2),Math.ceil(w),Math.ceil(size));
  }
  function ray(x,y,X,Y,w,c){
    box((x+X)/2,(y+Y)/2,Math.hypot(X-x,Y-y)+1,w,c,Math.atan2(Y-y,X-x));
  }
  function ring(x,y,w,b,c,n=24,size=4){
    for(let j=0;j<n;j++){
      const a=j*tau/n;
      box(x+w*Math.cos(a),y+b*Math.sin(a),size,size,c);
    }
  }
  function star(x,y,R,c,arms=5,a0=-1.57){
    for(let i=0;i<arms;i++){
      const a=a0+i*tau/arms;
      ray(x,y,x+Math.cos(a)*R,y+Math.sin(a)*R,R*.24+1,c);
    }
  }
  const sky=ctx.createLinearGradient(0,0,0,255);
  sky.addColorStop(0,dark?'#102036':'#70b7cf');sky.addColorStop(1,dark?'#42506b':'#ffe7af');
  ctx.fillStyle=sky;ctx.fillRect(0,0,640,360);
  if(dark)for(let i=0;i<70;i++)box(640*noise(i),12+noise(i+75)*134,2,2,'#cce4ec');
  box(535,59,36,36,dark?'#e0f5ff':'#fff8ce');
  for(let i=0;i<8;i++){
    const x=noise(i)*600,y=28+noise(i+20)*75,c=dark?'#374561':'#fff7e0';
    box(x,y,66,7,c);box(x+6,y-6,24,7,c);
  }
  for(let j=0;j<2;j++)for(let x=0;x<650;x+=12){
    const y=165+j*39+Math.floor(3*Math.sin(x/54+j)+noise(x)*1.7)*10;
    box(x,(y+260)/2,12,260-y,dark?['#293950','#1d303c'][j]:['#83a897','#55887a'][j]);
  }
  for(let i=0;i<29;i++){
    const x=i*24,y=186+noise(i+44)*47;
    box(x,y+25,8,50,dark?'#162435':'#43645a');
    for(let a=0;a<4;a++)box(x,y+a*10,14+a*9,14,dark?'#1c3040':'#387065');
  }
  box(320,310,640,140,dark?'#25413e':'#88b872');
  for(let i=0;i<150;i++)box(640*noise(i),243+noise(i+65)*113,7+noise(i+19)*28,4,dark?'#2b4c48':'#99c67d');
  for(let x=0;x<640;x+=40){
    box(x+20,343,39,33,dark?'#253340':'#80624c');
    box(x+20,329,39,11,dark?'#346753':'#629f53');
    box(x+23,345+noise(x)*8,16,6,dark?'#182c36':'#685440');
  }
  const pain=fx && d>=0 ? Math.sin(sat(d/.32)*Math.PI):0;
  const knock=12*pain;
  const self=['protect','lightscreen','reflect','withdraw','amnesia','swordsdance','nastyplot','cottonguard','doubleteam','kinesis'].includes(id);
  const raise=fx&&id==='waterfall'?Math.sin(Math.PI*sat((emit+.08)/.73))*111:0;
  box(dest,floor,78,9,'#1e393b66');
  ctx.save();ctx.translate(dest+(self?0:knock),floor-raise);ctx.rotate(!self?pain*.18:0);
  box(0,-32,11,64,'#604335');box(0,-4,42,8,'#57392e');
  for(const [w,c] of [[60,'#513c34'],[54,'#e2b479'],[44,'#be5242'],[32,'#fff1ce'],[20,'#ce5545'],[8,'#fff1ce']])
    box(0,-59,w,w,c);
  ctx.restore();

  const frame=Math.round(23*sat(t/end)),s=192;
  const zoom=id==='waterfall'?1.24:m.zoom||1;
  let x=151,y=floor;
  if(close){
    const dash=ease((d+.34)/.32)-ease((d-.09)/.47);
    x+=dash*(id==='xscissor'?393:275);
    y-=Math.sin(dash*Math.PI)*(id==='bodyslam'?85:26);
  }
  if(id==='surf')y-=fx?35*Math.sin(Math.PI*sat((t-.08)/1.55)):0;
  if(id==='waterfall')y-=fx?Math.sin(Math.PI*sat(emit/.8))*45:0;
  const sx=x-zoom*s/2,sy=y-zoom*m.floor[frame];
  const [px,py]=m.socket[frame];
  const ox=sx+px*zoom,oy=sy+py*zoom;
  box(x,floor,103,9,'#102f3766');
  ctx.imageSmoothingEnabled=false;
  ctx.drawImage(art,(frame%8)*s,(m.tile*3+Math.floor(frame/8))*s,s,s,Math.round(sx),Math.round(sy),s*zoom,s*zoom);
  if(!fx||t<=0||t>=end)return;
  ctx.save();
  ctx.globalAlpha=sat((end-t)/.2);
  const q=sat(t/Math.max(.12,r)), a=t*7;
  const cx=id==='aurasphere'?x+49:ox, cy=id==='aurasphere'?y-81:oy;
  // A launched projectile keeps its release point even if the actor recoils.
  const shot=Math.round(23*sat(r/end)),start=m.socket[shot];
  const fromX=id==='aurasphere'?cx:151+(start[0]-96)*zoom;
  const fromY=id==='aurasphere'?cy:floor+(start[1]-m.floor[shot])*zoom;
  const X=fromX+(dest-fromX)*u,Y=fromY+(ty-fromY)*u;
  const orb=(x,y,z,c)=>{
    if(z<=0)return;
    box(x,y,z*1.75,z*1.75,c);box(x,y,z*2,z*1.15,c);box(x,y,z*1.12,z*2,c);
    box(x-z*.18,y-z*.19,z*.91,z*.91,white);box(x+z*.48,y-z*.62,z*.25,z*.25,white);
  };
  if(emit<0 && !close){
    for(let i=0;i<13;i++){
      const v=(i/13+q*2)%1,rad=(1-v)*44+4;
      box(cx+rad*Math.cos(i*7+a*.4),cy+rad*Math.sin(i*7+a*.4),2+v*4,2+v*4,i%3?color:white);
    }
    if(['aurasphere','hyperbeam','solarbeam','shadowball','pyroball'].includes(id))orb(cx,cy,3+q*14,color);
  }
  if(id==='waterfall'&&emit>=-.22&&d<.65){
    const z=(1-ease((d-.28)/.4))*ease((emit+.22)/.35);
    for(let i=0;i<34;i++){
      const f=i/34,run=sat((emit+.19)/.39);
      if(f<run)box(171+326*f,floor-7-Math.sin(f*Math.PI)*10,14,17*z,i%4?color:white);
    }
    for(let j=0;j<22;j++){
      const v=(t*2+noise(j))%1;
      box(dest+(noise(j+42)-.5)*100,floor-v*204*z,6,(18+v*33)*z,j%3?color:white);
    }
    ring(dest,floor,69*z,10,white,36,7);
  }else if(id==='moonblast'){
    const v=ease((t-r)/(h-r)),mx=122+371*v,my=67+146*v;
    if(d<.1){orb(mx,my,(1-sat(d/.1))*32*q,color);ring(mx,my,44*q,43*q,white,26,3)}
  }else if(id==='surf' && emit>=-.18 && d<.45){
    const crest=176+u*326;
    for(let i=0;i<48;i++){
      const b=i/47,xx=crest-174+b*178;
      const z=(21+90*b*b+6*Math.sin(t*14+b*20))*ease((emit+.18)/.26)*(1-ease(d/.44));
      box(xx,floor-z/2,5,z,b>.8?'#1389ca':'#1a70b9');
      box(xx+1,floor-z*.8,5,z*.33,'#41c7ed');
      box(xx+1,floor-z,6,6+noise(i)*7,white);
      if(i%3===0)box(xx+8,floor-z-9*noise(i),4,5,white);
    }
    const swell=ease((emit+.18)/.26)*(1-ease(d/.44));
    for(let i=0;i<17;i++)box(crest+26*Math.sin(i*.16),floor-(104-26*(1-Math.cos(i*.16)))*swell,7*swell,8*swell,i%2?white:color);
  }else if(id==='eruption'||id==='lavaplume'){
    for(let i=0;i<48;i++){
      const p=(emit-noise(i)*.55)/Math.max(.3,h-r);
      if(p<=0||p>=1)continue;
      const dx=cx+(dest-cx)*p+56*(noise(i+12)-.5);
      const dy=cy+(ty-cy)*p-(48+68*noise(i))*Math.sin(p*Math.PI);
      box(dx,dy,10,14,i%2?color:'#ffda65',i+p*6);
      box(dx-3,dy-4,5,6,white);
    }
  }else if(id==='firespin' && emit>0){
    for(let i=0;i<72;i++){
      const f=i/72,b=f*23-t*10;
      box(X+Math.cos(b)*47,Y+56-124*f+7*Math.sin(b),9,8,i%3?color:'#ffd266',b);
    }
  }else if(id==='blizzard'||id==='icywind'||id==='gust'){
    if(emit>0)for(let j=0;j<88;j++){
      const f=(noise(j+14)+t*2)%1,sweep=(dest-cx)*u;
      const y=cy+(ty-cy)*f+(noise(j)-.5)*(45+105*f)+Math.sin(f*7+t*10)*13;
      box(cx+sweep*f,y,j%3?18:6,4,j%2?white:color,-.14);
    }
  }else if(id==='dracometeor'&&emit>=0){
    for(let j=0;j<8;j++){
      const f=sat((t-r)/(h-r)*1.2-j*.045);
      if(!f||f===1)continue;
      const x=fromX+(dest-fromX)*f+(j-4)*14*f;
      const y=fromY+(ty-fromY)*f-(94+noise(j)*45)*Math.sin(f*Math.PI);
      ray(x,y,x-25,y+31*Math.cos(f*Math.PI),9,'#f95c3e');
      orb(x,y,10,'#ffad46');
    }
  }else if(k==='quake' && !['rockslide','rockthrow'].includes(id)){
    for(let i=0;i<6;i++){
      const f=sat((d+.26-i*.05)/.43);
      if(f>0&&f<1)ring(x+330*f,floor,30+44*f,6+8*f,color,23,5);
    }
    for(let i=0;i<43;i++){
      const v=(i/42),g=sat((d+.3-v*.3)/.44),dx=x+345*v,dy=floor+12*Math.sin(i*6.8);
      if(g>0&&g<1){
        box(dx,dy,13,5,'#4a352b',Math.sin(i));box(dx,dy-Math.sin(g*Math.PI)*noise(i)*70,9,10,i%2?color:'#996645',i+t*9);
      }
    }
  }else if(['rockslide','rockthrow'].includes(id)){
    for(let j=0;j<(id==='rockthrow'?1:8);j++){
      const v=(d+.5-j*.055)/.5;
      if(v>0&&v<1){
        const xx=id==='rockthrow'?cx+(dest-cx)*v:dest-86+noise(j)*156;
        const yy=id==='rockthrow'?cy+(ty-cy)*v-95*Math.sin(v*Math.PI):20+210*v*v;
        box(xx,yy,24,22,'#785445',v*5);
        box(xx-4,yy-5,13,12,color,v*5);
      }
    }
  }else if(close && d>-.055 && d<.29){
    const f=d<0?ease((d+.055)/.055):1-ease(d/.29);
    if(k==='bite')for(const side of [-1,1])for(let j=-2;j<=2;j++)
      box(dest+j*15,ty+side*(50-38*f+Math.abs(j)*5),11,18,white,side*j*.15);
    else if(k==='cut')for(const side of [-1,1])for(let i=-10;i<=10;i++)
      box(dest+i*6,ty+side*i*5,6,Math.max(1,15*f-Math.abs(i)),side===1?color:white,.8*side);
    else {
      for(let i=0;i<12;i++)box(dest-55+noise(i)*66,ty-41+noise(i+9)*80,62*f,5,i%2?white:color,-.12);
      star(dest,ty,55*f,color,8);
    }
  }else if(self){
    const f=Math.sin(Math.PI*sat(t/end));
    for(let j=0;j<4;j++)ring(x,y-26-36*j,80*f,16*f,j%2?color:white,25,4);
  }else if(/thunder|electric/.test(id) && d>-.22 && d<.38){
    for(let j=0;j<3;j++){
      let last=[dest+60*(j-1),8];
      for(let i=1;i<=11;i++){
        const pt=[dest+(1-i/11)*(noise(j*17+i+Math.floor(t*18))*162-81),8+i*19];
        ray(...last,...pt,8,color);ray(...last,...pt,3,white);last=pt;
      }
    }
  }else if(emit>=0 && d<.44){
    if(['hyperbeam','solarbeam','icebeam','psybeam','aurorabeam','hydropump','watergun','flamethrower','dragonbreath','frostbreath','stringshot'].includes(id)){
      const power=1-ease((d-.2)/.23),w=(id==='hyperbeam'?31:id==='watergun'?9:19)*power;
      const tint=id==='hyperbeam'?'#ffba42':color;
      ray(cx,cy,X,Y,w,tint);ray(cx,cy,X,Y,w*.45,white);
      for(let i=0;i<56;i++){
        const b=(noise(i)+t*2.7)%1,amp=w*(.3+b*.5),phase=i*7+t*16;
        box(cx+b*(X-cx)+Math.sin(phase)*amp,cy+b*(Y-cy)+Math.cos(phase)*amp,
            (3+noise(i)*10)*power,(4+noise(i)*8)*power,i%3?tint:white,phase);
      }
    }else if(id==='fireblast'){
      const radius=45*u;
      for(let i=0;i<50;i++){
        const b=Math.floor(i/10)*tau/5-1.57,f=(i%10)/10;
        const x=X+Math.cos(b)*radius*f,y=Y+Math.sin(b)*radius*f;
        box(x-12*noise(i),y+6*Math.sin(i*13+t*24),13,12,'#f35e2c',b);
      }
      for(let j=0;j<6;j++)star(X-j*6,Y,Math.max(4,55*u-j*6),j===5?white:j%2?'#ffb633':'#ff5421');
    }else if(k==='song'||id==='waterpulse'||id==='confusion'){
      for(let j=0;j<4;j++){
        const v=sat((emit-j*.09)/(h-r));
        if(v>0&&v<1)ring(cx+v*(dest-cx),cy+v*(ty-cy),9+16*v,14+41*v,j%2?color:white,32);
        if(id==='sing') {const x=X-j*34,y=Y+Math.sin(j+t*6)*32;box(x,y,11,8,color);box(x+4,y-11,3,21,white);box(x+10,y-20,12,4,white)}
      }
    }else if(k==='orb'||id==='watershuriken'||id==='hiddenpower'){
      if(id==='watershuriken'){
        for(let j=0;j<3;j++)star(X-j*37,Y+22*Math.sin(j*3+t*6),19,color,4,a*2);
      }else if(d<.16){
        const path=id==='aurasphere'?55:88;
        orb(X,Y-Math.sin(u*Math.PI)*path,18,color);
        ring(X,Y-Math.sin(u*Math.PI)*path,24,24,white,12,3);
      }
    }else{
      const leaves=k==='tail'||type==='Grass', reverse=/drain|absorb|leech/.test(id);
      for(let i=0;i<44;i++){
        const v=sat((emit-noise(i)*.3)/(h-r));
        if(v===0||v===1)continue;
        const b=reverse?1-v:v, delta=Math.sin(i*13+t*6),size=3+noise(i)*8;
        const xx=cx+(dest-cx)*b,yy=cy+(ty-cy)*b+delta*(k==='scatter'?72:38)*Math.sin(v*Math.PI);
        if(id==='bubble'||id==='bubblebeam')ring(xx,yy,size,size,white,10,2);
        else box(xx,yy,size,leaves?size*.4:size,i%5?color:white,a+i);
      }
    }
  }
  if(!self&&d>=0&&d<.42){
    const v=d/.42;
    for(let i=0;i<30;i++){
      const s=i*2.4,L=9+noise(i)*80*v;
      box(dest+Math.cos(s)*L,ty-raise+Math.sin(s)*L+30*v*v,14*(1-v),5*(1-v),i%3?color:white,s);
    }
  }
  ctx.restore();
}
