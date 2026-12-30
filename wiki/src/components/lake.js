import { Mesh, PlaneGeometry, ShaderMaterial, Vector2, WebGLRenderTarget } from 'three';
import { miniature } from './miniature.js';

export async function lake(host,signal) {
  const {model,pivot,renderer,camera,scene,frame,size,sky,sun,canvas} = await miniature(host,host.dataset.lake,signal);
  if (signal.aborted) return;
  const extent = frame(undefined,2.08);
  const head = model.getObjectByName('head');
  const angle = head?.rotation.x;
  pivot.rotation.y = 2.06;
  const line = -.29;
  const mirror = new WebGLRenderTarget(384,256);
  const uniforms = {
    mirror:{value:mirror.texture}, time:{value:0}, screen:{value:new Vector2()}, night:{value:0},
  };
  const surface = new Mesh(new PlaneGeometry(14,5),new ShaderMaterial({
    uniforms,
    vertexShader:`
      varying vec2 lake;
      void main(){
        vec4 world=modelMatrix*vec4(position,1.);
        lake=world.xz;
        gl_Position=projectionMatrix*viewMatrix*world;
      }`,
    fragmentShader:`
      uniform sampler2D mirror;
      uniform vec2 screen;
      uniform float time,night;
      varying vec2 lake;
      void main(){
        vec2 uv=gl_FragCoord.xy/screen;
        float d=length(lake*vec2(.86,1.2));
        float wave=sin(32.*d-4.*time)+.48*sin(19.*lake.x+56.*lake.y+time);
        vec2 offset=vec2(.007,.018)*wave;
        vec4 echo=texture2D(mirror,uv+offset);
        vec3 deep=mix(vec3(.012,.20,.36),vec3(.008,.045,.14),night);
        vec3 water=mix(deep,vec3(.13,.64,.71),smoothstep(0.,.39,uv.y)*(.83-.3*night));
        float rings=smoothstep(.91,1.,sin(22.*d-3.*time+.22*wave))*(1.-smoothstep(.65,1.65,d));
        float foam=(1.-smoothstep(.035,.09,abs(d-.58+.04*wave)))*smoothstep(-.5,1.,wave);
        water=mix(water,echo.rgb,.53*echo.a);
        water+=vec3(.48,.84,.85)*(.34*rings+.68*foam+.1*smoothstep(1.2,1.46,wave));
        gl_FragColor=vec4(water,1.);
        #include <colorspace_fragment>
      }`,
  }));
  surface.rotation.x=-Math.PI/2;
  surface.position.set(0,line,1.4);
  scene.add(surface);
  let t=0,last=0;
  function render(now) {
    if (last) t+=Math.min(.1,(now-last)/1000);
    last=now;
    const night = Number(document.documentElement.dataset.theme==='dark');
    uniforms.night.value=night;
    uniforms.time.value=t;
    sky.intensity=1.85-night*.7;
    sun.intensity=2.15-night*.6;
    const y=line+extent.y*.27+.025*Math.sin(2*t);
    if (head) head.rotation.x=angle+.085*Math.sin(t*1.6);
    pivot.rotation.y=2.06+.06*Math.sin(.76*t);
    // Render the reflected rig across the same plane before shading the water.
    surface.visible=false;
    pivot.position.y=2*line-y;
    pivot.scale.y=-1;
    renderer.setRenderTarget(mirror);
    renderer.render(scene,camera);
    renderer.setRenderTarget(null);
    pivot.scale.y=1;
    pivot.position.y=y;
    surface.visible=true;
    renderer.render(scene,camera);
  }
  const resize=()=>{size();renderer.getDrawingBufferSize(uniforms.screen.value)};
  const observer=new ResizeObserver(resize);
  observer.observe(host);
  resize();
  const pause=document.querySelector('.wide [data-pause]');
  const sync=()=>{
    last=0;
    renderer.setAnimationLoop(document.hidden || pause?.ariaPressed==='true'?null:render);
  };
  const changes=new MutationObserver(sync);
  if (pause) changes.observe(pause,{attributes:true,attributeFilter:['aria-pressed']});
  document.addEventListener('visibilitychange',sync,{signal});
  canvas.addEventListener('webglcontextlost',()=>{host.parentElement.classList.remove('swimming');renderer.setAnimationLoop(null);canvas.style.display="none"},{signal});
  signal.addEventListener('abort',()=>{observer.disconnect();changes.disconnect();mirror.dispose()},{once:true});
  render(0);
  sync();
}
