// Run against npm run preview with CHROME and the pinned local fixture.
import {chromium,firefox,webkit} from 'playwright';
import {open,mkdir,writeFile} from 'node:fs/promises';
import {moves} from '../src/data/mod.mjs';
const engine=process.env.ENGINE||'chromium', mode=process.env.MODE||'audit';
const [width,height]=(process.env.VIEWPORT||'480x820').split('x').map(Number);
const turns=Number(process.env.TURNS||0);
const dir='../build/'+mode+(process.env.VIEWPORT?'-'+width+'x'+height+'-'+turns:'');
await mkdir(dir,{recursive:true});
const browser=await ({chromium,firefox,webkit})[engine].launch(engine==='chromium'?
  {executablePath:process.env.CHROME,args:['--enable-unsafe-swiftshader']}:engine==='firefox'?
  {headless:!process.env.DISPLAY,firefoxUserPrefs:{'webgl.force-enabled':true}}:{});
const jar=await open('../local/cobblemon.jar');
const total=(await jar.stat()).size;
try {
 const page=await browser.newPage({viewport:{width,height},reducedMotion:'reduce',
   ...(mode.startsWith('film')?{recordVideo:{dir,size:{width:480,height:820}}}:{})});
 page.on('pageerror',e=>console.error(e.message));
 await page.route('https://cdn.modrinth.com/**',async route=>{
   if(process.env.OFFLINE)return route.abort();
   const range=route.request().headers().range;
   const [start,end]=range.slice(6).split('-').map(Number);
   const body=Buffer.alloc(end-start+1);
   await jar.read(body,0,body.length,start);
   await route.fulfill({status:206,headers:{'access-control-allow-origin':'*',
    'access-control-expose-headers':'Content-Range','content-range':'bytes '+start+'-'+end+'/'+total},body});
 });
 await page.goto('http://localhost:'+(process.env.WIKI_PORT||4321)+'/cobblemon-beyond-battle/moves/');
 console.log(engine,browser.version(),await page.evaluate(()=>!!document.createElement('canvas').getContext('webgl2')));
 const rows=[];
 for(const id of process.argv.length>2?process.argv.slice(2):moves.map(m=>m.id)){
   const row=page.locator('#move-'+id);
   await row.locator('summary').evaluate(e=>e.click());
   const trigger=row.locator('[data-preview=body],.study').first();
   const start=Date.now();
   await trigger.evaluate(e=>e.click());
   const canvas=page.locator('dialog canvas[data-track="'+id+'"]');
   await canvas.waitFor({timeout:8000});
   const opened=Date.now()-start;
   await page.waitForTimeout(220);
   const animation=await canvas.getAttribute('data-animation');
   if(await trigger.getAttribute('data-battle') && !['battle','generic'].includes(animation))throw Error(id);
   if(mode==='audit'){
     for(let i=0;i<Math.abs(turns);i++)await canvas.press(turns>0?'ArrowRight':'ArrowLeft');
     await page.locator('dialog [data-seek]').evaluate(s=>{
       const start=s.value;
       for(let i=0;i<12;i++){s.value=i*s.max/12;s.dispatchEvent(new Event('input'))}
       s.value=start;s.dispatchEvent(new Event('input'));
     });
     await page.waitForTimeout(350);
     if(!process.env.OFFLINE)await page.waitForFunction(()=>document.querySelector('dialog canvas[data-track]')?.dataset.textures==='ready');
   }
   if(mode.startsWith('film')){
     await page.locator("dialog [data-seek]").fill("0");
     await page.locator('dialog [data-play]').click();
     await page.waitForTimeout(1100);
     await canvas.press('ArrowLeft');
     await page.waitForTimeout(2750);
     await page.locator('dialog [data-play]').click();
   }else if(mode==='before'||mode==='after'){
     for(const width of [390,1440]){
       await page.setViewportSize({width,height:width===390?844:900});
       await page.waitForTimeout(280);
       await page.screenshot({path:dir+'/'+id+width+'.png'});
     }
   }else{
     const result=await canvas.evaluate(c=>{
       const gl=c.getContext('webgl2'), w=c.width,h=c.height, seek=document.querySelector('dialog [data-seek]');
       const toggle=document.querySelector('dialog [data-effects]');
       const pixels=()=>{const buf=new Uint8Array(w*h*4);gl.readPixels(0,0,w,h,gl.RGBA,gl.UNSIGNED_BYTE,buf);return buf};
       const poster=+seek.value,frames=[];
       let best=-1,shot;
       for(const t of [poster,...Array.from({length:12},(_,i)=>+seek.max*i/12)]){
         seek.value=t;seek.dispatchEvent(new Event('input'));
         const a=pixels();
         toggle.click();
         const b=pixels();
         toggle.click();
         let diff=0,edge=0;
         for(let j=0;j<a.length;j+=4){
           if(Math.max(Math.abs(a[j]-b[j]),Math.abs(a[j+1]-b[j+1]),Math.abs(a[j+2]-b[j+2]),Math.abs(a[j+3]-b[j+3]))<10)continue;
           diff++;
           const x=j/4%w,y=Math.floor(j/4/w);
           if(x<2||x>=w-2||y<2||y>=h-2)edge++;
         }
         frames.push({t,diff,edge});
         if(diff>best){best=diff;shot=c.toDataURL('image/png').split(',')[1]}
       }
       return {frames,w,h,best,shot,calls:c.dataset.calls,textures:c.dataset.textures};
     });
     const {shot,...stats}=result;
     await writeFile(dir+'/'+id+'.png',Buffer.from(shot,'base64'));
     rows.push({id,opened,animation,...stats});
     console.log(id,opened,result.best,result.textures,Math.max(...result.frames.map(f=>f.edge)));
     await writeFile(dir+'/report.json',JSON.stringify(rows));
   }
   await page.keyboard.press('Escape');
   await row.locator('summary').evaluate(e=>e.click());
 }
 await page.close();
}finally{await jar.close();await browser.close()}
