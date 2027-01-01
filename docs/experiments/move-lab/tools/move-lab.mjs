// Run from wiki. No browser or downloaded dependencies needed for this check.
import fs from 'node:fs';
import assert from 'node:assert/strict';
import vm from 'node:vm';
import catalog from '../src/data/moves-index.json' with {type:'json'};
import credits from '../models/credits.json' with {type:'json'};

const root='public/move-lab/';
const source=name=>fs.readFileSync(root+name,'utf8');
const {casts,stage,palette}=vm.runInNewContext(source('data.js')+source('effects.js')+';({casts,stage,palette})');
const ids=new Set(casts.map(m=>m.actor+'-'+m.move));
assert.equal(ids.size,casts.length);
for(const m of Object.keys(catalog))assert(casts.some(c=>c.move===m && c.registered),m);
for(const file of ['moves','strikes']){
  const doc=fs.readFileSync('../docs/queue/'+file+'.md','utf8');
  for(const row of doc.split('\n').filter(x=>x.startsWith('| ')&&x.includes('ai/'))){
    const [,actor,id]=row.split('|').map(s=>s.trim().replaceAll('`',''));
    for(const name of actor.split(' (')[0].toLowerCase().split(', '))assert(ids.has(name+'-'+id),row);
  }
}
const assets=new Set(credits.flatMap(c=>c.files));
const sheets=new Set();
let frames=0;
for(const m of casts){
  assert.equal(m.registered,!!catalog[m.move]);
  assert(m.hit>=m.release && m.end>m.hit);
  assert(m.names.every(Boolean) && palette[m.type]);
  assert.equal(m.socket.length,24);
  assert.equal(m.floor.length,24);
  const path=root+m.page+'.webp';
  assert(assets.has(path));
  if(!sheets.has(path)){
    const bytes=fs.readFileSync(path);
    assert.equal(bytes.subarray(8,12).toString(),'WEBP');
    assert.equal(bytes.readUInt32LE(4)+8,bytes.length);
    sheets.add(path);
  }
  const ops=[];
  let waveColumns=0;
  const ctx={save(){},restore(){},createLinearGradient:()=>({addColorStop(){}})};
  for(const name of ['translate','rotate','fillRect','drawImage'])ctx[name]=(...args)=>{
    assert(args.every(Number.isFinite),m.actor+' '+m.move);
    // Surf draws a band of cyan water below the foam at impact.
    if(name==='fillRect' && ctx.fillStyle==='#41c7ed' && args[2]===5 && args[3]>0)waveColumns++;
    ops.push(...args);
  };
  function sample(t,fx){
    ops.length=0;
    waveColumns=0;
    stage(ctx,1,m,t,fx);
    frames++;
    return JSON.stringify(ops);
  }
  const pose=sample(m.hit,true);
  if(m.move==='surf')assert(waveColumns>0,'Surf must draw water with effects on');
  assert.notEqual(pose,sample(m.hit,false),m.move);
  if(m.move==='surf')assert.equal(waveColumns,0,'Surf must hide water with effects off');
  for(const t of [0,m.release,m.hit*.82,m.end])sample(t,true);
  assert.equal(pose,sample(m.hit,true),'seek changed '+m.move);
}
console.log({cases:casts.length,moves:new Set(casts.map(c=>c.move)).size,sheets:sheets.size,frames});

// Exercise both playback paths without a browser or a network connection.
const registry=vm.runInNewContext(source('recordings.js')+';recordings');
for(const [pair,name] of Object.entries(registry)){
  assert(ids.has(pair),pair);
  assert.match(name,/^[a-z0-9_-]+$/);
  const file='public/clips/'+name+'.mp4';
  assert(assets.has(file),file);
  assert.equal(fs.readFileSync(file).toString('ascii',4,8),'ftyp');
}
function element(){
  return {value:'',style:{setProperty(){}},append(){},add(){},replaceChildren(){},setAttribute(){}};
}
const nodes=Object.fromEntries([...source('index.html').matchAll(/ id="([^"]+)"/g)].map(m=>[m[1],element()]));
nodes.stage.getContext=()=>({clearRect(){}});
Object.assign(nodes.movie,{pause(){},load(){},play:async()=>{},removeAttribute(){},duration:4.2,currentTime:0});
const player=vm.createContext({
  casts,palette,stage(){},recordings:registry,URLSearchParams,
  location:{hash:'',search:'?lang=pt&move=surf'},matchMedia:()=>({matches:true,addEventListener(){}}),
  window:{addEventListener(){}},Option:class{},Image:class{async decode(){}},
  document:{getElementById:id=>nodes[id],createElement:element,documentElement:{},addEventListener(){}},
  cancelAnimationFrame(){},requestAnimationFrame(){}
});
vm.runInContext(source('player.js'),player);
assert(nodes.study.hidden);
assert.equal(nodes.movie.src,'../clips/'+registry['lapras-surf']+'.mp4');
nodes.next.onclick();
assert.equal(nodes.movie.currentTime,.075);
nodes.filter.value='recorded';
nodes.filter.onchange();
assert(nodes.count.textContent.startsWith(Object.keys(registry).length+' /'));
await nodes.switch.onclick();
assert(nodes.movie.hidden && !nodes.study.hidden);
for(const m of casts){
  player.row=m;
  await vm.runInContext('choose(row)',player);
  const clip=registry[m.actor+'-'+m.move];
  assert.equal(nodes.movie.hidden,!clip);
  assert.equal(nodes.study.hidden,!!clip);
  if(clip)assert.equal(nodes.movie.src,'../clips/'+clip+'.mp4');
}
