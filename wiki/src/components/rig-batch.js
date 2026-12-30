import {BufferGeometry, Float32BufferAttribute, Matrix4, Skeleton, SkinnedMesh, Uint16BufferAttribute} from 'three';

// As in fast-stage.js, each painted rigid part supplies one transform. A unit
// skin weight lets Three use its normal lighting, including move point lights.
// Attach the batch to the scene root since the part matrices are already world-space.
export function batchRig(scene,model,signal) {
  const parts=[];
  model.traverseVisible(o=>{if(o.isMesh)parts.push(o)});
  if(parts.length<2 || parts.some(p=>p.isSkinnedMesh || p.isInstancedMesh ||
    p.material!==parts[0].material || !p.geometry.attributes.color || !p.geometry.attributes.normal))return;

  const geometry=new BufferGeometry();
  const positions=[],normals=[],colors=[],slots=[],weights=[],indices=[];
  for (const [i,part] of parts.entries()){
    const {index,attributes:{position,normal,color}}=part.geometry;
    const offset=positions.length/3;
    for(let j=0;j<position.count;j++){
      positions.push(position.getX(j),position.getY(j),position.getZ(j));
      normals.push(normal.getX(j),normal.getY(j),normal.getZ(j));
      colors.push(color.getX(j),color.getY(j),color.getZ(j));
      slots.push(i,0,0,0);
      weights.push(1,0,0,0);
    }
    for(let j=0;j<(index?.count??position.count);j++)indices.push(offset+(index?index.getX(j):j));
    part.visible=false;
  }
  geometry.setIndex(indices);
  geometry.setAttribute('position',new Float32BufferAttribute(positions,3));
  geometry.setAttribute('normal',new Float32BufferAttribute(normals,3));
  geometry.setAttribute('color',new Float32BufferAttribute(colors,3));
  geometry.setAttribute('skinIndex',new Uint16BufferAttribute(slots,4));
  geometry.setAttribute('skinWeight',new Float32BufferAttribute(weights,4));
  const batch=new SkinnedMesh(geometry,parts[0].material);
  const skeleton=new Skeleton(parts,parts.map(()=>new Matrix4()));
  batch.bind(skeleton,new Matrix4());
  batch.frustumCulled=false;
  scene.add(batch);
  signal.addEventListener('abort',()=>skeleton.dispose(),{once:true});
}
