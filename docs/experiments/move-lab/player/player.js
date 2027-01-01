const el=id=>document.getElementById(id);
const canvas=el('stage'),ctx=canvas.getContext('2d'),seek=el('seek');
const offline=typeof embedded!=='undefined';
const params=new URLSearchParams(location.search);
let pt=params.get('lang')==='pt' || (!params.has('lang') && (offline || navigator.language.startsWith('pt')));
const tr=(en,br)=>pt?br:en;
const typePt={Fire:'Fogo',Water:'Água',Fairy:'Fada',Dragon:'Dragão',Fighting:'Lutador',Ice:'Gelo',Flying:'Voador',
 Ghost:'Fantasma',Normal:'Normal',Dark:'Sombrio',Bug:'Inseto',Rock:'Pedra',Ground:'Terra',Grass:'Planta',
 Steel:'Aço',Electric:'Elétrico',Poison:'Veneno',Psychic:'Psíquico'};
const label=m=>m.names[pt?1:0],actor=m=>m.actor[0].toUpperCase()+m.actor.slice(1);
const key=m=>m.actor+'-'+m.move;
const kind=m=>pt?typePt[m.type]:m.type;
const normalize=s=>s.toLowerCase().normalize('NFD').replace(/[\u0300-\u036f\s-]/g,'');
const movie=el('movie');
const hasMovie=m=>Object.hasOwn(recordings,key(m));
let real=false;
// Both guide clips and disposable captures use a single 20 fps video track.
function stepFrame(delta){
  if(!real || !Number.isFinite(movie.duration))return;
  movie.pause();
  const frame=Math.floor(movie.currentTime*20+1e-5)+delta;
  movie.currentTime=Math.max(0,Math.min(movie.duration-.025,(frame+.5)/20));
}
el('prev').onclick=()=>stepFrame(-1);
el('next').onclick=()=>stepFrame(1);
el('rate').onchange=()=>{movie.playbackRate=Number(el('rate').value)};
function modeLabel(){
  el('switch').hidden=!hasMovie(selected);
  el('switch').textContent=real?tr('Compare simulation','Comparar simulação'):tr('Watch in game','Ver no jogo');
  el('mode').textContent=real?tr('Minecraft footage','Gravação do Minecraft'):
    hasMovie(selected)?tr('Web simulation','Simulação web'):tr('Web simulation · No recording yet','Simulação web · Sem gravação');
  el('note').textContent=real?
    tr('Original gameplay with body and effect in one video. Recorded builds and charge levels may differ from your game.',
       'Corpo e efeito no mesmo vídeo do jogo. A versão gravada e o nível de carga podem diferir dos seus.'):
    tr('Silent Blender study with approximate effects. Use Impact to inspect contact.',
       'Estudo silencioso do Blender com efeitos aproximados. Use Impacto para conferir o contato.');
  movie.setAttribute('aria-label',actor(selected)+' · '+label(selected));
  el('steps').hidden=!real;
  el('rate').setAttribute('aria-label',tr('Video speed','Velocidade do vídeo'));
  el('prev').textContent=tr('← Previous frame','← Quadro anterior');
  el('next').textContent=tr('Next frame →','Próximo quadro →');
  el('clock').hidden=real;
  el('info').hidden=real;
}
const reduced=matchMedia('(prefers-reduced-motion: reduce)');
let playing=!reduced.matches,fx=true,dark=false,t=0,last=0,art,selected,token=0,raf=0;
const buttons=new Map();
function paint(){
  if(!art)return;
  stage(ctx,art,selected,t,fx,dark);
  seek.value=t;
  el('clock').textContent=t.toFixed(2)+' / '+selected.end.toFixed(2)+' s';
}
function tick(now){
  raf=0;
  if(!art || !playing || document.hidden)return;
  if(last)t=(t+(now-last)*.001*Number(el('speed').value))%(selected.end+.36);
  last=now;
  const keep=t;
  t=Math.min(t,selected.end);
  paint();
  t=keep;
  raf=requestAnimationFrame(tick);
}
function resume(){
  cancelAnimationFrame(raf);
  last=0;
  el('play').textContent=playing?tr('Pause','Pausar'):tr('Play','Reproduzir');
  if(playing && art && !document.hidden)raf=requestAnimationFrame(tick);
}
function header(){
  const m=selected;
  el('title').textContent=label(m);
  el('type').textContent=kind(m);
  el('type').style.setProperty('--color',palette[m.type]);
  el('name').textContent=actor(m);
  el('info').textContent=(m.authored?tr('Existing body clip','Animação existente'):tr('Experimental body','Animação experimental'))+
    ' · '+(m.registered?tr('Move in the catalog','Golpe no catálogo'):tr('Concept only · Not playable','Conceito · Não jogável'));
  el('hit').textContent=tr('Impact','Impacto')+' '+m.hit.toFixed(2)+' s';
  canvas.setAttribute('aria-label',actor(m)+' · '+label(m));
}
el('switch').onclick=()=>choose(selected,!real);
async function choose(m,preferMovie=true){
  const id=++token;
  cancelAnimationFrame(raf);
  movie.pause();
  movie.removeAttribute('src');
  movie.load();
  selected=m;art=null;last=0;
  real=preferMovie && hasMovie(m);
  el('study').hidden=real;
  movie.hidden=!real;
  modeLabel();
  t=playing?0:m.hit;
  seek.max=m.end;seek.value=t;
  el('clock').textContent='';
  ctx.clearRect(0,0,640,360);
  header();
  for(const [item,b] of buttons)b.setAttribute('aria-current',String(item===m));
  el('load').hidden=false;
  el('load').textContent=tr('Loading…','Carregando…');
  if(real){
    movie.onerror=()=>{
      if(id===token && movie.error)el('mode').textContent=tr('Recording unavailable','Falha ao carregar a gravação');
    };
    const clip=recordings[key(m)];
    movie.src=offline?embeddedMovies[clip]:'../clips/'+clip+'.mp4';
    movie.playbackRate=Number(el('rate').value);
    if(!reduced.matches)movie.play().catch(()=>{}); // native controls remain available
    return;
  }
  const img=new Image();
  img.src=offline?embedded[m.page]:m.page+'.webp';
  try{
    await img.decode();
    if(id!==token)return;
    art=img;
    el('load').hidden=true;
    paint();resume();
  }catch{
    if(id===token)el('load').textContent=tr('Frame sheet unavailable. Select again to retry.','Quadros indisponíveis. Selecione outra vez para tentar de novo.');
  }
}
function filter(){
  const q=normalize(el('query').value),group=el('filter').value;
  let n=0;
  for(const [m,b] of buttons){
    b.hidden=!!((group && (group==='recorded'?!hasMovie(m):group!==m.group))||!normalize([m.actor,m.move,...m.names,m.type,typePt[m.type]].join(' ')).includes(q));
    if(!b.hidden)n++;
  }
  el('count').textContent=n+' / '+casts.length+tr(' previews',' prévias');
}
function language(){
  document.documentElement.lang=pt?'pt-BR':'en';
  document.title=tr('Move lab','Laboratório de golpes')+' · Beyond Battle';
  el('lang').textContent=pt?'EN':'PT-BR';
  el('back').href=(offline?'https://takaokensei.github.io/cobblemon-beyond-battle/':'../')+(pt?'pt-br/':'')+'moves/';
  el('back').textContent=tr('← Move guide','← Guia de golpes');
  el('night').textContent=tr('Night','Noite');
  el('fx').textContent=tr('Effects','Efeitos');
  el('query').placeholder=tr('Move, partner or type','Golpe, parceiro ou tipo');
  el('query').setAttribute('aria-label',el('query').placeholder);
  el('filter').setAttribute('aria-label',tr('Collection','Coleção'));
  el('seek').setAttribute('aria-label',tr('Timeline','Linha do tempo'));
  el('speed').setAttribute('aria-label',tr('Speed','Velocidade'));
  el('credit').textContent=tr('Models adapted from Cobblemon by its team and contributors. Motion tests by Beyond Battle.',
    'Modelos adaptados do trabalho da equipe e dos colaboradores do Cobblemon. Estudos de movimento do Beyond Battle.');
  const group=el('filter').value;
  el('filter').replaceChildren();
  for(const [id,text] of Object.entries({'':tr('All previews','Todas as prévias'),recorded:tr('Minecraft footage','Gravações do jogo'),roadmap:'Roadmap',pilot:tr('Surf pilot','Piloto do Surf'),signature:tr('Signature','Assinaturas'),strike:tr('Strikes','Ataques'),field:tr('More moves','Outros golpes')}))
    el('filter').add(new Option(text,id));
  el('filter').value=group;
  el('list').replaceChildren();buttons.clear();
  for(const m of casts){
    const b=document.createElement('button'),span=document.createElement('span'),sub=document.createElement('small');
    b.style.setProperty('--color',palette[m.type]);
    sub.textContent=(hasMovie(m)?'▶ ':'')+actor(m)+' · '+kind(m);
    span.append(label(m),sub);b.append(document.createElement('i'),span);
    b.setAttribute('aria-current',String(m===selected));
    b.onclick=()=>{location.hash=key(m);choose(m);if(innerWidth<811)el('title').scrollIntoView({block:'start'})};
    el('list').append(b);buttons.set(m,b);
  }
  if(selected){header();modeLabel()}
  filter();resume();
}
el('query').oninput=el('filter').onchange=filter;
el('lang').onclick=()=>{pt=!pt;language()};
el('play').onclick=()=>{playing=!playing;if(t>=selected.end)t=0;resume()};
function inspect(time){playing=false;t=time;resume();paint()}
el('hit').onclick=()=>inspect(selected.hit);
seek.oninput=()=>inspect(Number(seek.value));
el('fx').onclick=()=>{fx=!fx;el('fx').setAttribute('aria-pressed',String(fx));paint()};
el('night').onclick=()=>{dark=!dark;el('night').setAttribute('aria-pressed',String(dark));paint()};
document.addEventListener('visibilitychange',resume);
reduced.addEventListener('change',()=>{if(reduced.matches){movie.pause();inspect(selected.hit)}});
language();
window.addEventListener('hashchange',()=>{
  const pick=casts.find(m=>[key(m),m.move].includes(location.hash.slice(1)));
  if(pick && pick!==selected)choose(pick);
});
const initial=casts.find(m=>[key(m),m.move].includes(location.hash.slice(1)||params.get('pair')||params.get('move')))||casts[0];
choose(initial);
el('list').scrollTop=buttons.get(initial).offsetTop-el('list').offsetTop;

