import { camp } from './camp.js';
import { MathUtils, Vector3 } from 'three';
import { particles } from './particles.js';

// Work in island coordinates so the actors follow the scene when it turns.
export function worldDirector(model, cast, shed, light) {
  const story = camp(model, cast, light);
  const fire = model.getObjectByName('campfire');
  const pond = new Vector3(2.4, .5, 2);
  const bird = model.getObjectByName('fly_gust');
  const { allocate, upload } = particles(model, [0xb9b4b2], 5);
  const smoke = allocate(5);
  const lights = particles(model, [0xffdc60, 0xfff9ac], 18);
  const flies = lights.allocate(12), sparks = lights.allocate(6);
  let seed = 457;
  const random = () => (seed = (Math.imul(seed, 1664525) + 1013904223) >>> 0) / 4294967296;
  const beats = ['leaf','fire','skim'];
  let beat = 'leaf', start = 0, next = 6, gaze = 0;
  function cue(kind, time) {
    beat = kind;
    start = time;
    next = time + (kind === 'leaf' ? 6 : 5) + random()*2;
    if (kind === 'leaf') shed?.(time);
  }
  const targets = new Map();
  model.traverse(o => {
    if (/^(trunk|sway_leaves|sway_bough)/.test(o.name)) targets.set(o, 'leaf');
    if (/^(ripple_pond|reeds)/.test(o.name)) targets.set(o, 'skim');
    if (/^(campfire|flame_[0-9])/.test(o.name)) targets.set(o, 'fire');
  });
  for (const [name, actor] of cast) targets.set(actor, name);
  const roots = [...targets.keys()];
  const fine = matchMedia('(pointer:fine)');
  return {
    cue,
    pick(ray, x) {
      if (fine.matches) gaze = x * .105;
      let node = ray.intersectObjects(roots)[0]?.object;
      while (node && !targets.has(node)) node = node.parent;
      return targets.get(node);
    },
    approach(t) {
      story.restore();
      if (t >= next) {
        cue(beats[(beats.indexOf(beat)+1)%beats.length], t);
      }
      if (beat === 'skim') {
        const u = MathUtils.clamp((t-start)/4,0,1);
        pond.x = 1.7 + u*1.7;
        bird.position.lerp(pond, Math.sin(Math.PI*u)**2);
        bird.rotation.z += .38*Math.sin(2*Math.PI*u);
      }
    },
    pose(name, actor, t) {
      const age = t-start;
      const pulse = Math.sin(Math.PI*Math.min(1, age/4))**2;
      story.pose(name,actor,beat,age);
      const watch = (beat==='leaf' && name==='charmander') ||
        (beat==='skim' && ['bulbasaur','squirtle'].includes(name)) ||
        (beat==='fire' && ['charmander','bulbasaur'].includes(name));
      if (watch) {
        const target = beat==='fire' ? fire.position : pond;
        const angle = Math.atan2(actor.position.z-target.z,target.x-actor.position.x)-Math.PI/2-actor.rotation.y;
        actor.rotation.y += pulse*MathUtils.clamp(Math.atan2(Math.sin(angle),Math.cos(angle)),-.85,.85);
      }
      if (name===beat) actor.position.y += .38*Math.sin(Math.PI*Math.min(1,age/.65));
      if (name!=='pidgey') actor.rotation.y += gaze*(1-pulse);
    },
    draw(t, night) {
      const age = beat === 'fire' ? t-start : -1;
      story.draw(t,age);
      smoke.forEach((o,i) => {
        const u = (t*.39+i/5)%1;
        o.position.copy(fire.position);
        o.position.y += .8 + 1.65*u;
        o.position.x += u*(.38+.18*Math.sin(t*2+i));
        o.scale.setScalar(.14*Math.sin(Math.PI*u));
        o.rotation.y = t+i;
      });
      sparks.forEach((o,i) => {
        const u = MathUtils.clamp((age-1.88-i*.12)/1.4,0,1);
        o.visible = beat==='fire' && u>0 && u<1;
        o.position.copy(fire.position);
        o.position.y += .65+1.75*u;
        o.position.x += u*Math.cos(i*4)*.6;
        o.scale.setScalar(.09*(1-u));
      });
      flies.forEach((o,i) => {
        o.visible = night>.05;
        o.position.set(3.2*Math.sin(i*5+t*.24),1.35+.65*Math.sin(t+i),2.6*Math.cos(i*3+t*.27));
        o.scale.setScalar(night*(.055+.035*Math.sin(i+t*2)));
      });
      upload();
      lights.upload();
    },
  };
}
