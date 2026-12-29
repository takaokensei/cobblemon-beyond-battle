import {
  CircleGeometry, LinearFilter, Mesh, MeshBasicMaterial, Sprite, SpriteMaterial,
  SRGBColorSpace, TextureLoader,
} from 'three';

// The original GLB actors supply placement and remain available if an image fails.
const cast = {
  bob_ember: ['charmander', 3.82, 0.72],
  bob_tide: ['squirtle', 2.78, 0.7],
  bob_moss: ['bulbasaur', 2.9, 0.66],
  fly_gust: ['pidgey', 2.4, 0],
};
const steps = 16;
const loader = new TextureLoader();

export async function partners(model, url) {
  const performers = [];
  await Promise.all(Object.entries(cast).map(async ([name, [species, size, height]]) => {
    const actor = model.getObjectByName(name);
    if (!actor) return;
    const image = new URL('../partners/' + species + '.webp', new URL(url, document.baseURI));
    const map = await loader.loadAsync(image.href).catch(() => null);
    if (!map) return;
    map.colorSpace = SRGBColorSpace;
    map.generateMipmaps = false;
    map.minFilter = LinearFilter;
    map.repeat.setScalar(1 / steps);
    const sprite = new Sprite(new SpriteMaterial({ map, toneMapped: false, alphaTest: 0.08 }));
    sprite.scale.setScalar(size);
    model.add(sprite);
    actor.visible = false;
    // Separate the pond and bank silhouettes from the initial viewing angle.
    if (url.endsWith('/home.glb')) {
      if (species === 'squirtle') actor.userData.r = -1.55;
      if (species === 'bulbasaur') actor.position.x -= 1.15;
    }
    if (height) {
      const shadow = new Mesh(new CircleGeometry(0.57, 24),
        new MeshBasicMaterial({ color: 0x152333, transparent: true, opacity: 0.23, depthWrite: false }));
      shadow.rotation.x = -Math.PI / 2;
      shadow.position.copy(actor.position).y += 0.02;
      model.add(shadow);
    }
    if (species === 'charmander') {
      // Its rendered tail already carries the four emissive flame frames.
      model.traverse((node) => {
        // Bring the start of the jet up to the taller muzzle, keeping its target fixed.
        if (node.name.startsWith('flame_jet_')) {
          const weight = (7 - Number(node.name.split('_').pop())) / 6;
          node.position.x -= 0.7 * weight;
          node.position.y += 0.47 * weight;
        }
        if (node.name.startsWith('flame_') && Math.abs(node.position.y - actor.position.y - 0.98) < 0.01)
          node.visible = false;
      });
    }
    performers.push((time, turn) => {
      sprite.position.copy(actor.position).y += height;
      const yaw = turn + (height ? actor.userData.r : actor.rotation.y) + Math.PI / 2;
      const col = (Math.round(yaw * steps / (2 * Math.PI)) % steps + steps) % steps;
      const row = Math.floor(time * (height ? 7 : 24) + height * 16) % steps;
      map.offset.set(col / steps, 1 - (row + 1) / steps);
    });
  }));
  return (time, turn) => performers.forEach(draw => draw(time, turn));
}
