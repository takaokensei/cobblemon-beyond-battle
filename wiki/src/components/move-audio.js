import {readEntry} from '../../effects/runtime/resource.js';
// Resolve only indexed sound events, never the whole JAR. No third-party audio in dist.
let context;
const preference='wiki.moveMuted';
function muted(){
  try{return localStorage.getItem(preference)==='true'}catch{return false}
}

// Called synchronously by the open gesture, before the renderer and assets load.
export function unlockMoveAudio(){
  if(muted()) return;
  try{
    context??=new AudioContext();
    context.resume().catch(()=>{});
  }catch{/* The viewer and its retry button still work without audio. */}
}

export function moveCues(move){
  // Actor clips can contain a wind-up. Anchor the first target cue to visual
  // contact and retain the relative timing of any secondary impacts.
  const cues=move?.sounds || [];
  const contact=cues.find(([,key])=>key.endsWith('.target'));
  return cues.map(([at,key,...args])=>[
    key.endsWith('.target') ? move.hit+(at-contact[0]) : at,key,...args
  ]).sort((a,b)=>a[0]-b[0]);
}

// A few drain and multi-hit sounds finish after the last visible effect.
export function previewDuration(move,bodyDuration,cues){
  if(!move) return bodyDuration;
  return Math.max(bodyDuration,move.end+.45,move.family==='flame'?4:0,
    move.family==='leaves'?2.75:0,(cues.at(-1)?.[0]??0)+.3)+.24;
}

async function load(key,signal) {
  const {default:index}=await import('../data/audio-index.json');
  const bytes=await readEntry(index,key,signal);
  return context.decodeAudioData(bytes);
}

export function moveAudio(button, signal, decode=load) {
  const pt=document.documentElement.lang.startsWith('pt');
  const active=new Set(),buffers=new Map();
  let enabled=!muted() && context?.state==='running', events=[], previous=-1, running=false, epoch=0, failed=!muted() && !enabled;
  function stop(){
    epoch++;
    for(const source of active) source.stop();
    active.clear();
  }
  function label(){
    button.ariaPressed=String(enabled);
    button.title=button.ariaLabel=failed?(pt?'Som indisponível. Tentar de novo':'Sound unavailable. Retry'):
      enabled?(pt?'Silenciar sons dos golpes':'Mute move sounds'):(pt?'Ativar sons dos golpes':'Enable move sounds');
  }
  function mute(error=false){
    enabled=false;
    failed=error;
    stop();
    label();
  }
  function prepare(){
    for(const [,key] of events){
      if(buffers.has(key)) continue;
      const promise=decode(key,signal);
      buffers.set(key,promise);
      promise.catch(()=>{buffers.delete(key);if(!signal.aborted && enabled && events.some(e=>e[1]===key)) mute(true)});
    }
  }
  function play(event, time){
    const [at,key,volume,pitch]=event;
    const token=epoch;
    const began=performance.now();
    buffers.get(key)?.then(buffer=>{
      if(token!==epoch || !running || !enabled || document.hidden) return;
      const offset=(time-at+(performance.now()-began)/1000)*pitch;
      if(offset>=buffer.duration) return;
      const source=context.createBufferSource(), gain=context.createGain(), now=context.currentTime;
      source.buffer=buffer;
      source.playbackRate.value=pitch;
      source.connect(gain).connect(context.destination);
      gain.gain.setValueAtTime(0,now);
      gain.gain.linearRampToValueAtTime(.45*volume,now+.012);
      const end=now+(buffer.duration-offset)/pitch;
      gain.gain.setTargetAtTime(0,Math.max(now+.012,end-.06),.014);
      source.onended=()=>{source.disconnect();gain.disconnect();active.delete(source)};
      source.start(now,Math.max(0,offset));
      active.add(source);
    }).catch(()=>{if(token===epoch) mute(true)});
  }
  button.addEventListener('click',()=>{
    try{localStorage.setItem(preference,String(enabled))}catch{}
    if(enabled) return mute();
    try{
      context??=new AudioContext();
      context.resume().catch(()=>mute(true));
      failed=false;
      enabled=true;
      previous=-1;
      label();
      prepare();
    }catch{mute(true)}
  },{signal});
  document.addEventListener('visibilitychange',()=>{
    if(document.hidden){stop();context?.suspend().catch(()=>{})}
    else if(enabled) context?.resume().catch(()=>mute(true));
  },{signal});
  window.addEventListener('pagehide',()=>mute(),{signal});
  signal.addEventListener('abort',()=>mute());
  return {
    set(cues){
      stop();
      previous=-1;
      events=cues||[];
      // Retain only a small per-viewer working set across track changes.
      for(const key of buffers.keys()){
        if(buffers.size<=8)break;
        if(!events.some(e=>e[1]===key))buffers.delete(key);
      }
      button.hidden=!events.length;
      if(enabled && running) prepare();
      label();
    },
    run(value){
      running=value;
      if(!value) {stop();previous=-1}
      else if(enabled) prepare();
    },
    tick(time){
      if(!running || !enabled || document.hidden) return;
      if(time<previous){
        stop();
        previous=-1;
      }
      for(const event of events) if(previous<event[0] && time>=event[0]){
        play(event,time);
      }
      previous=time;
    }
  };
}
