import {Group, Mesh, MeshBasicMaterial, OctahedronGeometry, RingGeometry, DoubleSide} from 'three';

// Reference marks for actions without a matching species rig. Keep both in the
// simulation's coordinate system so the camera can orbit a stationary shot.
export function study(pivot, world, isolated=true) {
  const markers = [0x78ead3, 0xffca75].map(color => {
    const marker = new Group();
    const material = new MeshBasicMaterial({color, side: DoubleSide});
    const gem = new Mesh(new OctahedronGeometry(.065), material);
    const ring = new Mesh(new RingGeometry(.18,.194,32), material);
    ring.rotation.x = -Math.PI/2;
    marker.add(gem,ring);
    pivot.add(marker);
    return marker;
  });
  return (move,time,enabled) => {
    for (const [i,marker] of markers.entries()) {
      marker.visible=isolated || !!(enabled && i && move?.recoil);
      marker.position.copy(i ? world.target : world.launch);
      marker.position.y = -world.floor.constant;
      marker.children[0].position.y = move.recoil ? world.floor.constant : .08;
    }
    markers[1].children[0].position.z = 0;
    if (!enabled || !move?.recoil) return;
    // Growl has no particles. Its target shakes along the Bedrock root X axis.
    const age = time - move.hit;
    const i = move.recoil.findIndex(([t]) => t >= age);
    if (i <= 0) return;
    const [a,x] = move.recoil[i-1], [b,y] = move.recoil[i];
    markers[1].children[0].position.z = .28 * (x+(y-x)*(age-a)/(b-a));
  };
}
