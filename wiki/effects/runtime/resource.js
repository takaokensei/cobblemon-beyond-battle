// Keep only verified entries. Consumers own their copy (decodeAudioData detaches it).
const pending=new Map();
const limit=2**20;

async function valid(bytes,digest){
  const hash=new Uint8Array(await crypto.subtle.digest('SHA-256',bytes));
  return Array.from(hash,n=>n.toString(16).padStart(2,'0')).join('')===digest;
}

function bounded(max,exact=false){
  let count=0;
  return new TransformStream({
    transform(chunk,controller){
      count+=chunk.byteLength;
      if(count>max)throw Error('Oversize entry');
      controller.enqueue(chunk);
    },
    flush(){if(exact && count!==max)throw Error('Incomplete entry')}
  });
}

async function obtain(url,[start,end,method,digest],signal){
  const key=new URL('./verified/'+digest,import.meta.url).href;
  let cache;
  try{
    cache=await globalThis.caches?.open('beyond-battle-effects-v1');
    const cached=await cache?.match(key);
    if(cached){
      const bytes=await new Response(cached.body.pipeThrough(bounded(limit))).arrayBuffer();
      if(await valid(bytes,digest))return bytes;
      await cache.delete(key);
    }
  }catch{/* Private mode or unreadable storage. */}
  signal.throwIfAborted();
  const length=end-start+1;
  if(!(length>0 && length<=limit && [0,8].includes(method)))throw Error('Invalid range');
  const response=await fetch(url,{headers:{Range:'bytes='+start+'-'+end},credentials:'omit',signal});
  const range=/^bytes (\d+)-(\d+)\/(\d+)$/.exec(response.headers.get('Content-Range'));
  if(response.status!==206 || !range || +range[1]!==start || +range[2]!==end || +range[3]<=end){
    await response.body?.cancel();
    throw Error('Asset range unavailable');
  }
  let stream=response.body.pipeThrough(bounded(length,true));
  if(method===8)stream=stream.pipeThrough(new DecompressionStream('deflate-raw')).pipeThrough(bounded(limit));
  const bytes=await new Response(stream).arrayBuffer();
  if(!await valid(bytes,digest))throw Error('Unexpected asset');
  try{await cache?.put(key,new Response(bytes))}catch{/* Quota is optional. */}
  return bytes;
}

export async function readEntry(index,key,signal){
  signal?.throwIfAborted();
  const entry=index.assets[key],digest=entry[3];
  let task=pending.get(digest);
  if(!task){
    const controller=new AbortController();
    const timer=setTimeout(()=>controller.abort(),6500);
    task={controller,refs:0};
    task.promise=obtain(index.url,entry,controller.signal).finally(()=>{
      clearTimeout(timer);
      if(pending.get(digest)===task)pending.delete(digest);
    });
    pending.set(digest,task);
  }
  task.refs++;
  return new Promise((resolve,reject)=>{
    let done=false;
    function finish(fn,result){
      if(done)return;
      done=true;
      signal?.removeEventListener('abort',abort);
      if(!--task.refs && pending.get(digest)===task){
        pending.delete(digest);
        task.controller.abort();
      }
      fn(result);
    }
    const abort=()=>finish(reject,signal.reason);
    signal?.addEventListener('abort',abort,{once:true});
    task.promise.then(bytes=>finish(resolve,bytes.slice(0)),error=>finish(reject,error));
  });
}
