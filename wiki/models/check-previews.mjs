// Validate the same compressed bytes and animation names the modal will load.
import assert from 'node:assert/strict';
import {readFile} from 'node:fs/promises';
import {AnimationMixer, Box3, Vector3} from 'three';
import {GLTFLoader} from 'three/addons/loaders/GLTFLoader.js';
import {MeshoptDecoder} from 'three/addons/libs/meshopt_decoder.module.js';
import {previews, species} from '../src/data/mod.mjs';

const loader = new GLTFLoader().setMeshoptDecoder(MeshoptDecoder);
let count=0;
for (const {id} of species) {
  const bytes=await readFile('public/previews/'+id+'.glb');
  const {scene,animations}=await loader.parseAsync(bytes.buffer.slice(bytes.byteOffset,bytes.byteOffset+bytes.length),'');
  const mixer = new AnimationMixer(scene);
  const meshes=[];
  scene.traverse(o=>{ if (o.isMesh) meshes.push(o); });
  assert.ok(meshes.length && meshes.every(o=>o.geometry.attributes.color),id);
  for (const {track} of previews.filter(p=>p.id===id)) {
    const clip=animations.find(a=>a.name===track);
    assert.ok(clip?.duration>0 && clip.validate(),id+'.'+track);
    const action=mixer.clipAction(clip).play();
    let first, changed=false;
    for (let i=0;i<24;i++) {
      mixer.setTime(clip.duration*i/24);
      const box=new Box3().setFromObject(scene);
      const size=box.getSize(new Vector3()).length();
      assert.ok(Number.isFinite(size) && size>0,id+'.'+track);
      first ??= meshes.map(o=>o.matrixWorld.clone());
      changed ||= meshes.some((o,n)=>!o.matrixWorld.equals(first[n]));
    }
    assert.ok(changed,id+'.'+track);
    action.stop();
    count++;
  }
  mixer.uncacheRoot(scene);
}
console.log(species.length,'painted rigs decoded,',count,'moving clips sampled');
