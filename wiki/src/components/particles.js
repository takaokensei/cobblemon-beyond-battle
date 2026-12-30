import { BoxGeometry, Color, DynamicDrawUsage, InstancedMesh, MeshBasicMaterial, Object3D } from 'three';

// Keep independent transforms for the socket tests and submit all visible cubes in one call.
export function particles(model, palette, count, attach = true) {
  const batch = new InstancedMesh(new BoxGeometry(), new MeshBasicMaterial({ toneMapped: false }), count);
  batch.frustumCulled = false;
  batch.instanceMatrix.setUsage(DynamicDrawUsage);
  model.add(batch);

  const nodes = [];
  function allocate(n) {
    return Array.from({ length: n }, (_, i) => {
      const node = new Object3D();
      node.userData.tint = new Color(palette[Math.floor((i * palette.length) / n)]);
      if (attach) model.add(node);
      nodes.push(node);
      return node;
    });
  }
  function upload() {
    // Compact visible instances as the front and trailing edge travel.
    batch.count = 0;
    for (const node of nodes) {
      if (!node.visible) continue;
      batch.setColorAt(batch.count, node.userData.tint);
      node.updateMatrix();
      batch.setMatrixAt(batch.count++, node.matrix);
    }
    batch.instanceMatrix.needsUpdate = true;
    if (batch.instanceColor) batch.instanceColor.needsUpdate = true;
  }
  return { allocate, upload };
}
