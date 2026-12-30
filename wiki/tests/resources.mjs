import assert from 'node:assert/strict';
import {createHash} from 'node:crypto';
import {readEntry} from '../effects/runtime/resource.js';

const bytes=Buffer.from('entry'),hash=createHash('sha256').update(bytes).digest('hex');
const index={url:'https://example.invalid/archive',assets:{a:[1,5,0,hash]}};
const get=signal=>readEntry(index,'a',signal);
const response=(body=bytes,range='bytes 1-5/10')=>new Response(body,{status:206,headers:{'Content-Range':range}});
for(const status of [200,403,404,429,500]){
  let stopped=false;
  globalThis.fetch=async()=>new Response(new ReadableStream({cancel(){stopped=true}}),{status});
  await assert.rejects(get());
  assert.ok(stopped);
}
for(const wrong of ['', 'bytes 1-5/5','bytes 1-6/10','bytes 1-5/bad']){
  globalThis.fetch=async()=>response(bytes,wrong);
  await assert.rejects(get());
}
for(const body of ['x','other','too many bytes',new ReadableStream({start(c){c.error(Error('interrupted'))}})]){
  globalThis.fetch=async()=>response(body);
  await assert.rejects(get());
}
index.assets.a[2]=8;
globalThis.fetch=async()=>response();
await assert.rejects(get());
index.assets.a[2]=0;
let calls=0;
globalThis.fetch=async(url,opts)=>{
  calls++;
  assert.equal(opts.headers.Range,'bytes=1-5');
  return response();
};
Object.defineProperty(globalThis,'caches',{configurable:true,get(){throw Error('private')}});
const ctrl=new AbortController();
const batch=[get(ctrl.signal),get(),get()];
ctrl.abort();
await assert.rejects(batch[0]);
const [a,b]=await Promise.all(batch.slice(1));
assert.notEqual(a,b);
assert.equal(calls,1);
delete globalThis.caches;
let cache='corrupt',purged=false;
globalThis.caches={open:async()=>({
  match:async()=>new Response(cache),
  delete:async()=>{purged=true},
  put:async()=>{throw Error('quota')}
})};
assert.deepEqual(Buffer.from(await get()),bytes);
assert.ok(purged);
cache=bytes;
globalThis.fetch=async()=>{throw Error('offline')};
assert.deepEqual(Buffer.from(await get()),bytes);
delete globalThis.caches;
await assert.rejects(get());
globalThis.fetch=async(_,opts)=>new Promise((_,reject)=>{
  opts.signal.addEventListener('abort',()=>reject(opts.signal.reason));
});
await assert.rejects(get(),{name:'AbortError'});
console.log('Range, length, digest, decompression, timeout, deduplication, abort and cache faults passed');
