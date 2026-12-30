import { surprises } from './surprises.js';
import { camp } from './camp.js';
import { AdditiveBlending, BufferGeometry, Float32BufferAttribute, MathUtils, Points, ShaderMaterial, Vector3 } from 'three';
import { particles } from './particles.js';

// Work in island coordinates so the actors follow the scene when it turns.
export function worldDirector(model, cast, shed, light) {
  const reaction = surprises(model,cast);
  const story = camp(model, cast, light);
  const fire = model.getObjectByName('campfire');
  const pond = new Vector3(2.4, .5, 2);
  const bird = model.getObjectByName('fly_gust');
  const { allocate, upload } = particles(model, [0xb9b4b2], 5);
  const smoke = allocate(5);
  const lights = particles(model, [0xffdc60, 0xfff9ac], 18);
  const flies = lights.allocate(12), sparks = lights.allocate(6);
  // One point sprite per firefly supplies a soft halo around its hard voxel core.
  const halos = new Float32BufferAttribute(new Float32Array(flies.length*3),3);
  const halo = new Points(new BufferGeometry().setAttribute('position',halos),new ShaderMaterial({
    transparent:true,depthWrite:false,blending:AdditiveBlending,
    uniforms:{night:{value:0}},
    vertexShader:`void main(){
      gl_Position=projectionMatrix*modelViewMatrix*vec4(position,1.);
      gl_PointSize=clamp(530./gl_Position.w,8.,32.);
    }`,
    fragmentShader:`uniform float night;
      void main(){
        float radius=length(gl_PointCoord-.5);
        gl_FragColor=vec4(1.,.79,.21,night*.37*pow(max(0.,1.-radius*2.),2.));
      }`,
  }));
  halo.frustumCulled=false;
  model.add(halo);
  let seed = 457;
  const random = () => (seed = (Math.imul(seed, 1664525) + 1013904223) >>> 0) / 4294967296;
  const perch = new Vector3(1.51,3.09,.85);
  let night = 0;
  const beats = ['leaf','fire','skim','perch','rest'];
  let beat = 'leaf', start = 0, next = 6, gaze = 0;
  function cue(kind, time) {
    if (kind==='charmander') {kind='fire'; time-=1.05}
    if (kind==='pidgey') kind='perch';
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
    approach(t, darkness) {
      night = darkness;
      story.restore();
      if (t >= next) {
        cue(beats[(beats.indexOf(beat)+1)%beats.length], t);
      }
      if (beat === 'perch') {
        const u=t-start;
        const land=MathUtils.smoothstep(u,0,1.25)-MathUtils.smoothstep(u,2.65,3.9);
        bird.position.lerp(perch,land);
        bird.rotation.y+=land*Math.atan2(Math.sin(-.8-bird.rotation.y),Math.cos(-.8-bird.rotation.y));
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
      story.pose(name,actor,beat,age,night);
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
      reaction(beat,t-start,t);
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
      halo.material.uniforms.night.value=night;
      halo.visible=night>.01;
      flies.forEach((o,i) => {
        o.visible = true;
        o.position.set(3.2*Math.sin(i*5+t*.24),1.35+.65*Math.sin(t+i),2.6*Math.cos(i*3+t*.27));
        halos.setXYZ(i,o.position.x,o.position.y,o.position.z);
        o.scale.setScalar((.021+.041*night)*(1+.55*Math.sin(i+t*2)));
      });
      upload();
      halos.needsUpdate=true;
      lights.upload();
    },
  };
}
