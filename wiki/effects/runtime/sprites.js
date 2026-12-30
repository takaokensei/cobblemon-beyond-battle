import {DoubleSide,InstancedBufferAttribute,InstancedBufferGeometry,Mesh,NearestFilter,PlaneGeometry,ShaderMaterial,Texture} from 'three';
import {readEntry} from './resource.js';
import textures from '../generated/textures.json' with {type:'json'};

// Painter uses a full-bright cutout quad. Keep positions in the shared scene
// basis. Only free billboards rotate fully with the camera.
const vertexShader=`
attribute vec4 centerTurn, extentUV, tileAlpha;
attribute vec3 tint;
#ifdef ALONG_MOTION
attribute vec3 direction;
#endif
varying vec2 tex, localUV;
varying vec4 ink;
void main(){
  vec4 p=modelViewMatrix*vec4(centerTurn.xyz,1.);
  float a=centerTurn.w;
  vec2 q=mat2(cos(a),sin(a),-sin(a),cos(a))*(position.xy*2.*extentUV.xy);
  #ifdef LOCAL_PLANE
    p.xyz+=mat3(modelViewMatrix)*LOCAL_PLANE;
  #elif defined(UPRIGHT)
    vec3 up=normalize(modelViewMatrix[1].xyz);
    vec3 right=cross(up,vec3(0.,0.,1.));
    p.xyz+=(normalize(right)*q.x+up*q.y)*length(modelViewMatrix[0].xyz);
  #elif defined(ALONG_MOTION)
    vec2 d=(mat3(modelViewMatrix)*direction).xy;
    vec2 axis=dot(d,d)>.000001 ? normalize(d) : vec2(1.,0.);
    p.xy+=(axis*q.x+vec2(-axis.y,axis.x)*q.y)*length(modelViewMatrix[0].xyz);
  #else
    p.xy+=q*length(modelViewMatrix[0].xyz);
  #endif
  gl_Position=projectionMatrix*p;
  localUV=uv;
  tex=extentUV.zw+vec2(uv.x,1.-uv.y)*tileAlpha.xy;
  ink=vec4(tint,tileAlpha.z);
}`;
const fragmentShader=`
uniform sampler2D sheet;
uniform bool ready;
uniform int fallback;
varying vec2 tex, localUV;
varying vec4 ink;
void main(){
  // Keep the source trajectories, scale, spin and tint on a cold CDN failure.
  // Use original pixel silhouettes in local UV space, independent of atlas UVs.
  if(!ready){
    vec2 q=(floor(localUV*12.)-5.5)/6.;
    float r=length(q);
    if(fallback==1) r=length(vec2(q.x+q.y,(q.x-q.y)*.45));
    if(fallback==2 && r<.73)discard;
    if(fallback==3) r=min(abs(q.x)*4.+abs(q.y),abs(q.x)+abs(q.y)*4.);
    if(r>1. || ink.a<.1)discard;
    vec3 tint=fallback==1 ? vec3(.45,.93,.23) : ink.rgb;
    gl_FragColor=vec4(tint*(r>.75?.79:1.),ink.a);
    return;
  }
  vec4 pixel=texture2D(sheet,tex);
  if(pixel.a*ink.a<.1)discard;
  gl_FragColor=pixel*ink;
}`;
const cache=new Map();
function acquire(path){
  let entry=cache.get(path);
  if(!entry){
    entry={refs:0,controller:new AbortController()};
    entry.promise=readEntry(textures,path,entry.controller.signal).then(async bytes=>{
      const image=await createImageBitmap(new Blob([bytes],{type:'image/png'}),{premultiplyAlpha:'none'});
      const map=new Texture(image);
      map.generateMipmaps=map.flipY=false;
      map.magFilter=map.minFilter=NearestFilter;
      map.needsUpdate=true;
      if(!entry.refs){image.close();map.dispose()}
      return map;
    });
    cache.set(path,entry);
  }
  entry.refs++;
  return entry;
}
const planes={emitter_transform_xy:'vec3(q,0.)',emitter_transform_xz:'vec3(q.x,0.,q.y)',emitter_transform_yz:'vec3(0.,q.y,q.x)'};
export function sprites(parent,path,limit,redraw,mode){
  const geometry=new InstancedBufferGeometry();
  const plane=new PlaneGeometry(1,1);
  geometry.setIndex(plane.index);
  for(const k of ['position','uv'])geometry.setAttribute(k,plane.attributes[k]);
  const attr=(key,n)=>{
    const a=new InstancedBufferAttribute(new Float32Array(limit*n),n);
    geometry.setAttribute(key,a);
    return a;
  };
  const pos=attr('centerTurn',4),size=attr('extentUV',4),tile=attr('tileAlpha',4),color=attr('tint',3);
  const fallback=/leaf|leaves/.test(path)?1:/ring/.test(path)?2:/spark|star/.test(path)?3:0;
  const direction=mode==='lookat_direction'?attr('direction',3):null;
  const defines=planes[mode]?{LOCAL_PLANE:planes[mode]}:direction?{ALONG_MOTION:1}:
    mode==='rotate_y'||mode==='lookat_y'?{UPRIGHT:1}:{};
  const material=new ShaderMaterial({vertexShader,fragmentShader,defines,transparent:true,depthWrite:false,
    ...(planes[mode]?{side:DoubleSide,forceSinglePass:true}:{}),
    uniforms:{fallback:{value:fallback},sheet:{value:null},ready:{value:false}}});
  const mesh=new Mesh(geometry,material);
  mesh.frustumCulled=false;
  mesh.visible=false;
  parent.add(mesh);
  let entry,dead=false,count=0;
  function request(){
    if(entry||dead)return;
    if(typeof createImageBitmap==='undefined'){mesh.userData.unavailable=true;return;}
    entry=acquire(path);
    entry.promise.then(map=>{
      if(dead)return;
      material.uniforms.sheet.value=map;
      material.uniforms.ready.value=true;
      redraw?.();
    }).catch(()=>{if(!dead){mesh.userData.unavailable=true;redraw?.()}});
  }
  material.addEventListener('dispose',()=>{
    if(dead)return;
    dead=true;
    if(entry && !--entry.refs){
      cache.delete(path);
      entry.controller.abort();
      const map=material.uniforms.sheet.value;
      map?.image.close();
      map?.dispose();
    }
  });
  return {
    mesh,
    reset(){count=0;mesh.visible=false},
    put(p,w,h,angle,rgb,x=0,y=0,dx=1,dy=1,alpha=1,velocity){
      if(count>=limit || !(w>0 && h>0 && alpha>0))return;
      if(direction)direction.setXYZ(count,velocity.x,velocity.y,velocity.z);
      pos.setXYZW(count,p.x,p.y,p.z,angle);
      size.setXYZW(count,w,h,x,y);
      tile.setXYZW(count,dx,dy,alpha,0);
      color.setXYZ(count++,(rgb>>16&255)/255,(rgb>>8&255)/255,(rgb&255)/255);
    },
    flush(){
      geometry.instanceCount=count;
      mesh.visible=count>0;
      if(count){
        if(direction)direction.needsUpdate=true;
        request();
        for(const a of [pos,size,tile,color])a.needsUpdate=true;
      }
      return count;
    }
  };
}
