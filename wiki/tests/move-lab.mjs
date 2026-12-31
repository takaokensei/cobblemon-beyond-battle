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
  const ctx={save(){},restore(){},createLinearGradient:()=>({addColorStop(){}})};
  for(const name of ['translate','rotate','fillRect','drawImage'])ctx[name]=(...args)=>{
    assert(args.every(Number.isFinite),m.actor+' '+m.move);
    ops.push(...args);
  };
  function sample(t,fx){
    ops.length=0;
    stage(ctx,1,m,t,fx);
    frames++;
    return JSON.stringify(ops);
  }
  const pose=sample(m.hit,true);
  assert.notEqual(pose,sample(m.hit,false),m.move);
  for(const t of [0,m.release,m.hit*.82,m.end])sample(t,true);
  assert.equal(pose,sample(m.hit,true),'seek changed '+m.move);
}
console.log({cases:casts.length,moves:new Set(casts.map(c=>c.move)).size,sheets:sheets.size,frames});
