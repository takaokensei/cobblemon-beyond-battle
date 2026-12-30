// Exercise the production cue scheduler independently of autoplay, decoding and GPU speed.
import assert from 'node:assert/strict';
import moves from '../src/data/moves-index.json' with {type:'json'};
import {moveAudio,moveCues,previewDuration,unlockMoveAudio} from '../src/components/move-audio.js';

globalThis.document=Object.assign(new EventTarget(),{documentElement:{lang:'en'}});
globalThis.window=new EventTarget();
const starts=[], playing=new Set();
globalThis.AudioContext=class {
  state='running';
  currentTime=0;
  async resume(){}
  createGain(){return {connect(){},gain:{setValueAtTime(){},linearRampToValueAtTime(){},setTargetAtTime(){}}}}
  createBufferSource(){
    return {
      playbackRate:{}, connect(node){return node},
      start(){starts.push(this.buffer.key);playing.add(this)},
      stop(){playing.delete(this)}
    };
  }
};
unlockMoveAudio();
const controller=new AbortController();
const audio=moveAudio(new EventTarget(),controller.signal,async key=>({duration:10,key}));
let audible=0;
audio.run(true);
for(const [name,move] of Object.entries(moves)){
  const cues=moveCues(move);
  const duration=previewDuration(move,0,cues);
  const impact=cues.find(([,key])=>key.endsWith('.target'));
  if(impact) assert.equal(impact[0],move.hit,name);
  if(cues.length)audible++;
  audio.set(cues);
  for(let loop=0;loop<5;loop++){
    starts.length=0;
    for(let frame=0;frame/30<duration;frame++){
      audio.tick(frame/30);
      audio.tick(frame/30);
      await Promise.resolve();
    }
    assert.deepEqual(starts,cues.map(e=>e[1]),name+' loop '+loop);
    assert.equal(playing.size,cues.length,name);
  }
}
controller.abort();
assert.equal(playing.size,0);
console.log(Object.keys(moves).length,'timelines,',audible,'with audio, five loops each');
