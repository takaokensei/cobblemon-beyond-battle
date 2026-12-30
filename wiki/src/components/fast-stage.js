import { BufferGeometry, Float32BufferAttribute, Matrix4, Mesh, ShaderMaterial, Vector3 } from 'three';

// On sustained slow frames, keep the original vertices, baked AO and mixer.
// Each rigid piece uses one entry in a uniform palette instead of a draw call.
export function fastStage(scene, model, material) {
  const meshes = [];
  model.traverseVisible((o) => {
    if (
      o.isMesh &&
      o.material === material &&
      !o.isInstancedMesh &&
      o.geometry.attributes.color &&
      o.geometry.attributes.normal &&
      !o.name.startsWith('blink')
    )
      meshes.push(o);
  });
  // Keep the jaw, tail and impact independent when the full material is replaced.
  const lights = model.children.filter(o => o.isPointLight).slice(0, 3);
  const batches = [];
  // WebGL 2 guarantees 256 vertex uniform vectors. Reserve space for the camera.
  while (meshes.length) {
    const parts = meshes.splice(0, 48);
    const transforms = parts.map(() => new Matrix4());
    const geometry = new BufferGeometry();
    const positions = [],
      normals = [],
      colors = [],
      slots = [],
      indices = [];
    for (const [i, part] of parts.entries()) {
      const {
        index,
        attributes: { position, normal, color },
      } = part.geometry;
      const offset = slots.length;
      for (let j = 0; j < position.count; j++) {
        positions.push(position.getX(j), position.getY(j), position.getZ(j));
        normals.push(normal.getX(j), normal.getY(j), normal.getZ(j));
        colors.push(color.getX(j), color.getY(j), color.getZ(j));
        slots.push(i);
      }
      for (let j = 0; j < (index?.count ?? position.count); j++)
        indices.push(offset + (index ? index.getX(j) : j));
      part.visible = false;
    }
    geometry.setAttribute('position', new Float32BufferAttribute(positions, 3));
    geometry.setAttribute('normal', new Float32BufferAttribute(normals, 3));
    geometry.setAttribute('paint', new Float32BufferAttribute(colors, 3));
    geometry.setAttribute('slot', new Float32BufferAttribute(slots, 1));
    geometry.setIndex(indices);
    const shader = new ShaderMaterial({
      uniforms: {
        night: { value: 0 },
        pieces: { value: transforms },
        fire: { value: Array.from({length:3}, () => new Vector3()) },
        brightness: { value: new Float32Array(3) },
      },
      vertexShader: `
        uniform mat4 pieces[${parts.length}];
        uniform vec3 fire[3];
        uniform float brightness[3];
        uniform float night;
        attribute vec3 paint;
        attribute float slot;
        varying vec3 tint;
        void main(){
          mat4 piece=pieces[int(slot)];
          vec4 world=piece*vec4(position,1.);
          vec3 n=normalize(mat3(piece)*normal);
          vec3 sky=mix(vec3(.095,.069,.11),vec3(.48,.54,.6),n.y*.5+.5);
          float sun=max(0.,dot(n,normalize(vec3(1.1,2.2,1.3))));
          float rim=max(0.,dot(n,normalize(vec3(-2.,1.,-2.))));
          float heat=0.;
          for (int i=0; i<3; ++i) {
            vec3 delta=fire[i]-world.xyz;
            heat+=brightness[i]*max(0.,dot(n,delta))/(.55+dot(delta,delta)*length(delta));
          }
          vec3 daylight=sky+sun*vec3(1.,.88,.68)+rim*vec3(.09,.26,.37);
          tint=paint*(daylight*mix(vec3(1.),vec3(.24,.39,.78),night)+heat*vec3(.87,.32,.065));
          gl_Position=projectionMatrix*viewMatrix*world;
        }`,
      fragmentShader: `
        varying vec3 tint;
        void main(){
          gl_FragColor=vec4(tint,1.);
          #include <tonemapping_fragment>
          #include <colorspace_fragment>
        }`,
    });
    const batch = new Mesh(geometry, shader);
    batch.frustumCulled = false;
    scene.add(batch);
    batches.push({ parts, transforms, shader });
  }
  return (night) => {
    model.updateWorldMatrix(true, true);
    for (const { parts, transforms, shader } of batches) {
      for (let i = 0; i < parts.length; i++) transforms[i].copy(parts[i].matrixWorld);
      shader.uniforms.night.value = night;
      lights.forEach((light, i) => {
        shader.uniforms.fire.value[i].setFromMatrixPosition(light.matrixWorld);
        shader.uniforms.brightness.value[i] = light.intensity;
      });
    }
  };
}
