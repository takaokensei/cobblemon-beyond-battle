import {BufferGeometry, Float32BufferAttribute, Matrix4, Skeleton, SkinnedMesh, Uint16BufferAttribute} from 'three';

// As in fast-stage.js, each painted rigid part supplies one transform. A unit
// skin weight lets Three use its normal lighting, including move point lights.
// Attach the batch to the scene root since the part matrices are already world-space.
export function batchRig(scene,model,signal) {
  const parts=[];
  model.traverseVisible(o=>{if(o.isMesh)parts.push(o)});
  const material=parts[0]?.material;
  if(!material?.isMeshStandardMaterial || material.map || material.transparent || signal.aborted ||
    parts.length>65535 || parts.length<2 || parts.some(p=>p.isSkinnedMesh || p.isInstancedMesh ||
    p.material!==material || p.morphTargetInfluences || p.castShadow || p.receiveShadow ||
    p.geometry.drawRange.start || Number.isFinite(p.geometry.drawRange.count) ||
    p.geometry.groups.length || ![3,4].includes(p.geometry.attributes.color?.itemSize) || !p.geometry.attributes.color || !p.geometry.attributes.normal))return;

  const geometry=new BufferGeometry();
  const positions=[],normals=[],colors=[],slots=[],weights=[],indices=[];
  for (const [i,part] of parts.entries()){
    const {index,attributes:{position,normal,color}}=part.geometry;
    const offset=positions.length/3;
    for(let j=0;j<position.count;j++){
      positions.push(position.getX(j),position.getY(j),position.getZ(j));
      normals.push(normal.getX(j),normal.getY(j),normal.getZ(j));
      colors.push(color.getX(j),color.getY(j),color.getZ(j),color.itemSize===4?color.getW(j):1);
      slots.push(i,0,0,0);
      weights.push(1,0,0,0);
    }
    for(let j=0;j<(index?.count??position.count);j++)indices.push(offset+(index?index.getX(j):j));
    part.visible=false;
  }
  geometry.setIndex(indices);
  geometry.setAttribute('position',new Float32BufferAttribute(positions,3));
  geometry.setAttribute('normal',new Float32BufferAttribute(normals,3));
  geometry.setAttribute('color',new Float32BufferAttribute(colors,4));
  geometry.setAttribute('skinIndex',new Uint16BufferAttribute(slots,4));
  geometry.setAttribute('skinWeight',new Float32BufferAttribute(weights,4));
  // Ordinary skinning multiplies normals by the position matrix. A rigid
  // bone with squash/stretch needs its inverse transpose, like a plain mesh.
  const painted=material.clone();
  painted.onBeforeCompile=shader=>{
    shader.vertexShader=shader.vertexShader.replace('#include <skinnormal_vertex>',`
      mat3 rigid = mat3(bindMatrixInverse * boneMatX * bindMatrix);
      if (determinant(rigid) != 0.0) objectNormal = transpose(inverse(rigid)) * objectNormal;
    `);
  };
  const batch=new SkinnedMesh(geometry,painted);
  const skeleton=new Skeleton(parts,parts.map(()=>new Matrix4()));
  batch.bind(skeleton,new Matrix4());
  batch.frustumCulled=false;
  scene.add(batch);
  signal.addEventListener('abort',()=>skeleton.dispose(),{once:true});
}
