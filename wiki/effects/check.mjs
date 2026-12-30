import {createHash} from 'node:crypto';
import {readFileSync} from 'node:fs';
import hashes from './provenance.json' with {type:'json'};
for(const [path,expected] of Object.entries(hashes)){
  const data=readFileSync(new URL('../'+path,import.meta.url));
  if(createHash('sha256').update(data).digest('hex')!==expected)
    throw Error(path+' changed. Review the renderer and run python3 models/move-index.py from wiki.');
}
