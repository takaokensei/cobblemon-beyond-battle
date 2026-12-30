import {stageContext} from '../../effects/runtime/context.js';
import { AnimationMixer, Box3, CircleGeometry, Float32BufferAttribute, Mesh, MeshBasicMaterial, Vector3 } from 'three';
import { miniature } from './miniature.js';
import { picker } from './popover.js';
import { observations } from '../data/habits.mjs';
import moves from '../data/moves-index.json';
import { stageEffects } from './move-effects.js';
import { moveAudio } from './move-audio.js';

export async function viewer(dialog, link, signal) {
  const host = dialog.querySelector('.stage3d');
  const pt = document.documentElement.lang.startsWith('pt');
  const labels = JSON.parse(dialog.dataset.labels);
  const phases = JSON.parse(dialog.dataset.phases);
  const note = dialog.querySelector('[data-note]');
  const play = dialog.querySelector('[data-play]');
  const seek = dialog.querySelector('[data-seek]');
  const toggle = dialog.querySelector('[data-effects]');
  const motion = matchMedia('(prefers-reduced-motion: reduce)');
  const {scene, model, pivot, clips, renderer, camera, canvas, size, frame} = await miniature(host,link.href,signal);
  if (signal.aborted) return;
  const on = (target,event,fn)=>target.addEventListener(event,fn,{signal});
  const mixer = new AnimationMixer(model);
  const bounds = new Map();
  for (const clip of clips) {
    const box = new Box3();
    bounds.set(clip.name,box);
    const action = mixer.clipAction(clip).play();
    for (let i=0;i<10;i++) {
      mixer.setTime(clip.duration*i/10);
      box.expandByObject(model);
    }
    action.stop();
  }

  const shape = new CircleGeometry(1,32);
  const colors = Array.from({length:shape.attributes.position.count},(_,i)=>[1,1,1,i?0:.67]).flat();
  shape.setAttribute('color',new Float32BufferAttribute(colors,4));
  const shade = new Mesh(shape,new MeshBasicMaterial({color:0x09212b,transparent:true,vertexColors:true,depthWrite:false}));

  shade.scale.set(.75,.6,1);
  shade.rotation.x = -Math.PI/2;
  pivot.add(shade);
  const world = stageContext(pivot,model,shade,camera);
  const effects = stageEffects(pivot,world,()=>{if(!signal.aborted && paused)draw()},signal);
  let replay;
  if (import.meta.env.DEV && link.dataset.id==='charizard' && new URLSearchParams(location.search).has('trace')) {
    const {capture}=await import('../../effects/runtime/replay.js');
    replay=await capture(pivot,world,()=>{if(!signal.aborted && paused)draw()},signal);
    signal.throwIfAborted();
  }
  const audio = moveAudio(dialog.querySelector('[data-move-sound]'),signal);
  let track, move;
  const reset = ()=>pivot.rotation.set(0,move?.family==='flame'?-1.84:move?.family?2.1:2.48,0);
  reset();
  let paused = motion.matches, enabled = true, time = 0, previous = 0, duration, bodyDuration;
  function draw() {
    world.compose();
    mixer.setTime(Math.min(time,bodyDuration-.00001));
    seek.value=String(time);
    const useTrace=replay && track==='flamethrower';
    const live=effects.draw(track,move,labels[track]?.[1],time,enabled && !useTrace);
    canvas.dataset.particles=live+(replay?.(time,enabled && useTrace,move)||0);
    let loading=false, failed=false;
    pivot.traverseVisible(o=>{
      if(o.material?.uniforms?.ready?.value===false){
        if(o.userData.unavailable)failed=true;
        else loading=true;
      }
    });
    canvas.dataset.textures=failed?'unavailable':loading?'loading':'ready';
    if(move?.family) {
      const label=failed?(pt?'Algumas texturas estão indisponíveis':'Some textures are unavailable')
        :(pt?'Efeitos simplificados':'Simplified effects');
      if(note.textContent!==label)note.textContent=label;
    }
    if (!paused) audio.tick(time);
    renderer.render(scene,camera);
    canvas.dataset.calls=renderer.info.render.calls;
  }
  function tick(now) {
    if (previous) time = (time+Math.min(.1,(now-previous)/1000))%duration;
    previous = now;
    draw();
  }
  function sync() {
    play.dataset.paused=String(paused);
    play.title = play.querySelector('span').textContent = paused ? (pt?'Reproduzir':'Play') : (pt?'Pausar':'Pause');
    previous = 0;
    audio.run(!paused && !document.hidden);
    renderer.setAnimationLoop(paused || document.hidden ? null : tick);
  }
  function change(name) {
    track=name;
    move=moves[name];
    audio.set(move?.sounds);
    mixer.stopAllAction();
    const clip = clips.find(c=>c.name===name);
    const extent = frame(bounds.get(name),1.76);
    world.frame(move,extent);
    previous=0;
    if(!canvas.dataset.track) reset();
    mixer.clipAction(clip).play();
    bodyDuration=clip.duration;
    mixer.setTime(Math.min(move?.release||0,bodyDuration-.00001));
    world.aim(move);
    effects.load(track,move).catch(()=>{if(!signal.aborted && name===track) note.textContent=pt?"Efeito indisponível":"Effect unavailable"});
    duration = move ? Math.max(bodyDuration,move.end+.45,move.family==='flame'?4:0,move.family==='leaves'?2.75:0)+.24 : bodyDuration;
    seek.max=String(duration);
    time = paused ? Math.min(duration*.95,move ? move.hit+(move.family==="leaves"?.15:move.family==="arc"?-.18:move.family==="flame"?.27:move.family==="cut"?.23:.1) : duration*.48) : 0;
    toggle.hidden = !move?.family;
    toggle.ariaPressed = String(enabled);
    toggle.querySelector('span').textContent = enabled ? toggle.dataset.on : toggle.dataset.off;
    canvas.dataset.track = name;
    canvas.dataset.family = move?.family || '';
    const description=observations[link.dataset.id]?.[name]?.[pt?1:0];
    note.classList.toggle('availability',!!move);
    note.hidden=!move && !description;
    note.textContent=description || (move?.family
      ? (pt?'Efeitos simplificados':'Simplified effects')
      : (pt?'Somente a animação corporal. Efeitos indisponíveis.':'Body animation only. Effects unavailable.'));
    draw();
  }
  canvas.tabIndex = 0;
  canvas.role = 'group';
  canvas.ariaLabel = link.dataset.name + (pt?' · Setas para girar':' · Arrow keys to turn');

  dialog.querySelectorAll('.selection,.buttons,small,[data-seek]').forEach(el=>el.hidden=false);

  on(seek,'input',()=>{
    paused=true;
    sync();
    time=seek.valueAsNumber;
    draw();
  });
  on(toggle,'click',()=>{
    enabled = !enabled;
    toggle.ariaPressed = String(enabled);
    toggle.querySelector("span").textContent = enabled ? toggle.dataset.on : toggle.dataset.off;
    draw();
  });
  on(play,'click',()=>{paused=!paused;sync()});
  on(dialog.querySelector('[data-reset]'),'click',()=>{reset();draw()});
  on(motion,'change',()=>{if (motion.matches) {paused=true;sync();draw()}});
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
  picker(dialog,clips,link.dataset.track,labels,phases,pt,signal,change);
  sync();
}
