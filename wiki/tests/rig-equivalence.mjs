// Run from wiki/. No CDN or production instrumentation required.
import {chromium} from 'playwright';
import {readdir,writeFile} from 'node:fs/promises';
import assert from 'node:assert/strict';
const browser=await chromium.launch({executablePath:process.env.CHROME,args:['--enable-unsafe-swiftshader']});
try {
 const page=await browser.newPage();
 await page.route('http://rig.test/**',route=>{
   const path=new URL(route.request().url()).pathname.slice(1);
   if (!path) return route.fulfill({contentType:'text/html',body:'<script type="importmap">'+JSON.stringify({imports:{three:'/node_modules/three/build/three.module.js','three/addons/':'/node_modules/three/examples/jsm/'}})+'</script>'});
   if(!/^(node_modules\/three|src\/components|public\/previews)\/[\w./-]+$/.test(path))return route.abort();
   return route.fulfill({path});
 });
 page.on('console',m=>{if(m.type()==='error') console.error(m.text())});
 await page.goto('http://rig.test/');
 const files=(await readdir('public/previews')).filter(f=>f.endsWith('.glb')).sort();
 const result=await page.evaluate(async files=>{
   const T=await import('three'),{GLTFLoader}=await import('three/addons/loaders/GLTFLoader.js');
   const {MeshoptDecoder}=await import('three/addons/libs/meshopt_decoder.module.js');
   const {batchRig}=await import('/src/components/rig-batch.js');
   const loader=new GLTFLoader().setMeshoptDecoder(MeshoptDecoder);
   const renderer=new T.WebGLRenderer({alpha:true,antialias:false});
   const n=144;
   renderer.setSize(n,n);
   const gl=renderer.getContext();
   const data=[],failures=[];
   function render(scene,camera){
     renderer.render(scene,camera);
     const pixels=new Uint8Array(n*n*4);
     gl.readPixels(0,0,n,n,gl.RGBA,gl.UNSIGNED_BYTE,pixels);
     return pixels;
   }
   for(const file of files){
     const start=performance.now();
     const {scene:model,animations}=await loader.loadAsync('/public/previews/'+file);
     const decoded=performance.now();
     const scene=new T.Scene(),camera=new T.OrthographicCamera(-1,1,1,-1,.01,30);
     camera.position.set(0,1.25,6);camera.lookAt(0,0,0);
     const sun=new T.DirectionalLight(0xffeed5,2.3);sun.position.set(3,6,4);
     const rim=new T.DirectionalLight(0x91deff,2);rim.position.set(-3,3,-4);
     scene.add(model,sun,rim,new T.HemisphereLight(0xe6f8ff,0xe4a392,1.9));
     const parts=[],nodes=[],mat=new T.MeshStandardMaterial({vertexColors:true,roughness:.88});
     model.traverse(o=>{nodes.push(o);if(o.isMesh){parts.push(o);o.material.dispose();o.material=mat}});
     const mixer=new T.AnimationMixer(model);
     const ctrl=new AbortController();
     if(!data.length)render(scene,camera);
     const baseline=renderer.info.memory.textures;
     batchRig(scene,model,ctrl.signal);
     const batch=scene.children.find(o=>o.isSkinnedMesh);
     let frames=0,changed=0,worst=0,peak=0,calls=[],triangles=[],mass=0;
     const initialized=performance.now();
     for(const clip of animations){
       if(!clip.validate())throw Error(file+clip.name);
       const action=mixer.clipAction(clip).play();
       for(const fraction of [.06,.43,.81]){
         mixer.setTime(clip.duration*fraction);
         model.rotation.y=fraction*5;
         model.updateMatrixWorld(true);
         const box=new T.Box3().setFromObject(model);
         const center=box.getCenter(new T.Vector3()),size=box.getSize(new T.Vector3()).length();
         camera.position.copy(center).add(new T.Vector3(0,1.25,6));
         camera.lookAt(center);camera.zoom=1.85/size;camera.updateProjectionMatrix();
         const pose=nodes.map(o=>o.matrixWorld.clone());
         if(batch){batch.visible=false;parts.forEach(o=>o.visible=true)}
         const a=render(scene,camera);
         calls[0]=renderer.info.render.calls;triangles[0]=renderer.info.render.triangles;
         if(batch){batch.visible=true;parts.forEach(o=>o.visible=false)}
         const b=render(scene,camera);
         calls[1]=renderer.info.render.calls;triangles[1]=renderer.info.render.triangles;
         let diff=0,occupied=0,error=0;
         for(let j=0;j<a.length;j+=4){
           if(a[j+3])occupied++;
           const d=Math.max(...[0,1,2,3].map(k=>Math.abs(a[j+k]-b[j+k])));
           if(d>4)diff++;
           error+=d;
         }
         if(!occupied||diff>Math.max(6,occupied*.01)||triangles[0]!==triangles[1]||nodes.some((o,i)=>!pose[i].equals(o.matrixWorld)))
           failures.push({file,clip:clip.name,fraction,diff,occupied});
         frames++;changed+=diff;mass+=occupied;peak=Math.max(peak,diff);worst=Math.max(worst,error/n/n);
       }
       action.stop();
     }
     ctrl.abort();mixer.stopAllAction();mixer.uncacheRoot(model);
     parts.forEach(o=>o.geometry.dispose());batch?.geometry.dispose();batch?.material.dispose();mat.dispose();
     if(batch?.skeleton.boneTexture || renderer.info.memory.textures!==baseline||renderer.info.memory.geometries)failures.push({file,leak:{...renderer.info.memory}});
     data.push({file,decodeMs:decoded-start,setupMs:initialized-decoded,batched:!!batch,clips:animations.length,frames,calls,triangles,changed,mass,peak,worst});
   }
   renderer.dispose();renderer.forceContextLoss();
   return {data,failures};
 },files);
 await writeFile('../build/rig-audit.json',JSON.stringify(result,null,2));
 console.log(files.length,'rigs',result.data.filter(x=>x.batched).length,'batched',result.data.reduce((n,x)=>n+x.frames,0),'frames',result.failures.length,'failures',result.failures.slice(0,3));
 assert.equal(result.failures.length,0);
}finally{await browser.close()}
