import { partners } from './partners.js';
import {
  ACESFilmicToneMapping, Box3, DirectionalLight, Group, HemisphereLight, MeshBasicMaterial, MeshStandardMaterial,
  PCFShadowMap, PerspectiveCamera, PointLight, Scene, Vector3, WebGLRenderer,
} from 'three';
import { GLTFLoader } from 'three/addons/loaders/GLTFLoader.js';
import { MeshoptDecoder } from 'three/addons/libs/meshopt_decoder.module.js';

const loader = new GLTFLoader().setMeshoptDecoder(MeshoptDecoder);
const still = matchMedia('(prefers-reduced-motion: reduce)');

const materials = {
  toy: new MeshStandardMaterial({ vertexColors: true, roughness: 0.62 }),
  glow: new MeshBasicMaterial({ vertexColors: true, toneMapped: false }),
  water: new MeshStandardMaterial({ vertexColors: true, roughness: 0.12, transparent: true, opacity: 0.82 }),
};

// The start of an object's name says how it moves. `p` keeps the ones of a kind out of step.
const moves = {
  flame: (o, t, p) => { o.scale.y = o.userData.s.y * (0.85 + 0.3 * Math.sin(t * 9 + p * 5) * Math.sin(t * 5.3 + p)); o.rotation.y = t * 0.8 + p; },
  bob: (o, t, p) => { const b = Math.sin(t * 2.1 + p * 2); o.scale.y = o.userData.s.y * (1 + 0.022 * b); o.rotation.y = o.userData.r + 0.07 * Math.sin(t * 0.7 + p); },
  fly: (o, t, p) => {
    const a = t * 0.45 + p;
    o.position.set(Math.cos(a) * 3.1, o.userData.p.y + 0.25 * Math.sin(t * 1.7), Math.sin(a) * 3.1);
    o.rotation.set(0.18, -a - Math.PI / 2, 0);
  },
  hover: (o, t, p) => { o.position.y = o.userData.p.y + 0.12 * Math.sin(t * 1.6 + p); },
  wingl: (o, t) => { o.rotation.x = -0.55 * Math.sin(t * 9); },
  wingr: (o, t) => { o.rotation.x = 0.55 * Math.sin(t * 9); },
  sway: (o, t, p) => { o.rotation.z = 0.025 * Math.sin(t * 1.3 + p); o.rotation.x = 0.02 * Math.sin(t + p); },
  spin: (o, t) => { o.rotation.y = o.userData.r + t * 0.6; },
  drop: (o, t, p) => { const k = (t * 0.55 + p * 0.2) % 1; o.position.y = o.userData.p0 - k * 4.4; o.scale.setScalar(Math.min(1, (1 - k) * 3)); },
  ripple: (o, t) => { o.position.y = o.userData.p.y + 0.035 * Math.sin(t * 1.5); },
  blink: (o, t, p) => { o.visible = (t * 0.9 + p * 0.37) % 1 < 0.6; },
};

