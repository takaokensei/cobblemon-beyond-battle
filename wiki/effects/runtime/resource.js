export async function readEntry(index,key) {
  const [start,end,method,digest]=index.assets[key];
  const response=await fetch(index.url,{headers:{Range:'bytes='+start+'-'+end},credentials:'omit'});
  if(response.status!==206 || !response.headers.get('Content-Range')?.startsWith('bytes '+start+'-'+end+'/')){
    await response.body?.cancel();
    throw Error('Asset range unavailable');
  }
  const stream=method===8?response.body.pipeThrough(new DecompressionStream('deflate-raw')):response.body;
  const bytes=await new Response(stream).arrayBuffer();
  const hash=new Uint8Array(await crypto.subtle.digest('SHA-256',bytes));
  if(Array.from(hash,n=>n.toString(16).padStart(2,'0')).join('')!==digest) throw Error('Unexpected asset');
  return bytes;
}
