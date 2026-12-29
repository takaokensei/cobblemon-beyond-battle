import {
  BoxGeometry,
  Euler,
  Group,
  Object3D,
  MathUtils,
  Mesh,
  MeshBasicMaterial,
  Quaternion,
  RingGeometry,
  Vector3,
} from 'three';

const { clamp, smoothstep } = MathUtils;
export const waterY = (time) => -0.18 + 0.035 * Math.sin(time * 1.5);
// Same unit cells as build.home(), with Blender Y reversed for glTF.
export function inside(x, z) {
  const row = Math.round(z),
    col = Math.round(x);
  return (
    (row === 1 && col >= 2 && col <= 3) || (row === 2 && col >= 2 && col <= 4) || (row === 3 && col === 2)
  );
}

const wind = new Vector3(0.36, 0, 1).normalize();
const release = 1.35;
function gust(t, delay) {
  return Math.sin(Math.PI * clamp((t - 0.75 - delay) / 0.72, 0, 1)) ** 2;
}

// Tabulate the first crossing once. Rendering can then seek, pause or skip
// frames without changing where the rings start.
export function flight(start, origin, offset) {
  const path = (t, out) => {
    const u = Math.max(0, (t - release) / 1.32);
    const drift = (1 - Math.exp(-1.5 * u)) / (1 - Math.exp(-1.5));
    out.set(
      origin.x + (2.15 + offset - origin.x) * drift + 0.36 * Math.sin(6.28 * u),
      origin.y - (origin.y + 0.18) * (0.24 * u + 0.76 * u * u) + 0.08 * Math.sin(12 * u),
      origin.z + (2.09 - origin.z) * drift + 0.16 * Math.sin(6 * u),
    );
    return out;
  };
  const at = new Vector3();
  let previous = origin.y - waterY(start + release) - 0.04;
  for (let i = 1; i <= 200; i++) {
    const t = release + i / 120;
    const distance = path(t, at).y - waterY(start + t) - 0.04;
    if (previous > 0 && distance <= 0) {
      const contact = t + distance / (previous - distance) / 120;
      path(contact, at);
      at.y = waterY(start + contact);
      if (inside(at.x, at.z)) return { path, at, contact };
      break;
    }
    previous = distance;
  }
  throw Error('Leaf missed the pond');
}

