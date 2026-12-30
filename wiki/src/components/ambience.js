// Noise only. Create the audio graph in the enabling gesture and tear it down
// when the visitor leaves. No requests, microphone, or persisted permission.
export function ambience(button, signal) {
  if (!window.AudioContext) {button.hidden=true;return}
  let context;
  function stop() {
    context?.close();
    context=undefined;
    button.ariaPressed='false';
  }
  button.addEventListener('click',async()=>{
    if (context) return stop();
    try {
      const audio = context = new AudioContext();
      const length = audio.sampleRate*9;

      for (let c=0;c<2;c++) {
        const mono=audio.createBuffer(1,length,audio.sampleRate);
        const samples=mono.getChannelData(0);
        let pop=0;
        for (let i=0;i<length;i++) {
          if (c && Math.random()<3/audio.sampleRate) pop=.08*Math.random();
          const wind=.075+.028*Math.sin(i/length*4*Math.PI);
          samples[i]=(2*Math.random()-1)*(c ? pop+.0025 : wind);
          pop*=.997;
        }

        const source=audio.createBufferSource();
        const filter=audio.createBiquadFilter();
        filter.type=c?'bandpass':'lowpass';
        filter.frequency.value=c?2400:430;
        filter.Q.value=.7;
        source.buffer=mono;
        source.loop=true;
        source.connect(filter).connect(audio.destination);
        source.start();
      }
      await audio.resume();
      if (context===audio) button.ariaPressed='true';
    } catch { stop();button.disabled=true }
  },{signal});
  document.addEventListener('visibilitychange',()=>{
    if (document.hidden) context?.suspend();
    else context?.resume();
  },{signal});
  window.addEventListener('pagehide',stop,{signal});
  signal.addEventListener('abort',stop,{once:true});
}
