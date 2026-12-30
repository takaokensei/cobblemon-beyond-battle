// Cache only verified, decoded entries. A digest also identifies identical sheets
// across casts. The archive itself is never stored or fetched as a fallback.
async function valid(bytes, digest) {
  const hash = new Uint8Array(await crypto.subtle.digest('SHA-256', bytes));
  return Array.from(hash, n => n.toString(16).padStart(2, '0')).join('') === digest;
}

export async function readEntry(index, key) {
  const [start, end, method, digest] = index.assets[key];
  const url = new URL('./verified/' + digest, import.meta.url).href;
  const cache = await globalThis.caches?.open('beyond-battle-effects-v1').catch(() => null);
  const cached = await cache?.match(url).catch(() => null);
  if (cached) {
    const bytes = await cached.arrayBuffer().catch(() => null);
    if (bytes && await valid(bytes, digest)) return bytes;
  }
  const response = await fetch(index.url, {
    headers: {Range:'bytes=' + start + '-' + end},
    credentials:'omit',
    signal: AbortSignal.timeout(6500),
  });
  if (response.status !== 206 || !response.headers.get('Content-Range')?.startsWith('bytes '+start+'-'+end+'/')) {
    await response.body?.cancel();
    throw Error('Asset range unavailable');
  }
  const stream = method === 8 ? response.body.pipeThrough(new DecompressionStream('deflate-raw')) : response.body;
  const bytes = await new Response(stream).arrayBuffer();
  if (!await valid(bytes, digest)) throw Error('Unexpected asset');
  await cache?.put(url, new Response(bytes)).catch(() => {});
  return bytes;
}