export function pond(model, partner) {
  const branch = model.getObjectByName('sway_bough');
  // Put gusts on parents so Blender retains the crowns' idle rotations.
  const crowns = model.children
    .filter((o) => o.name.startsWith('sway_leaves'))
    .map((mesh) => {
      const pivot = new Object3D();
      pivot.position.copy(mesh.position);
      model.add(pivot);
      pivot.add(mesh);
      mesh.position.setScalar(0);
      return pivot;
    })
    .concat(branch);
  const anchor = new Group();
  anchor.name = 'leaf-stem';
  branch.add(anchor);
  anchor.position.set(-0.49, -0.27, 1.63);
  const leaf = new Object3D();
  leaf.name = 'amber-leaf';
  model.add(leaf);
  const box = new BoxGeometry();
  for (const [x, width, depth, color] of [
    [0, 0.49, 0.23, 0xf47715],
    [0, 0.31, 0.38, 0xffad16],
    [0.23, 0.17, 0.055, 0xffdf70],
  ]) {
    const blade = new Mesh(box, new MeshBasicMaterial({ color, toneMapped: false }));
    blade.position.x = x;
    blade.scale.set(width, 0.045, depth);
    leaf.add(blade);
  }
  const rings = [0, 1].map((i) => {
    const mesh = new Mesh(
      new RingGeometry(0.83, 1, 20),
      new MeshBasicMaterial({ color: 0xd3ffff, transparent: true, depthWrite: false }),
    );
    mesh.name = 'wake-' + i;
    model.add(mesh);
    mesh.rotation.x = -Math.PI / 2;
    return mesh;
  });
  const head = partner.getObjectByName('head'),
    torso = partner.getObjectByName('torso');
  const target = new Vector3(),
    aim = new Quaternion(),
    angles = new Euler();
  const baseHead = new Quaternion(),
    baseTorso = new Quaternion();
  let applied = false;
  let seed = 37,
    start,
    next,
    fall;
  const random = () => (seed = (Math.imul(seed, 1664525) + 1013904223) >>> 0) / 4294967296;
  function sway(t) {
    for (const crown of crowns) {
      const phase = 0.045 * (crown.position.dot(wind) + 4);
      const force = gust(t, phase) * (crown === branch ? 0.24 : 0.11);
      crown.rotation.set(force * wind.z, 0, -force * wind.x);
    }
  }
  function begin(time, shed) {
    start = time;
    next = start + 20 + random() * 13;
    sway(release);
    const origin = anchor.position.clone().applyQuaternion(branch.quaternion).add(branch.position);
    fall = shed && flight(start, origin, (random() - 0.5) * 0.12);
  }
  begin(0, true);
  function draw(time) {
    if (time >= next) begin(next, random() > 0.35);
    const t = time - start;
    sway(t);
    const age = fall ? t - fall.contact : -1;
    leaf.visible = !!fall && age < 3.2;
    for (const [i, ring] of rings.entries()) {
      const u = (age - i * 0.23) / (1.35 - i * 0.45);
      ring.visible = u >= 0 && u < 1;
      if (!ring.visible) continue;
      ring.position.copy(fall.at).y = waterY(time) + 0.014;
      ring.material.opacity = (0.95 - i * 0.28) * (1 - u * u);
      ring.scale.setScalar(0.08 + (0.49 - i * 0.11) * Math.sqrt(u));
    }
    if (!leaf.visible) return;
    const roll = smoothstep(t, release, fall.contact);
    if (t < release)
      leaf.position.copy(anchor.position).applyQuaternion(branch.quaternion).add(branch.position);
    else if (age < 0) fall.path(t, leaf.position);
    else {
      leaf.position.copy(fall.at).lerp(target.set(2.21, 0, 3.31), smoothstep(age, 0.36, 3.2));
      leaf.position.y = waterY(time) + 0.04 - 0.48 * smoothstep(age, 2.6, 3.2);
    }
    // Fold into the reeds below the front edge of the last water cell.
    leaf.scale.setScalar(1 - 0.78 * smoothstep(age, 2.36, 3.12));
    leaf.rotation.set(
      0.55 * (1 - roll) + 0.22 * Math.sin(12 * t) * Math.exp(-2 * Math.max(0, age)),
      0.55 + roll * 2,
      Math.PI * 2 * roll + 0.28 * Math.sin(t * 9) * (1 - roll),
    );
    const attention = smoothstep(t, 1.79, 2.24) * (1 - smoothstep(age, 1.3, 2.36));
    if (!attention) return;
    baseHead.copy(head.quaternion);
    baseTorso.copy(torso.quaternion);
    torso.rotateX(0.13 * smoothstep(age, 0, 0.54) * (1 - smoothstep(age, 0.8, 1.75)));
    head.parent.worldToLocal(model.localToWorld(target.copy(leaf.position))).sub(head.position);
    // In the source rig forward is -Y and up is +Z.
    angles.set(
      clamp(-Math.atan2(target.z, Math.hypot(target.x, target.y)), -0.38, 0.62),
      0,
      clamp(Math.atan2(target.x, -target.y), -0.72, 0.72),
      'ZXY',
    );
    head.quaternion.slerp(aim.setFromEuler(angles), attention);
    applied = true;
  }
  draw.restore = () => {
    if (!applied) return;
    head.quaternion.copy(baseHead);
    torso.quaternion.copy(baseTorso);
    applied = false;
  };
  draw.trigger = (time) => {
    if (time - start >= (fall ? 6 : 1.8)) begin(time, true);
  };
  return draw;
}
