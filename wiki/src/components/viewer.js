import { AnimationMixer, Box3, CircleGeometry, Float32BufferAttribute, Mesh, MeshBasicMaterial, Vector3 } from 'three';
import { miniature } from './miniature.js';
import { particles } from './particles.js';

const palette = {
  Fire:0xff6721, Water:0x35baff, Electric:0xffce23, Grass:0x66d837,
  Ice:0x88faff, Psychic:0xff5198, Rock:0xc59564, Fighting:0xff6038,
  Poison:0xc357fa, Ghost:0x9472ed, Ground:0xd58d47, Fairy:0xff97da,
  Dark:0x956fc9, Dragon:0x5864ff, Steel:0xbcd6ea, Flying:0xaff3ff,
  Bug:0xbedd4a, Normal:0xffdf9e,
};
// Holds without a named move use a representative element, never a learned-move claim.
const affinities = {
  Electric:'ampharos jolteon luxray', Fire:'blaziken chandelure flareon infernape moltres ninetales typhlosion',
  Ice:'glaceon articuno', Water:'feraligatr greninja milotic swampert vaporeon',
  Steel:'steelix metagross', Dark:'absol umbreon zoroark', Ghost:'mimikyu',
  Grass:'decidueye torterra venusaur', Dragon:'dragapult salamence', Psychic:'espeon',
  Rock:'rhydon', Fairy:'sylveon', Fighting:'lucario',
};

function effects(pivot, model, type, track, contact) {
  const origin = new Vector3(), other = new Vector3();
  const charge = track.startsWith('hold');
  const beam = track.includes('beam');
  const node = name => model.getObjectByName('locator_'+name);
  const upper = node('jaw_upper'), lower = node('jaw_lower');
  const socket = (contact && (node('hand') || node('hand_primary'))) ||
    node('mouth') || node('special') || node('face') || node('fire') || node('head');
  const tint = palette[type] ?? palette.Normal;
  const batch = particles(pivot,[tint,0xffffff,tint],32);
  const bits = batch.allocate(32);
  return (phase,visible)=>{
    if (!visible) {
      for (const bit of bits) bit.visible=false;
      batch.upload();
      return;
    }
    if (upper && lower && !contact) upper.getWorldPosition(origin).lerp(lower.getWorldPosition(other),.5);
    else if (socket) socket.getWorldPosition(origin);
    if (socket || (upper && lower)) pivot.worldToLocal(origin);
    else origin.set(0,.12,-.32);
    const strength = Math.sin(Math.PI*phase);
    bits.forEach((bit,i)=>{
      bit.visible = visible && strength>.03;
      if (!bit.visible) return;
      const u = (i/32+phase*2)%1, a = i*2.4+phase*5;
      const bolt = type==='Electric' && !charge;
      const r = charge ? .25*(1-u) : contact ? .28*u : beam ? .022 : .125*u;
      const x = bolt ? Math.round(2*Math.sin(18*u+phase*6))*.035 : Math.cos(a)*r;
      const y = type==='Water' ? u*(1-u)*.35 : type==='Fire' ? .12*u*u : 0;
      bit.position.copy(origin);
      bit.position.x += x;
      bit.position.y += Math.sin(a)*r+y;
      bit.position.z -= charge ? .26+.09*Math.cos(a) : contact ? .13 : u*.69*strength;
      const w = (charge ? .029 : beam ? .055 : .026+.042*Math.sin(u*Math.PI))*strength;
      bit.scale.set(w,type==='Grass' ? w*1.7 : w,beam ? w*1.8 : w);
      if (bolt) {
        bit.position.y=origin.y+.08*Math.sin(Math.floor(u*7)*3.8+phase*17);
        bit.scale.z*=1.8;
      } else if (!charge && type==='Psychic') {
        bit.position.x=origin.x+.19*Math.cos(a);
        bit.position.y=origin.y+.19*Math.sin(a);
      } else if (contact) {
        bit.scale.y*=2.6;
        bit.rotation.z=a-Math.PI*.5;
        return;
      } else if (type==='Rock' || type==='Ground') {
        bit.position.y+=.78*u*(1-u);
        bit.scale.multiplyScalar(1.4);
      }
      bit.rotation.z = type==='Ice' ? Math.PI/4 : a;
    });
    batch.upload();
  };
}

