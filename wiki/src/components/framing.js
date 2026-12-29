import { Box3, Vector3 } from 'three';

export const orbit = (o, t, p) => {
  const a = t * 0.45 + p;
  o.position.set(Math.cos(a) * 3.1, o.userData.p.y + 0.25 * Math.sin(t * 1.7), Math.sin(a) * 3.1);
  o.rotation.set(0.18, -a - Math.PI / 2, 0);
};

export function bounds(model) {
  // Things that fly or fall should not push the camera away.
  const box = new Box3();
  const loose = (o) => o && (/^(drop|fly)/.test(o.name) || loose(o.parent));
  model.updateMatrixWorld(true);
  model.traverseVisible((o) => {
    if (o.isMesh && !o.isInstancedMesh && !loose(o) && !o.name.startsWith('jet-')) box.expandByObject(o);
  });
  const size = box.getSize(new Vector3());
  const middle = box.getCenter(new Vector3());
  const radius = Math.max(size.x, size.z) / 2;

  return { size, middle, radius };
}
export function frameCamera(camera, size, radius, wide) {
  const tilt = 0.44;
  const half = Math.tan((camera.fov * Math.PI) / 360);
  const tall = size.y * Math.cos(tilt) + radius * 2 * Math.sin(tilt);
  const far =
    (wide ? 1.01 : 1) * Math.max((radius * 1.2) / (half * camera.aspect), (tall * 0.5) / half) + radius * 0.35;
  camera.position.set(0, Math.sin(tilt) * far, Math.cos(tilt) * far);
  camera.lookAt(0, 0, 0);
  camera.updateProjectionMatrix();

  camera.updateMatrixWorld();
}
