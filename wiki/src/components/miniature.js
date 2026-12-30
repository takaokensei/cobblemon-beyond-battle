import {
  Box3, DirectionalLight, Group, HemisphereLight, MeshStandardMaterial,
  OrthographicCamera, Scene, Vector3, WebGLRenderer,
} from 'three';
import { GLTFLoader } from 'three/addons/loaders/GLTFLoader.js';
import { MeshoptDecoder } from 'three/addons/libs/meshopt_decoder.module.js';

// One owner per canvas. A close during fetch or decode must never resurrect a renderer.
async function load(url,signal) {
  const response = await fetch(url,{signal});
  if (!response.ok) throw Error(response.statusText);
  return new GLTFLoader().setMeshoptDecoder(MeshoptDecoder).parseAsync(await response.arrayBuffer(),'');
}

export async function miniature(host, url, signal) {
  const asset = url ? await load(url,signal) : {scene:new Group(),animations:[]};
  const model = asset.scene;
  if(!url) model.name='locator_mouth';
  const scene = new Scene(), pivot = new Group();
  const material = url && new MeshStandardMaterial({vertexColors:true,roughness:.88});
  const camera = new OrthographicCamera(-1,1,1,-1,.01,30);
  camera.position.set(0,cameraHeight,cameraDistance);
  camera.lookAt(0,0,0);
  const sky = new HemisphereLight(0xe6f8ff,0xe4a392,1.9);
  const sun = new DirectionalLight(0xffeed5,2.3);
  const rim = new DirectionalLight(0x91deff,2);
  sun.position.set(3,6,4);
  rim.position.set(-3,3,-4);
  scene.add(sky,sun,rim,pivot);
  pivot.add(model);
  model.traverse(o=>{
    if (!o.isMesh) return;
    o.material.dispose();
    o.material = material;
  });
  const canvas = document.createElement('canvas');
  let renderer;
  function dispose() {
    const resources = new Set();
    scene.traverse(o=>{
      if (o.isInstancedMesh) o.dispose();
      if (o.geometry) resources.add(o.geometry);
      if (o.material) resources.add(o.material);
    });
    resources.forEach(r=>r.dispose());
    renderer?.setAnimationLoop(null);
    renderer?.dispose();
    if (renderer && !renderer.getContext().isContextLost()) renderer.forceContextLoss();
    canvas.remove();
  }
  if (signal.aborted) { dispose(); signal.throwIfAborted(); }
  try {
    renderer = new WebGLRenderer({canvas,alpha:true,antialias:true});
  } catch (e) { dispose(); throw e; }
  signal.addEventListener('abort',dispose,{once:true});
  renderer.setPixelRatio(Math.min(devicePixelRatio,2));
  host.replaceChildren(canvas);
  function size() {
    const w = host.clientWidth, h = host.clientHeight;
    if (!w || !h) return;
    const aspect = w/h;
    camera.right = Math.max(aspect,1);
    camera.left = -camera.right;
    camera.top = Math.max(1,1/aspect);
    camera.bottom = -camera.top;
    camera.updateProjectionMatrix();
    renderer.setSize(w,h,false);
  }
  size();
  const frame=(box,diameter)=>frameModel(model,box,diameter);
  return {scene,pivot,model,clips:asset.animations,camera,renderer,canvas,size,frame,sun,sky};
}

// The offline cast sampler uses the same camera and actor normalization.
export const cameraHeight=1.25, cameraDistance=6;
export function frameModel(model,box=new Box3().setFromObject(model),diameter=1.48){
  const center=box.getCenter(new Vector3());
  const extent=box.getSize(new Vector3());
  const scale=diameter/Math.max(extent.y,Math.hypot(extent.x,extent.z),.001);
  model.scale.setScalar(scale);
  model.position.copy(center).multiplyScalar(-scale);
  return extent.multiplyScalar(scale);
}