export async function viewer(dialog, link, signal) {
  const host = dialog.querySelector('.stage3d');
  const pt = document.documentElement.lang.startsWith('pt');
  const labels = JSON.parse(dialog.dataset.labels);
  const phases = JSON.parse(dialog.dataset.phases);
  const select = dialog.querySelector('select');
  const play = dialog.querySelector('[data-play]');
  const toggle = dialog.querySelector('[data-effects]');
  const motion = matchMedia('(prefers-reduced-motion: reduce)');
  const {scene, model, pivot, clips, renderer, camera, canvas, size, frame} = await miniature(host,link.href,signal);
  if (signal.aborted) return;
  const on = (target,event,fn)=>target.addEventListener(event,fn,{signal});
  const mixer = new AnimationMixer(model);
  const box = new Box3();
  select.replaceChildren();
  for (const clip of clips) {
    select.add(new Option(labels[clip.name]?.[0] || phases[clip.name] || clip.name,clip.name));
    const action = mixer.clipAction(clip).play();
    for (let i=0;i<10;i++) {
      mixer.setTime(clip.duration*i/10);
      box.expandByObject(model);
    }
    action.stop();
  }
  const extent = frame(box,1.69);
  const shape = new CircleGeometry(1,32);
  const colors = Array.from({length:shape.attributes.position.count},(_,i)=>[1,1,1,i?0:.67]).flat();
  shape.setAttribute('color',new Float32BufferAttribute(colors,4));
  const shade = new Mesh(shape,new MeshBasicMaterial({color:0x09212b,transparent:true,vertexColors:true,depthWrite:false}));
  shade.position.y = -extent.y/2;
  shade.scale.set(.75,.6,1);
  shade.rotation.x = -Math.PI/2;
  scene.add(shade);
  const fallback = labels[clips.find(c=>labels[c.name])?.name]?.[1] ||
    Object.keys(affinities).find(k=>affinities[k].split(' ').includes(link.dataset.id));
  const animations = new Map();
  for (const {name} of clips) {
    if (labels[name] || /^(hold|release)/.test(name))
      animations.set(name,effects(pivot, model, labels[name]?.[1] || fallback, name, labels[name]?.[2]));
  }
  const reset = ()=>pivot.rotation.set(0,2.48,0);
  reset();
  let paused = motion.matches, enabled = true, time = 0, previous = 0, duration;
  function draw() {
    mixer.setTime(time);
    for (const [name,animate] of animations) animate(time/duration,enabled && name===select.value);
    renderer.render(scene,camera);
  }
  function tick(now) {
    if (previous) time = (time+Math.min(.1,(now-previous)/1000))%duration;
    previous = now;
    draw();
  }
  function sync() {
    play.textContent = paused ? (pt?'Reproduzir':'Play') : (pt?'Pausar':'Pause');
    previous = 0;
    renderer.setAnimationLoop(paused || document.hidden ? null : tick);
  }
  function change() {
    mixer.stopAllAction();
    const clip = clips.find(c=>c.name===select.value);
    mixer.clipAction(clip).play();
    duration = clip.duration;
    time = paused ? duration*(clip.name==='thunderbolt' ? .65 : .48) : 0;
    toggle.hidden = !animations.has(select.value);
    toggle.ariaPressed = String(enabled);
    toggle.textContent = enabled ? toggle.dataset.on : toggle.dataset.off;
    canvas.dataset.track = select.value;
    draw();
  }
  canvas.tabIndex = 0;
  canvas.role = 'group';
  canvas.ariaLabel = link.dataset.name + (pt?' · Setas para girar':' · Arrow keys to turn');
  select.value = link.dataset.track;
  dialog.querySelectorAll('select,.buttons,small').forEach(el=>el.hidden=false);
  on(select,'change',change);
  on(toggle,'click',()=>{
    enabled = !enabled;
    toggle.ariaPressed = String(enabled);
    toggle.textContent = enabled ? toggle.dataset.on : toggle.dataset.off;
    draw();
  });
  on(play,'click',()=>{paused=!paused;sync()});
  on(dialog.querySelector('[data-reset]'),'click',()=>{reset();draw()});
  on(motion,'change',()=>{if (motion.matches) {paused=true;sync();change()}});
  on(document,'visibilitychange',sync);
  on(canvas,'keydown',e=>{
    if (e.key==='Home') reset();
    else if (e.key==='ArrowLeft' || e.key==='ArrowRight') pivot.rotation.y += e.key==='ArrowLeft'?-.32:.32;
    else if (e.key===' ') play.click();
    else return;
    e.preventDefault();
    draw();
  });
  let x;
  on(canvas,'pointerdown',e=>{if(e.isPrimary){canvas.setPointerCapture(e.pointerId);x=e.clientX}});
  on(canvas,'pointermove',e=>{
    if (!canvas.hasPointerCapture(e.pointerId)) return;
    pivot.rotation.y += (e.clientX-x)*.014;
    x=e.clientX;
    draw();
  });
  const observer = new ResizeObserver(()=>{size();draw()});
  observer.observe(host);
  on(signal,'abort',()=>{observer.disconnect();mixer.stopAllAction();mixer.uncacheRoot(model)});
  size();
  change();
  sync();
}
