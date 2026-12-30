import {readEntry} from '../../effects/runtime/resource.js';
// Resolve only indexed sound events, never the whole JAR. No third-party audio in dist.
let context;

async function load(key,signal) {
  const {default:index}=await import('../data/audio-index.json');
  const bytes=await readEntry(index,key,signal);
  return context.decodeAudioData(bytes);
}

export function moveAudio(button, signal) {
  const pt=document.documentElement.lang.startsWith('pt');
  const active=new Set(),buffers=new Map();
  let skip=false,enabled=false, events=[], previous=-1, running=false, epoch=0, last=-Infinity, failed=false;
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
    const token=epoch;
    for(const [,key] of events){
      if(buffers.has(key)) continue;
      const promise=load(key,signal);
      buffers.set(key,promise);
      promise.catch(()=>{buffers.delete(key);if(token===epoch) mute(true)});
    }
  }
  function play(event, time){
    const [at,key,volume,pitch]=event;
    const token=epoch;
    const began=performance.now();
    buffers.get(key)?.then(buffer=>{
      if(token!==epoch || !running || !enabled || document.hidden || active.size>=3) return;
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
    if(enabled) return mute();
    try{
      context??=new AudioContext();
      context.resume().catch(()=>mute(true));
      failed=false;
      enabled=true;
      previous=-1;
      skip=false;
      last=-Infinity;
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
      skip=false;
      last=-Infinity;
      events=cues||[];
      // Retain only a small per-viewer working set across track changes.
      for(const key of buffers.keys()){
        if(buffers.size<=8)break;
        if(!events.some(e=>e[1]===key))buffers.delete(key);
      }
      button.hidden=!events.length;
      if(enabled) prepare();
      label();
    },
    run(value){
      running=value;
      if(!value) {stop();previous=-1}
    },
    tick(time){
      if(!running || !enabled || document.hidden) return;
      if(time<previous){
        stop();
        skip=performance.now()-last<5200;
        previous=-1;
      }
      if(skip){previous=time;return}
      for(const event of events) if(previous<event[0] && time>=event[0]){
        play(event,time);
        last=performance.now();
      }
      previous=time;
    }
  };
}
