import {BufferGeometry,Color,DoubleSide,Float32BufferAttribute,Mesh,MeshBasicMaterial,Quaternion,Vector3} from 'three';
import {sprites} from './sprites.js';

// Development only. Frames contain 3D coordinates relative to the drawn mouth.
// A similarity transform maps the recorded aim vector to the current shot.
export async function capture(parent,world,redraw,signal){
  const response=await fetch(import.meta.env.BASE_URL+'trace.json',{signal});
  const frames=await response.json();
  const puff=sprites(parent,'textures/particle/generic/fire/cloudyfire_white',512,redraw);
  const ember=sprites(parent,'textures/particle/generic/fire/ember',160,redraw);
  const aim=new Vector3(),axis=new Vector3(),point=new Vector3(),q=new Quaternion();
  // Skip the probe's AIM delay. The first surface mark is contact.
  const impact=frames.find(row=>row[3].length)?.[0] ?? 12;
  const geometry=new BufferGeometry(),capacity=2048;
  const positions=new Float32BufferAttribute(new Float32Array(capacity*12),3);
  const colors=new Float32BufferAttribute(new Float32Array(capacity*16),4);
  geometry.setAttribute('position',positions);
  geometry.setAttribute('color',colors);
  const indices=[];
  for(let i=0;i<capacity*4;i+=4)indices.push(i,i+1,i+2,i,i+2,i+3);
  geometry.setIndex(indices);
  const marks=new Mesh(geometry,new MeshBasicMaterial({
    transparent:true,vertexColors:true,side:DoubleSide,depthWrite:false
  }));
  marks.frustumCulled=false;
  parent.add(marks);
  const tint=new Color();
  return (time,show,move)=>{
    marks.visible=false;
    puff.reset();
    ember.reset();
    const tick=time*20+impact-12;
    if(show && tick<=frames.at(-1)[0]+1 && world.locate(move)){
      const row=frames.findLast(f=>f[0]<=tick);
      if(row){
        aim.fromArray(row[1]);
        axis.subVectors(world.target,world.origin);
        const scale=axis.length()/Math.max(.01,aim.length());
        q.setFromUnitVectors(aim.normalize(),axis.normalize());
        marks.position.copy(world.origin);
        marks.quaternion.copy(q);
        marks.scale.setScalar(scale);
        const nQuads=Math.min(capacity,row[3].length);
        for(let i=0;i<nQuads;i++){
          const quad=row[3][i];
          tint.setHex(quad[12]);
          positions.array.set(quad.slice(0,12),12*i);
          for(let j=0;j<4;j++)colors.setXYZW(4*i+j,tint.r,tint.g,tint.b,quad[13]);
        }
        positions.needsUpdate=colors.needsUpdate=true;
        geometry.setDrawRange(0,nQuads*6);
        marks.visible=nQuads>0;
        for(const [sprite,x,y,z,r,age,turn,color] of row[2]){
          if(sprite!=='PUFF' && sprite!=='EMBER')continue;
          const fire=sprite==='PUFF',n=fire?10:5;
          point.set(x,y,z).applyQuaternion(q).multiplyScalar(scale).add(world.origin);
          (fire?puff:ember).put(point,r*scale,r*scale,turn*Math.PI/2,color,
            Math.min(n-1,Math.floor(age*n))/n,0,1/n,1);
        }
      }
    }
    return puff.flush()+ember.flush();
  };
}