export async function show(figure) {
  const canvas = figure.querySelector('canvas');
  const { scene: model } = await loader.loadAsync(figure.dataset.scene);

  const renderer = new WebGLRenderer({ canvas, antialias: true, alpha: true });
  renderer.setPixelRatio(Math.min(devicePixelRatio, 2));
  renderer.toneMapping = ACESFilmicToneMapping;
  renderer.toneMappingExposure = 1.15;
  renderer.shadowMap.enabled = true;
  renderer.shadowMap.type = PCFShadowMap;

  const actors = [];
  const drops = [];
  model.traverse((o) => {
    if (o.isMesh) {
      const kind = o.material.name in materials ? o.material.name : 'toy';
      o.material = materials[kind];
      o.castShadow = kind === 'toy';
      o.receiveShadow = kind !== 'glow';
    }
    const kind = o.name.split('_')[0];
    if (!moves[kind]) return;
    o.userData = { s: o.scale.clone(), p: o.position.clone(), r: o.rotation.y };
    if (kind === 'drop') drops.push(o);
    actors.push([moves[kind], o]);
  });
  const top = Math.max(...drops.map((o) => o.position.y));
  drops.forEach((o) => { o.userData.p0 = top; });

  // Things that fly or fall should not push the camera away.
  const box = new Box3();
  const loose = (o) => o && (/^(drop|fly)/.test(o.name) || loose(o.parent));
  model.traverse((o) => { if (o.isMesh && !loose(o)) box.expandByObject(o); });
  const size = box.getSize(new Vector3());
  const middle = box.getCenter(new Vector3());
  const radius = Math.max(size.x, size.z) / 2;
  const stage = new Group();
  model.position.sub(middle);
  stage.add(model);

  const drawPartners = await partners(model, new URL(figure.dataset.scene, document.baseURI).href, loader, materials.toy);
  const scene = new Scene();
  scene.add(stage, new HemisphereLight('#dff1ff', '#6b5a72', 1.7));
  const sun = new DirectionalLight('#fff0d6', 3.1);
  sun.position.set(radius * 1.1, radius * 2.2, radius * 1.3);
  sun.castShadow = true;
  sun.shadow.mapSize.set(1024, 1024);
  sun.shadow.bias = -0.0006;
  sun.shadow.normalBias = 0.05;
  Object.assign(sun.shadow.camera, { left: -radius * 1.5, right: radius * 1.5, top: radius * 1.5, bottom: -radius * 1.5, far: radius * 7 });
  const rim = new DirectionalLight('#7fd8ff', 1.1);
  rim.position.set(-radius * 2, radius, -radius * 2);
  scene.add(sun, rim);
  const fires = [];
  model.traverse((o) => {
    if (!o.visible || !/^flame.*_0$/.test(o.name) || fires.length > 1) return;
    const light = new PointLight('#ff8a3c', 5, 5);
    light.position.copy(o.position).y += 0.6;
    model.add(light);
    fires.push(light);
  });

  const camera = new PerspectiveCamera(26, 1, 0.1, 200);
  const tilt = 0.44;
  // The scene swings around its best side, so that signs and faces stay in view.
  const side = Number(figure.dataset.side);
  let turn = side;
  let dragged = 0;
  let push = 0;
  let held = null;

  const place = () => {
    const { clientWidth: w, clientHeight: h } = figure;
    if (!w || !h) return;
    renderer.setSize(w, h, false);
    camera.aspect = w / h;
    const half = Math.tan((camera.fov * Math.PI) / 360);
    const tall = size.y * Math.cos(tilt) + radius * 2 * Math.sin(tilt);
    const far = Math.max((radius * 1.2) / (half * camera.aspect), (tall * 0.5) / half) + radius * 0.35;
    camera.position.set(0, Math.sin(tilt) * far, Math.cos(tilt) * far);
    camera.lookAt(0, 0, 0);
    camera.updateProjectionMatrix();
  };

  const draw = (t) => {
    for (const [i, [move, o]] of actors.entries()) move(o, t, i);
    fires.forEach((light, i) => { light.intensity = 5 + Math.sin(t * 11 + i) + Math.sin(t * 7.3); });
    stage.rotation.y = turn;
    drawPartners(t);
    renderer.render(scene, camera);
  };

  figure.querySelector('.rotate').addEventListener('click', () => {
    push = 0;
    dragged += Math.PI / 4;
    turn += Math.PI / 4;
    draw(clock || 0.6);
  });
  canvas.addEventListener('pointerdown', (e) => { held = e.clientX; canvas.setPointerCapture(e.pointerId); });
  canvas.addEventListener('pointermove', (e) => {
    if (held === null) return;
    push = (e.clientX - held) * 0.008;
    dragged += push;
    turn = side + dragged;
    held = e.clientX;
    if (still.matches) draw(0.6);
  });
  for (const end of ['pointerup', 'pointercancel']) canvas.addEventListener(end, () => { held = null; });

  let last = 0;
  let clock = 0;
  const frame = (now) => {
    const step = Math.min(0.05, (now - last) / 1000);
    last = now;
    clock += step;
    if (held === null) {
      push *= 0.94;
      dragged += push;
    }
    turn = side + dragged + 0.4 * Math.sin(clock * 0.35);
    draw(clock);
  };
  place();
  draw(0.6);
  figure.classList.add('ready');
  new ResizeObserver(() => { place(); draw(clock || 0.6); }).observe(figure);

  let visible = false;
  const update = () => renderer.setAnimationLoop(visible && !still.matches ? frame : null);
  new IntersectionObserver(([entry]) => { visible = entry.isIntersecting; update(); }).observe(figure);
  still.addEventListener('change', update);
}
