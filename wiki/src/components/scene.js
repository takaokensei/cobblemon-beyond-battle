import { ambience } from './ambience.js';
import { worldDirector } from './world-director.js';
import { bounds, frameCamera, orbit } from './framing.js';
import { fastStage } from './fast-stage.js';
import { props } from './props.js';
import { partners } from './partners.js';
import {
  ACESFilmicToneMapping,
  Color, CircleGeometry, Mesh, Float32BufferAttribute,
  Raycaster,
  DirectionalLight,
  Group,
  HemisphereLight,
  MeshBasicMaterial,
  MeshStandardMaterial,
  PCFShadowMap,
  PerspectiveCamera,
  PointLight,
  Scene,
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
  fly: orbit,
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
    water: new MeshStandardMaterial({
      vertexColors: true,
      roughness: 0.12,
      transparent: true,
      opacity: 0.82,
    }),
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
  const { scene: model, animations } = await fetchAsset(url.href);
  const environment = props(model, animations);
  environment.sample(1.6);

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
    if (environment.animated.has(o)) return;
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
  const { size, middle, radius } = bounds(model);
  const stage = new Group();
  model.position.sub(middle);
  stage.add(model);

  const scene = new Scene();
  const sky = new HemisphereLight('#dff1ff', '#6b5a72', 1.7);
  scene.add(stage, sky);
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
      (lightMode && !figure.classList.contains("wide")) ||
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

  // The scene swings around its best side, so that signs and faces stay in view.
  const side = Number(figure.dataset.side);
  let turn = side;
  let target = null;
  let push = 0;
  let held = null;

  const MIN_DPR = 1.0;
  let economical = false;
  const place = () => {
    const { clientWidth: w, clientHeight: h } = viewport;
    if (!w || !h) return;
    renderer.setPixelRatio(Math.max(MIN_DPR, Math.min(devicePixelRatio, economical ? 1.82 : 2)));
    renderer.setSize(w, h, false);
    camera.aspect = w / h;
    frameCamera(camera, size, radius, figure.classList.contains('wide'));
  };

  // A short fading spray breaks up the lower edge of the waterfall.
  const spray = drops.map((drop) => {
    const mist = drop.clone();
    mist.name = 'mist';
    model.add(mist);
    return mist;
  });
  const theme = () => Number(document.documentElement.dataset.theme === 'dark');
  const sunset = new Color('#ff9648');
  const day = new Color('#ffdf9b'),
    moon = new Color('#9ccaff');
  const clear = new Color('#ffffff'),
    deep = new Color('#6398ca');
  let night = theme();
  const home = figure.classList.contains('wide');
  const director = home && worldDirector(model, drawPartners.cast, drawPartners.trigger, fires[0]);
  if (director) drawPartners.direct = director.pose;
  let batch = home ? fastStage(scene, model, materials.toy) : null;
  if (home) {
    renderer.shadowMap.enabled = false;
    const shape = new CircleGeometry(1, 24);
    // Feather the contact patch from the centre vertex to the rim without another texture.
    const colors = [];
    for (let i = 0; i < shape.attributes.position.count; i++) colors.push(1,1,1,i === 0 ? .83 : 0);
    shape.setAttribute('color', new Float32BufferAttribute(colors, 4));
    const shade = new MeshBasicMaterial({color:0x132c34, vertexColors:true, transparent:true, depthWrite:false});
    for (const actor of model.children.filter(o=>/^(bob_|trunk)/.test(o.name))) {
      const name = actor.name;
      const shadow = new Mesh(shape, shade);
      shadow.rotation.x = -Math.PI / 2;
      shadow.position.copy(actor.position);
      shadow.position.y = name === 'bob_tide' ? -.14 : .015;
      shadow.scale.set(.88,.68,1);
      if (name.startsWith('trunk')) {
        shadow.position.x -= .32;
        shadow.position.z += .3;
        shadow.scale.set(1.52,1.24,1);
      }
      model.add(shadow);
    }
  }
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
    const dusk = 4 * night * (1-night);
    fires.forEach((light, i) => {
      light.intensity = (home ? 1.4 + 3.4 * night + dusk : 4 + 6 * night) + (home ? .5 : 1) * (Math.sin(t * 11 + i) + Math.sin(t * 7.3));
    });
    sun.color.lerpColors(day, moon, night).lerp(sunset,dusk);
    sun.intensity = 3.05 - night * 1.55;
    sky.intensity = 1.72 - night * 0.68;
    rim.intensity = 1 + night * 0.58;
    materials.water.color.lerpColors(clear, deep, night);
    stage.rotation.y = turn;
    environment.sample(t);
    if (director) director.approach(t,night);
    drawPartners(t);
    if (director) director.draw(t, night);
    batch?.(night);
    renderer.render(scene, camera);
  };

  let clock = home ? 0 : url.pathname.endsWith('/moves.glb') ? 1.1 : 1.6,
    last = 0,
    visible = false,
    paused = false;
  const pause = figure.querySelector('[data-pause]');
  const pauseText = pause.ariaLabel;
  canvas.removeAttribute('aria-hidden');
  canvas.tabIndex = 0;
  canvas.role = 'group';
  canvas.ariaLabel = figure.querySelector('img').alt + (document.documentElement.lang.startsWith('pt')
    ? ' Use as setas para girar, Home para voltar e espaço para pausar.'
    : ' Use arrows to rotate, Home to reset and space to pause.');
  canvas.addEventListener('keydown', e => {
    const direction = {ArrowLeft:-1, ArrowRight:1, Home:0}[e.key];
    if (direction !== undefined) figure.querySelector('[data-turn="'+direction+'"]').click();
    else if (e.key === ' ' && !still.matches) pause.click();
    else return;
    e.preventDefault();
  }, {signal});
  try {
    paused = localStorage.getItem('island.pause') === 'true';
  } catch {}
  const frozen = () => paused || still.matches;

  if (home) ambience(figure.querySelector("[data-audio]"), signal);
  const effects = figure.querySelector('[data-effects]');
  let sound;
  if (effects) {
    const {moveAudio} = await import('./move-audio.js');
    sound = moveAudio(figure.querySelector('[data-move-sound]'), signal);
    sound.set((await import('../../effects/generated/flame.json')).default.sounds);
    model.userData.redraw=()=>{if(!signal.aborted && frozen() && visible)draw(clock)};
    model.userData.hideEffects = effects.ariaPressed === 'false';
    effects.addEventListener('click', () => {
      const hidden = model.userData.hideEffects = !model.userData.hideEffects;
      effects.ariaPressed = String(!hidden);
      effects.querySelector("span").textContent = hidden ? effects.dataset.off : effects.dataset.on;
      draw(clock);
    }, {signal});
  }
  const leaf = figure.querySelector('[data-leaf]');
  const trigger = () => {
    if (!frozen() && director) director.cue('leaf',clock);
  };
  leaf?.addEventListener('click', trigger, { signal });
  const lighting = new MutationObserver(() => {
    if (frozen() || !visible) {
      night = theme();
      if (visible && !document.hidden) draw(clock);
    }
  });
  lighting.observe(document.documentElement, { attributes: true, attributeFilter: ['data-theme'] });
  function report() {
    canvas.dataset.stats = JSON.stringify({
      calls: renderer.info.render.calls,
      triangles: renderer.info.render.triangles,
      textures: renderer.info.memory.textures,
      fast: !!batch,
    });
  }
  let samples = 0, slow = 0, fast = 0;
  const frame = (now) => {
    const dt = last ? (now - last) / 1000 : 0;
    last = now;
    clock += Math.min(0.25, dt);
    sound?.tick(clock%4);
    night += Math.sign(theme() - night) * Math.min(Math.abs(theme() - night), dt / (home ? 1 : .26));
    // Avoid degrading a scene because of a single shader compilation or background tab.
    if (dt > 0 && ++samples > 20) {
      slow = dt > .034 ? slow + 1 : Math.max(0, slow - 1);
      fast = dt < .021 ? fast + 1 : 0;
      if (!economical && slow >= 12) {
        economical = true;
        renderer.shadowMap.enabled = false;
        batch ??= fastStage(scene, model, materials.toy);
        place();
      } else if (economical && fast >= 90) {
        economical = false;
        slow = 0;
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
    if (samples % 20 === 0) report();
  };
  function update() {
    last = 0;
    if (leaf) leaf.hidden = frozen() || !drawPartners.trigger;
    pause.hidden = still.matches;
    pause.setAttribute("aria-pressed", String(paused));
    pause.ariaLabel = paused ? pause.dataset.play : pauseText;
    if (frozen()) {
      push = 0;
      target = null;
    }
    sound?.run(visible && !document.hidden && !frozen());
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
  const ray = new Raycaster();
  let prev = 0;
  canvas.addEventListener(
    'pointerdown',
    (e) => {
      if (!e.isPrimary || e.button !== 0) {
        held = null;
        return;
      }
      held = { id: e.pointerId, x: e.clientX, y: e.clientY, drag: false };
      prev = e.timeStamp;
      push = 0;
      target = null;
    },
    { signal },
  );
  canvas.addEventListener(
    'pointermove',
    (e) => {
      if (held?.id !== e.pointerId) return;
      const dx = e.clientX - held.x,
        dy = e.clientY - held.y;
      if (!held.drag) {
        if (Math.hypot(dx, dy) < 7) return;
        if (Math.abs(dy) >= Math.abs(dx)) {
          held = null;
          return;
        }
        held.drag = true;
        if (e.isTrusted) canvas.setPointerCapture(e.pointerId);
      }
      const delta = dx * 0.008;
      turn += delta;
      push = Math.max(-4, Math.min(4, (delta * 1000) / Math.max(8, e.timeStamp - prev)));
      prev = e.timeStamp;
      held.x = e.clientX;
      if (frozen()) draw(clock);
    },
    { signal },
  );
  function pick(e) {
    if (!director) return;
    const rect = canvas.getBoundingClientRect();
    const x = 2*(e.clientX-rect.left)/rect.width-1;
    ray.setFromCamera({x,y:1-2*(e.clientY-rect.top)/rect.height},camera);
    return director.pick(ray,x);
  }
  canvas.addEventListener('pointermove', e => {
    canvas.style.cursor = held?.drag ? 'grabbing' : !frozen() && pick(e) ? 'pointer' : 'grab';
  }, {signal});
  canvas.addEventListener('pointerleave', () => { canvas.style.cursor = ''; }, {signal});
  for (const event of ['pointerup', 'pointercancel', 'lostpointercapture'])
    canvas.addEventListener(
      event,
      (e) => {
        if (held?.id !== e.pointerId) return;
        if (event === 'pointerup' && !held.drag && !frozen()) {
          const hit = pick(e);
          if (hit) director.cue(hit,clock);
        }
        held = null;
        canvas.style.cursor = '';
        if (event !== 'pointerup' || frozen() || e.timeStamp - prev > 80) push = 0;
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
    if (visible && !document.hidden) draw(clock);
  });
  const view = new IntersectionObserver(([entry]) => {
    visible = entry.isIntersecting;
    if (visible && frozen() && !document.hidden) draw(clock);
    update();
  });
  function dispose() {
    lighting.disconnect();
    controller.abort();
    drawPartners.dispose();
    environment.dispose();
    resize.disconnect();
    view.disconnect();
    renderer.setAnimationLoop(null);
    const resources = new Set();
    scene.traverse((o) => {
      if (o.isInstancedMesh) o.dispose();
      if (o.geometry) resources.add(o.geometry);
      if (o.material) resources.add(o.material);
      o.shadow?.dispose();
    });
    resources.forEach((r) => r.dispose());
    renderer.dispose();
    if (!renderer.getContext().isContextLost()) renderer.forceContextLoss();
    const replacement = canvas.cloneNode(false);
    replacement.removeAttribute('tabindex');
    replacement.setAttribute('aria-hidden','true');
    canvas.replaceWith(replacement);
  }
  try {
    place();
    draw(clock);
    if (renderer.getContext().isContextLost()) throw Error('WebGL unavailable');
    report();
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
