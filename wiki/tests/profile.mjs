import {chromium} from 'playwright';
import {writeFile} from 'node:fs/promises';
import assert from 'node:assert/strict';
import {previews} from '../src/data/mod.mjs';

const browser=await chromium.launch({executablePath:process.env.CHROME,args:['--enable-unsafe-swiftshader']});
try {
  const page=await browser.newPage({viewport:{width:1280,height:900},reducedMotion:'reduce'});
  const errors=[];
  page.on('pageerror',e=>errors.push(e.message));
  await page.route('https://cdn.modrinth.com/**',r=>r.abort());
  const session=await page.context().newCDPSession(page);
  await session.send('Performance.enable');
  const metrics=async()=>{
    await session.send('HeapProfiler.collectGarbage');
    const {metrics}=await session.send('Performance.getMetrics');
    return Object.fromEntries(metrics.filter(m=>['Nodes','JSEventListeners','JSHeapUsedSize','Documents'].includes(m.name)).map(m=>[m.name,m.value]));
  };
  await page.goto('http://localhost:4321/cobblemon-beyond-battle/species/');
  const initial=await page.evaluate(()=>performance.getEntriesByType('resource').reduce((s,e)=>s+e.transferSize,performance.getEntriesByType('navigation')[0].transferSize));
  const ids='pikachu mew bayleef charizard blastoise gyarados snorlax lapras'.split(' ');
  const others=[...new Set(previews.filter(p=>p.kind==='attack').map(p=>p.id))].filter(id=>
    !ids.includes(id) && previews.filter(p=>p.id===id && p.kind==='attack').length>1);
  const rows=[],memory=[];
  for(let n=0;n<56+others.length;n++){
    const id=n<56?ids[n%8]:others[n-56];
    const link=page.locator('#species-'+id+' [data-preview=body]').first();
    const start=Date.now();
    await link.evaluate(el=>el.click());
    const canvas=page.locator('dialog canvas[data-track]');
    await canvas.waitFor({timeout:12000});
    const opened=Date.now()-start;
    if(n<8){
      await page.locator('dialog [data-play]').click();
      const stats=await canvas.evaluate(async c=>{
        const steps=[];
        let prev=performance.now(),calls=0,particles=0;
        for(let i=0;i<32;i++){
          await new Promise(requestAnimationFrame);
          const t=performance.now();
          steps.push(t-prev);
          prev=t;
          calls=Math.max(calls,+c.dataset.calls);
          particles=Math.max(particles,+c.dataset.particles);
        }
        steps.sort((a,b)=>a-b);
        return {track:c.dataset.track,calls,particles,fps:1000/steps[16],p95:steps[30]};
      });
      rows.push({id,opened,...stats});
      await page.locator('dialog [data-play]').click();
    }
    if(n<8 || n>=56){
      for(const option of await page.locator('dialog [role=option]').all()){
        const name=await option.getAttribute('data-track');
        await option.evaluate(el=>el.click());
        const related=page.locator('dialog [data-related]');
        const attack=previews.some(x=>x.id===id&&x.track===name&&x.kind==='attack');
        assert.equal(await related.isVisible(),attack,id+name);
        if(attack)assert.ok((await related.getAttribute('href')).endsWith('#move-'+name));
      }
    }
    await page.keyboard.press('Escape');
    await canvas.waitFor({state:'detached'});
    if(n%8===7)memory.push(await metrics());
  }
  console.log(others,{initial,rows,memory,errors});
  await writeFile('../build/profile.json',JSON.stringify({initial,rows,memory,errors}));
  assert.deepEqual(errors,[]);
}finally{await browser.close()}
