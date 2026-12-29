import { AnimationMixer } from 'three';

// The Blender exporter emits one track group per prop. Keep all on the same four-second clock.
export function props(model, clips) {
  const mixer = new AnimationMixer(model);
  const animated = new Set();
  for (const clip of clips) {
    for (const track of clip.tracks) {
      const name = track.name.slice(0, track.name.lastIndexOf('.'));
      const node = model.getObjectByName(name);
      if (!node) throw new Error('Missing island prop ' + name);
      animated.add(node);
    }
    mixer.clipAction(clip).play();
  }
  return { animated, sample: (time) => mixer.setTime(time % 4), dispose: () => mixer.uncacheRoot(model) };
}
