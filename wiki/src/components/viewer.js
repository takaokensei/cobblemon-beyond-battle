import {batchRig} from './rig-batch.js';
import {study} from '../../effects/renderers/study.js';
import {stageContext} from '../../effects/runtime/context.js';
import { AnimationMixer, Box3, CircleGeometry, Float32BufferAttribute, Mesh, MeshBasicMaterial, Vector3 } from 'three';
import { miniature } from './miniature.js';
import { picker } from './popover.js';
import { observations } from '../data/habits.mjs';
import castBounds from '../data/cast-bounds.json';
import moves from '../data/moves-index.json';
import { stageEffects } from './move-effects.js';
import { moveAudio, moveCues, previewDuration } from './move-audio.js';

export async function viewer(dialog, link, signal) {
  const host = dialog.querySelector('.stage3d');
  const pt = document.documentElement.lang.startsWith('pt');
  const labels = JSON.parse(dialog.dataset.labels);
  const phases = JSON.parse(dialog.dataset.phases);
  const standalone = link.dataset.preview==='study';
  const related = dialog.querySelector('[data-related]');
  const fromMoves = link.dataset.related?.includes('#species-');
  const note = dialog.querySelector('[data-note]');
  const play = dialog.querySelector('[data-play]');
  const seek = dialog.querySelector('[data-seek]');
  const toggle = dialog.querySelector('[data-effects]');
  const motion = matchMedia('(prefers-reduced-motion: reduce)');
  const {scene, model, pivot, clips, renderer, camera, canvas, size, frame} = await miniature(host,standalone ? null : link.href,signal);
  if (signal.aborted) return;
  let pose;
  // The fitted bite serves several moves. Show it under the one that was chosen, and nowhere else.
  const at=clips.findIndex(c=>c.name==='shared_bite');
  const bite=at<0 ? null : clips.splice(at,1)[0];
  if(link.dataset.shared && bite){
    bite.name=link.dataset.track;
    clips.unshift(bite);
  }
  if(link.dataset.battle){
    const {battlePose}=await import('./battle.js');
    signal.throwIfAborted();
    pose=await battlePose(model,link,moves[link.dataset.track],signal);
    signal.throwIfAborted();
    clips.unshift(pose);
  }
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

  if(!standalone) batchRig(scene,model,signal);
  const shape = new CircleGeometry(1,32);
  const colors = Array.from({length:shape.attributes.position.count},(_,i)=>[1,1,1,i?0:.67]).flat();
  shape.setAttribute('color',new Float32BufferAttribute(colors,4));
  const shade = new Mesh(shape,new MeshBasicMaterial({color:0x09212b,transparent:true,vertexColors:true,depthWrite:false}));

  shade.scale.set(.75,.6,1);
  shade.rotation.x = -Math.PI/2;
  pivot.add(shade);
  const world = stageContext(pivot,model,shade,camera);
  const marks = standalone || moves[pose?.name]?.recoil ? study(pivot,world,standalone) : null;
  shade.visible = !standalone;
  const effects = stageEffects(pivot,world,()=>{if(!signal.aborted && paused)draw()},signal,link.dataset.track==='solarbeam');
  let replay;
  if (import.meta.env.DEV && link.dataset.id==='charizard' && new URLSearchParams(location.search).has('trace')) {
    const {capture}=await import('../../effects/runtime/replay.js');
    replay=await capture(pivot,world,()=>{if(!signal.aborted && paused)draw()},signal);
    signal.throwIfAborted();
  }
  const audio = moveAudio(dialog.querySelector('[data-move-sound]'),signal);
  let track, move, source, wait=0;
  const reset = ()=>pivot.rotation.set(0,standalone ? 1.75 : move?.family==='flame'?-1.84:move?.family?2.1:2.48,0);
  reset();
  let paused = motion.matches, enabled = true, time = 0, previous = 0, duration, bodyDuration;
  function draw() {
    // Reserve a few pixels for particle fringes on short phone canvases.
    // Precomputed actor envelopes already include a safety margin.
    const compact=move && Math.min(canvas.width,canvas.height)<320;
    const margin=track==='waterfall' ? .86 : .94;
    world.compose(compact ? margin : 1);
    marks?.(move,time,enabled);
    if(!standalone) mixer.setTime(Math.min(time,bodyDuration-.00001));
    seek.value=String(time);
    seek.style.setProperty('--progress', (100*time/duration).toFixed(2)+'%');
    const useTrace=replay && track==='flamethrower';
    const live=effects.draw(track,source,labels[track]?.[1],time-wait,enabled && !useTrace);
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
      note.hidden=!enabled;
      const label=failed?(pt?'Algumas texturas estão indisponíveis':'Some textures are unavailable')
        :standalone ? (pt?'Prévia do efeito · Sem animação corporal':'Effect study · No body animation')
        :pose?.generic && track===pose.name ? (pt?'Pose genérica':'Generic battle pose')
        :pose && track===pose.name ? (pt?'Pose de batalha do Cobblemon':'Cobblemon battle pose')
        :(pt?'Efeito adaptado para a web':'Web adaptation of the move');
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
    source=move=moves[name];
    // A species with its own motion hits later. Its whole effect moves with the hit.
    const hit=move?.own?.[link.dataset.id];
    wait=hit ? hit-move.hit : 0;
    if(wait)move={...move,release:move.release+wait,hit,end:move.end+wait,
      still:move.still==null ? undefined : move.still+wait,
      sounds:move.sounds.map(([at,...cue])=>[at+wait,...cue])};
    if(pose && name===pose.name)source=move={...move,effectOnly:false};
    canvas.dataset.animation=pose && name===pose.name ? (pose.generic?'generic':'battle') : standalone?'study':'dedicated';
    if(!fromMoves){
      related.hidden=standalone || !!link.dataset.shared || !labels[name];
      if(!related.hidden){
        related.href='../moves/#move-'+name;
        related.textContent=(pt?'Ver golpe · ':'View move · ')+labels[name][0];
      }
    }
    const cues=moveCues(move);
    audio.set(cues);
    mixer.stopAllAction();
    const clip = clips.find(c=>c.name===name);
    const extent = standalone ? {x:1,y:1,z:1} : frame(bounds.get(name),move?.family?1.96:1.8);
    world.frame(move,extent,standalone ? null : castBounds[name+'/'+link.dataset.id]);
    previous=0;
    if(!canvas.dataset.track) reset();
    bodyDuration=clip?.duration || 0;
    if(clip){
      mixer.clipAction(clip).play();
      mixer.setTime(Math.min(move?.release||0,bodyDuration-.00001));
    }
    world.aim(move);
    effects.load(track,move).catch(()=>{if(!signal.aborted && name===track) note.textContent=pt?"Efeito indisponível":"Effect unavailable"});
    duration = previewDuration(move,bodyDuration,cues);
    seek.max=String(duration);
    for(const key of ['release','hit'])seek.style.setProperty('--'+key,move?100*move[key]/duration+'%':'-10%');
    time = paused ? Math.min(duration*.95,move ? move.hit+(move.family==="leaves"?.15:move.family==="arc"?-.18:move.family==="flame"?.27:move.family==="cut"?.23:.1) : duration*.48) : 0;
    if(paused && move?.still!=null) time=move.still;
    toggle.hidden = standalone || !move?.family;
    toggle.ariaPressed = String(enabled);
    toggle.querySelector('span').textContent = enabled ? toggle.dataset.on : toggle.dataset.off;
    canvas.dataset.track = name;
    canvas.dataset.family = move?.family || '';
    const description=observations[link.dataset.id]?.[name]?.[pt?1:0];
    note.classList.toggle('availability',!!move);
    note.hidden=!move && !description;
    note.textContent=description || '';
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
  // A listener bound to its own signal is removed before abort dispatch.
  signal.addEventListener('abort',()=>{observer.disconnect();mixer.stopAllAction();mixer.uncacheRoot(model)},{once:true});
  size();
  if(standalone){
    dialog.querySelector('.selection').hidden=true;
    change(link.dataset.track);
  } else picker(dialog,clips,link.dataset.track,labels,phases,pt,signal,change);
  sync();
}
