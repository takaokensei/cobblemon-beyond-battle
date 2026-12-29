import { partners } from './partners.js';
import {
  ACESFilmicToneMapping,
  Box3,
  DirectionalLight,
  Group,
  HemisphereLight,
  MeshBasicMaterial,
  MeshStandardMaterial,
  PCFShadowMap,
  PerspectiveCamera,
  PointLight,
  Scene,
  Vector3,
  WebGLRenderer,
} from 'three';
import { GLTFLoader } from 'three/addons/loaders/GLTFLoader.js';
import { MeshoptDecoder } from 'three/addons/libs/meshopt_decoder.module.js';

const loader = new GLTFLoader().setMeshoptDecoder(MeshoptDecoder);
const still = matchMedia('(prefers-reduced-motion: reduce)');

// The start of an object's name says how it moves. `p` keeps the ones of a kind out of step.
const moves = {
  flame: (o, t, p) => {
    o.scale.y = o.userData.s.y * (0.85 + 0.3 * Math.sin(t * 9 + p * 5) * Math.sin(t * 5.3 + p));
    o.rotation.y = t * 0.8 + p;
  },
  bob: (o, t, p) => {
    const b = Math.sin(t * 2.1 + p * 2);
    o.scale.y = o.userData.s.y * (1 + 0.022 * b);
    o.rotation.y = o.userData.r + 0.07 * Math.sin(t * 0.7 + p);
  },
  fly: (o, t, p) => {
    const a = t * 0.45 + p;
    o.position.set(Math.cos(a) * 3.1, o.userData.p.y + 0.25 * Math.sin(t * 1.7), Math.sin(a) * 3.1);
    o.rotation.set(0.18, -a - Math.PI / 2, 0);
  },
  hover: (o, t, p) => {
    o.position.y = o.userData.p.y + 0.12 * Math.sin(t * 1.6 + p);
  },
  wingl: (o, t) => {
    o.rotation.x = -0.55 * Math.sin(t * 9);
  },
  wingr: (o, t) => {
    o.rotation.x = 0.55 * Math.sin(t * 9);
  },
  sway: (o, t, p) => {
    o.rotation.z = 0.025 * Math.sin(t * 1.3 + p);
    o.rotation.x = 0.02 * Math.sin(t + p);
  },
  spin: (o, t) => {
    o.rotation.y = o.userData.r + t * 0.6;
  },
  drop: (o, t, p) => {
    const k = (t * 0.55 + p * 0.2) % 1;
    o.position.y = o.userData.p0 - k * 3.5;
    o.scale.setScalar(Math.min(1, (1 - k) * 4));
  },
  ripple: (o, t) => {
    o.position.y = o.userData.p.y + 0.035 * Math.sin(t * 1.5);
  },
  blink: (o, t, p) => {
    o.visible = (t * 0.9 + p * 0.37) % 1 < 0.6;
  },
};

