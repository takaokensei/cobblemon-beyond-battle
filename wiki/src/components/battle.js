import {AnimationClip, Euler, Quaternion, QuaternionKeyframeTrack, VectorKeyframeTrack, Vector3} from 'three';
import {readEntry} from '../../effects/runtime/resource.js';
import index from '../data/battle-index.json' with {type:'json'};
import lean from '../data/anticipation.json' with {type:'json'};

const axis=new Vector3(1,0,0);
function anticipation(model,name,peak){
  const root=model.getObjectByName('root');
  const times=lean.map((_,i)=>i*peak/12);
  const values=lean.flatMap(a=>new Quaternion().setFromAxisAngle(axis,a).multiply(root.quaternion).toArray());
  return new AnimationClip(name,-1,[new QuaternionKeyframeTrack('root.quaternion',times,values)]);
}

// Numeric channels only. Adapt the source in memory, in the same +Y-up
// local basis as build-previews.py. Preserve the existing painted rest pose.
function keys(channel){
  if(typeof channel!=='object'||Array.isArray(channel))return [[0,channel]];
  return Object.entries(channel).map(([t,v])=>[Number(t),v.post??v]).sort(([a],[b])=>a-b);
}
export function adapt(model,name,clip,peak){
  const tracks=[];
  const offset=Math.max(0,peak-clip.animation_length*.45);
  for(const [bone,props] of Object.entries(clip.bones)){
    const node=model.getObjectByName(bone);
    if(!node)throw Error('Missing joint');
    for(const [type,channel] of Object.entries(props)){
      if(!['rotation','position','scale'].includes(type))continue;
      const times=[],values=[];
      for(const [t,v] of keys(channel)){
        const [x,y,z]=(Array.isArray(v)?v:[v,v,v]).map(Number);
        if(![x,y,z,t].every(Number.isFinite))throw Error('Dynamic channel');
        times.push(t+offset);
        if(type==='rotation'){
          const r=new Euler(x*Math.PI/180,z*Math.PI/180,-y*Math.PI/180,'XZY');
          values.push(...node.quaternion.clone().multiply(new Quaternion().setFromEuler(r)).toArray());
        }else if(type==='position')values.push(...node.position.clone().add(new Vector3(x,z,y)).toArray());
        else values.push(x,z,y);
      }
      tracks.push(type==='rotation'?new QuaternionKeyframeTrack(bone+'.quaternion',times,values):
        new VectorKeyframeTrack(bone+'.'+type,times,values));
    }
  }
  const pose=new AnimationClip(name,offset+clip.animation_length,tracks);
  if(!tracks.length||!pose.validate())throw Error('Invalid pose');
  return pose;
}

export async function battlePose(model,link,move,signal){
  const {id,battle,track}=link.dataset;
  const peak=Math.max(.23,move.release);
  if(battle!=='anticipation'){
    try{
      // Never leave the canvas blank for the full archive timeout.
      const bytes=await readEntry(index,id,AbortSignal.any([signal,AbortSignal.timeout(1800)]));
      const clip=JSON.parse(new TextDecoder().decode(bytes)).animations[battle];
      return adapt(model,track,clip,peak);
    }catch{signal.throwIfAborted()}
  }
  const pose=anticipation(model,track,peak);
  pose.generic=true;
  return pose;
}
