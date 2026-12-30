import { MathUtils, PointLight, Vector3 } from 'three';
import { particles } from './particles.js';
import { waterY } from './pond.js';

const ease = MathUtils.smoothstep;

// The camp and the animation mixer share island time, including pause and drag.
export function camp(model, cast, light) {
  const fire = model.getObjectByName('campfire');
  const flames = model.children.filter(o => /^flame_\d+$/.test(o.name));
  const ember = cast.get('charmander');
  const jaw = ember?.getObjectByName('jaw');
  const upper = ember?.getObjectByName('locator_jaw_upper');
  const lower = ember?.getObjectByName('locator_jaw_lower');
  const leaf = model.getObjectByName('amber-leaf');
  const wake = model.getObjectByName('wake-0')?.clone();
  if (wake) {
    wake.material = wake.material.clone();
    wake.name = 'startle';
    model.add(wake);
  }
  const glow = new PointLight(0xffab52, 0, 2);
  model.add(glow);
  const jet = particles(model, [0xfffac3, 0xffcd39, 0xff8423, 0xff5922], 14);
  const stream = jet.allocate(14);
  stream[0].name = "camp-jet";
  const reflections = particles(model, [0xffc471, 0xa9efff], 8);
  const streaks = reflections.allocate(8);
  const origin = new Vector3(), end = fire.position.clone(), bottom = new Vector3();
  end.y += .43;
  const wings = ['left','right'].map(side=>cast.get('pidgey')?.getObjectByName('wing_open_'+side)).filter(Boolean);
  const rest = new Map();
  const poses = new WeakMap();
  function bend(node, angle) {
    if (!node || !angle) return;
    if (!poses.has(node)) poses.set(node, node.quaternion.clone());
    rest.set(node, poses.get(node).copy(node.quaternion));
    node.rotateX(angle);
  }
  return {
    restore() {
      for (const wing of wings) wing.scale.x=1;
      for (const [node, rotation] of rest) node.quaternion.copy(rotation);
      rest.clear();
    },
    pose(name, actor, beat, age, night) {
      if (beat==='rest' && name!=='pidgey') {
        const nod = night*(ease(age,0,1.5)-ease(age,3.35,4.6));
        bend(actor.getObjectByName('head'),(.45+.06*Math.sin(age*3))*nod);
        bend(actor.getObjectByName('torso'),.1*nod);
      }
      if (beat==='perch' && name==='pidgey') {
        const fold=ease(age,.9,1.3)-ease(age,2.5,2.92);
        actor.rotation.z*=1-fold;
        for (const wing of wings) wing.scale.x=1-.76*fold;
      }
      if (beat === 'leaf' && name === 'bulbasaur' && leaf?.visible) {
        const follow = ease(age, 1, 1.7) * (1 - ease(age, 3, 4));
        actor.rotation.y -= .56 * follow;
        bend(actor.getObjectByName('head'), follow * MathUtils.clamp((1-leaf.position.y)*.3,-.45,.3));
      }
      if (beat !== 'fire') return;
      if (name === 'charmander') {
        const lean = ease(age, 1, 1.62) - ease(age, 2.5, 3.2);
        bend(actor.getObjectByName('head'), .36*lean);
        bend(jaw, .65*(ease(age, 1.35, 1.65)-ease(age, 2.34, 2.6)));
        bend(actor.getObjectByName('torso'), .09*lean);
      }
      if (name === 'squirtle') {
        const hop = Math.sin(Math.PI * MathUtils.clamp((age-2.18)/.64, 0, 1));
        actor.position.y += .39*hop;
        actor.position.x += .21*hop;
        bend(actor.getObjectByName('head'), -.32*hop);
      }
    },
    draw(t, age) {
      const dim = ease(age,0,1.5)-ease(age,1.85,2.12);
      const burst = ease(age,1.85,2.15)-ease(age,2.4,4.2);
      const strength = 1 - .64*dim + .88*burst;
      for (const flame of flames) flame.scale.y *= strength;
      if (light) light.intensity *= strength;
      glow.intensity = 0;
      if (wake) {
        const u = (age-2.82)/.92;
        wake.visible = u >= 0 && u < 1;
        if (wake.visible) {
          wake.position.set(3.12,waterY(t)+.022,1.57);
          wake.material.opacity = .88*(1-u);
          wake.scale.setScalar(.28+.29*u);
        }
      }
      const active = upper && lower && age > 1.6 && age < 2.6;
      if (active) {
        upper.getWorldPosition(origin);
        model.worldToLocal(origin.lerp(lower.getWorldPosition(bottom), .5));
        glow.position.copy(origin);
        glow.intensity = 1.35*(ease(age,1.6,1.73)-ease(age,2.24,2.55));
      }
      stream.forEach((part,i) => {
        const u = i / stream.length;
        part.visible = active && age >= 1.6 + .28*u && age < 2.3 + .28*u;
        if (!part.visible) return;
        part.position.lerpVectors(origin,end,u);
        part.position.y += Math.sin(Math.PI*u)*(.11+.05*Math.sin(15*t-i));
        part.scale.setScalar(.115+.14*u+.025*Math.sin(t*22-i));
        part.rotation.y = i + t*3;
      });
      jet.upload();
      // Keep the broken reflection within the pond's stepped shoreline.
      streaks.forEach((part, i) => {
        const warm = i < 4;
        const phase = 2.8*t + i*4;
        const x = (warm ? 1.91 : 2.72) + .12*Math.sin(phase);
        const z = (warm ? 1.88 : .71) + (i%4)*.15;
        part.position.set(x,waterY(t)+.009,z);
        part.scale.set((warm ? .17*strength : .18)*(.95+.52*Math.cos(phase)),.008,.044);
      });
      reflections.upload();
    },
  };
}