export async function show(figure, fail) {
  const materials = {
    toy: new MeshStandardMaterial({ vertexColors: true, roughness: 0.62 }),
    glow: new MeshBasicMaterial({ vertexColors: true, toneMapped: false }),
    water: new MeshStandardMaterial({ vertexColors: true, roughness: 0.12, transparent: true, opacity: 0.82 }),
  };

  const canvas = figure.querySelector('canvas');
  const viewport = canvas.parentElement;
  const controller = new AbortController();
  const { signal } = controller;
  const url = new URL(figure.dataset.scene, document.baseURI);
  const queue = new Map();
  const fetchAsset = (path) => {
    if (!queue.has(path))
      queue.set(
        path,
        loader.loadAsync(path).catch(() => null),
      );
    return queue.get(path);
  };
  for (const [actor, rev] of Object.entries(JSON.parse(figure.dataset.actors))) {
    fetchAsset(new URL('../partners/' + actor + '.glb?v=' + rev, url).href);
  }
  const { scene: model } = await fetchAsset(url.href);

  const renderer = new WebGLRenderer({ canvas, antialias: true, alpha: true });

  renderer.toneMapping = ACESFilmicToneMapping;
  renderer.toneMappingExposure = 1.15;
  const lightMode = matchMedia('(max-width: 760px)').matches || navigator.hardwareConcurrency <= 4;
  renderer.shadowMap.enabled = !lightMode;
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
  drops.forEach((o) => {
    o.userData.p0 = top;
  });

  const drawPartners = await partners(
    model,
    url.href,
    { loadAsync: fetchAsset },
    materials.toy,
    JSON.parse(figure.dataset.actors),
  );
  drawPartners(1.6);
  // Things that fly or fall should not push the camera away.
  const box = new Box3();
  const loose = (o) => o && (/^(drop|fly)/.test(o.name) || loose(o.parent));
  model.updateMatrixWorld(true);
  model.traverseVisible((o) => {
    if (o.isMesh && !loose(o) && !o.name.startsWith('jet-')) box.expandByObject(o);
  });
  const size = box.getSize(new Vector3());
  const middle = box.getCenter(new Vector3());
  const radius = Math.max(size.x, size.z) / 2;
  const stage = new Group();
  model.position.sub(middle);
  stage.add(model);

  const scene = new Scene();
  scene.add(stage, new HemisphereLight('#dff1ff', '#6b5a72', 1.7));
  const sun = new DirectionalLight('#fff0d6', 3.1);
  sun.position.set(radius * 1.1, radius * 2.2, radius * 1.3);
  sun.castShadow = true;
  sun.shadow.mapSize.set(1024, 1024);
  sun.shadow.bias = -0.0006;
  sun.shadow.normalBias = 0.05;
  Object.assign(sun.shadow.camera, {
    left: -radius * 1.5,
    right: radius * 1.5,
    top: radius * 1.5,
    bottom: -radius * 1.5,
    far: radius * 7,
  });
  const rim = new DirectionalLight('#7fd8ff', 1.1);
  rim.position.set(-radius * 2, radius, -radius * 2);
  scene.add(sun, rim);
  const fires = [];
  model.traverse((o) => {
    if (
      lightMode ||
      !o.visible ||
      /^flame_(impact|tail)/.test(o.name) ||
      !/^flame.*_0$/.test(o.name) ||
      fires.length > 1
    )
      return;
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
  let target = null;
  let push = 0;
  let held = null;

  let pixelBudget = 800000;
  const place = () => {
    const { clientWidth: w, clientHeight: h } = viewport;
    if (!w || !h) return;
    renderer.setPixelRatio(Math.min(devicePixelRatio, 2, Math.sqrt(pixelBudget / (w * h))));
    renderer.setSize(w, h, false);
    camera.aspect = w / h;
    const half = Math.tan((camera.fov * Math.PI) / 360);
    const tall = size.y * Math.cos(tilt) + radius * 2 * Math.sin(tilt);
    const far =
      (figure.classList.contains('wide') ? 0.96 : 1) *
        Math.max((radius * 1.2) / (half * camera.aspect), (tall * 0.5) / half) +
      radius * 0.35;
    camera.position.set(0, Math.sin(tilt) * far, Math.cos(tilt) * far);
    camera.lookAt(0, 0, 0);
    camera.updateProjectionMatrix();
  };

  // A short fading spray breaks up the lower edge of the waterfall.
  const spray = drops.map((drop) => {
    const mist = drop.clone();
    mist.name = 'mist';
    model.add(mist);
    return mist;
  });
  const draw = (t) => {
    for (const [i, [move, o]] of actors.entries()) move(o, t, i);
    spray.forEach((mist, i) => {
      const u = (t * 0.9 + i / spray.length) % 1;
      mist.position.copy(drops[i].position);
      mist.position.x += u * 0.45;
      mist.position.z += Math.sin(i * 4) * u * 0.45;
      mist.position.y = top - 2.8 - u * 0.72;
      mist.scale.setScalar(0.48 * Math.sin(Math.PI * u));
    });
    fires.forEach((light, i) => {
      light.intensity = 5 + Math.sin(t * 11 + i) + Math.sin(t * 7.3);
    });
    stage.rotation.y = turn;
    drawPartners(t);
    renderer.render(scene, camera);
  };

  let clock = 1.6,
    last = 0,
    visible = false,
    paused = false;
  const pause = figure.querySelector('[data-pause]');
  const pauseText = pause.textContent;
  try {
    paused = localStorage.getItem('island.pause') === 'true';
  } catch {}
  const frozen = () => paused || still.matches;
  let samples = 0,
    slow = 0;
  const frame = (now) => {
    const dt = last ? (now - last) / 1000 : 0;
    last = now;
    clock += dt;
    // Avoid degrading a scene because of a single shader compilation or background tab.
    if (dt > 0 && samples < 16) {
      samples++;
      if (dt > 0.05) slow++;
      if (samples === 16 && slow >= 12) {
        renderer.shadowMap.enabled = false;
        fires.forEach((light) => (light.visible = false));
        pixelBudget = 180000;
        place();
      }
    }
    const step = Math.min(dt, 0.08);
    if (held === null && target !== null) {
      turn += (target - turn) * (1 - Math.exp(-15 * step));
      if (Math.abs(target - turn) < 0.001) {
        turn = target;
        target = null;
      }
    } else if (held === null) {
      const decay = Math.pow(0.94, step * 60);
      turn += (push * (1 - decay)) / (-60 * Math.log(0.94));
      push *= decay;
    }
    draw(clock);
  };
  function update() {
    last = 0;
    pause.hidden = still.matches;
    pause.textContent = paused ? pause.dataset.play : pauseText;
    if (frozen()) {
      push = 0;
      target = null;
    }
    renderer.setAnimationLoop(visible && !document.hidden && !frozen() ? frame : null);
  }
  pause.addEventListener(
    'click',
    () => {
      paused = !paused;
      try {
        localStorage.setItem('island.pause', String(paused));
      } catch {}
      update();
    },
    { signal },
  );
  for (const control of figure.querySelectorAll('[data-turn]'))
    control.addEventListener(
      'click',
      () => {
        const dir = Number(control.dataset.turn);
        push = 0;
        target = dir ? (target ?? turn) + (dir * Math.PI) / 4 : side;
        if (!dir) target += Math.round((turn - side) / (2 * Math.PI)) * 2 * Math.PI;
        if (frozen()) {
          turn = target;
          target = null;
          draw(clock);
        }
      },
      { signal },
    );
  let prev = 0;
  canvas.addEventListener(
    'pointerdown',
    (e) => {
      held = e.clientX;
      prev = e.timeStamp;
      push = 0;
      target = null;
      if (e.isTrusted) canvas.setPointerCapture(e.pointerId);
    },
    { signal },
  );
  canvas.addEventListener(
    'pointermove',
    (e) => {
      if (held === null) return;
      const delta = (e.clientX - held) * 0.008;
      turn += delta;
      push = Math.max(-4, Math.min(4, (delta * 1000) / Math.max(8, e.timeStamp - prev)));
      prev = e.timeStamp;
      held = e.clientX;
      if (frozen()) draw(clock);
    },
    { signal },
  );
  for (const event of ['pointerup', 'pointercancel', 'lostpointercapture'])
    canvas.addEventListener(
      event,
      (e) => {
        held = null;
        if (frozen() || e.timeStamp - prev > 80) push = 0;
      },
      { signal },
    );
  canvas.addEventListener(
    'webglcontextlost',
    (e) => {
      e.preventDefault();
      fail();
    },
    { signal },
  );
  const resize = new ResizeObserver(() => {
    place();
    draw(clock);
  });
  const view = new IntersectionObserver(([entry]) => {
    visible = entry.isIntersecting;
    update();
  });
  function dispose() {
    controller.abort();
    resize.disconnect();
    view.disconnect();
    renderer.setAnimationLoop(null);
    const resources = new Set();
    scene.traverse((o) => {
      if (o.geometry) resources.add(o.geometry);
      if (o.material) resources.add(o.material);
      o.shadow?.dispose();
    });
    resources.forEach((r) => r.dispose());
    renderer.dispose();
    canvas.replaceWith(canvas.cloneNode(false));
  }
  try {
    place();
    draw(clock);
    if (renderer.getContext().isContextLost()) throw Error('WebGL unavailable');
    canvas.dataset.stats = JSON.stringify({
      calls: renderer.info.render.calls,
      triangles: renderer.info.render.triangles,
      textures: renderer.info.memory.textures,
    });
    figure.classList.add('ready');
    resize.observe(viewport);
    view.observe(figure);
    still.addEventListener('change', update, { signal });
    document.addEventListener('visibilitychange', update, { signal });
    update();
    return dispose;
  } catch (error) {
    dispose();
    throw error;
  }
}
