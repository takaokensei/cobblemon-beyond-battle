// Map remaining renderer limits to concrete moves. Run after move-index.py.
import {readFileSync,writeFileSync} from 'node:fs';
import {compile} from '../effects/runtime/expression.js';
const moves=JSON.parse(readFileSync('src/data/moves-index.json'));
const lines=['# Preview exceptions by move','',
  'Regenerate with `node models/audit.mjs`. Flags are conservative. They identify authored features that can differ from Minecraft, even if a particular emitter is hidden. A blank audio index is not evidence of intentional silence.','',
  '| Move | Remaining approximations | Unindexed sound |','|---|---|---|'];
const silent={
  iceshard:'Numbered samples. Child launch timing unresolved.',
  nastyplot:'Numbered samples. No verified variant order.',
  growl:'Target recoil only. No indexed move cue.'
};
for(const [name,move] of Object.entries(moves)){
  const flags=new Set();
  if(move.emitters.length){
    const defs=JSON.parse(readFileSync('effects/generated/particles/'+name+'.json'));
    for(const def of Object.values(defs)){
      const c=def.components;
      if(c.particle_lifetime_events)flags.add('bounded child events');
      if(c.particle_motion_collision)flags.add('flat floor collision');
      if(c.particle_appearance_lighting)flags.add('scene lighting');
      if(c.particle_kill_plane)flags.add('kill plane');
      if(c.emitter_lifetime_looping)flags.add('one cycle');
      if(c.particle_appearance_billboard?.facing_camera_mode!=='rotate_xyz')flags.add('approximate orientation');
      if(c.emitter_rate_instant?.num_particles>96||c.emitter_rate_steady?.max_particles>96)flags.add('potential cap');
      function visit(obj){
        if(obj && typeof obj==='object')Object.values(obj).forEach(visit);
        else if(typeof obj==='string' && /(?:math|query|variable|v|q)\./i.test(obj) && !obj.includes(';')){
          try{compile(obj)}catch{flags.add('expression: '+obj.replaceAll('|','&#124;'))}
        }
      }
      visit([c,def.curves]);
    }
  }
  const missing=move.sounds.length?'':silent[name]||'No matching registered move sample and verified trigger';
  if(flags.size||missing)lines.push('| '+name+' | '+[...flags].join(', ')+' | '+missing+' |');
}
writeFileSync('models/preview-exceptions.md',lines.join('\n')+'\n');
