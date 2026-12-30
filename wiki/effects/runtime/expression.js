// A numeric grammar only. No property access, assignments, scripts or dynamic code.
const degree=Math.PI/180;
const functions={
  sin:x=>Math.sin(x*degree),cos:x=>Math.cos(x*degree),sqrt:Math.sqrt,
  pow:Math.pow,ceil:Math.ceil,max:Math.max,min:Math.min,round:Math.round,abs:Math.abs,floor:Math.floor,
  clamp:(x,a,b)=>Math.min(b,Math.max(a,x)),lerp:(x,y,t)=>x+(y-x)*t
};
const ops={
  '+':(a,b)=>a+b,'-':(a,b)=>a-b,'*':(a,b)=>a*b,'/':(a,b)=>b?a/b:0,
  '%':(a,b)=>b?a%b:0,'<':(a,b)=>+(a<b),'>':(a,b)=>+(a>b),'<=':(a,b)=>+(a<=b),
  '>=':(a,b)=>+(a>=b),'==':(a,b)=>+(a===b),'!=':(a,b)=>+(a!==b),
  '&&':(a,b)=>+(a&&b),'||':(a,b)=>+(a||b)
};
const rank={'||':1,'&&':2,'==':3,'!=':3,'<':4,'>':4,'<=':4,'>=':4,'+':5,'-':5,'*':6,'/':6,'%':6};
const cache=new Map();
export function compile(source){
  if(typeof source==='number')return ()=>source;
  if(typeof source!=='string'||source.length>2048)throw Error('Invalid expression');
  if(cache.has(source))return cache.get(source);
  const tokens=source.toLowerCase().match(/(?:\d*\.\d+|\d+\.?\d*)(?:e[+-]?\d+)?|[a-z_][\w.]*|<=|>=|==|!=|&&|\|\||\S/g)||[];
  let at=0;
  const take=t=>{if(tokens[at]!==t)throw Error('Expected '+t);at++};
  function parse(min=0,depth=0){
    if(depth>40)throw Error('Expression too deep');
    const token=tokens[at++];
    let left;
    if(token==='('){left=parse(0,depth+1);take(')')}
    else if(token==='-'||token==='!'||token==='+'){
      const arg=parse(7,depth+1);
      left=v=>token==='-'?-arg(v):token==='!'?+!arg(v):arg(v);
    }else if(Number.isFinite(Number(token))){
      const n=Number(token);left=()=>n;
    }else if(/^(v|variable|q|query)\.[a-z_]\w*$/.test(token)){
      const key=token.split('.')[1];
      left=v=>Object.hasOwn(v,key) && typeof v[key]==='number'?v[key]:0;
    }else if(token?.startsWith('math.')){
      const id=token.slice(5),args=[];
      take('(');
      while(tokens[at]!==')'){
        if(args.length)take(',');
        args.push(parse(0,depth+1));
      }
      take(')');
      const salt=at;
      if(id==='random'||id==='random_integer'){
        left=v=>{
          const low=args[0](v),high=args[1](v),r=((v.particle_random_1||0)+salt*.61803398875)%1;
          return id==='random'?low+(high-low)*r:Math.floor(low+(high-low+1)*r);
        };
      }else{
        if(!Object.hasOwn(functions,id))throw Error('Unsupported function '+id);
        left=v=>functions[id](...args.map(f=>f(v)));
      }
    }else throw Error('Unsupported expression '+source);
    while(Object.hasOwn(rank,tokens[at]) && rank[tokens[at]]>=min){
      const op=tokens[at++],a=left,b=parse(rank[op]+1,depth+1);
      left=v=>ops[op](a(v),b(v));
    }
    if(!min&&tokens[at]==='?'){
      at++;
      const cond=left,yes=parse(0,depth+1);
      take(':');
      const no=parse(0,depth+1);
      left=v=>cond(v)?yes(v):no(v);
    }
    return left;
  }
  const fn=parse();
  if(at!==tokens.length)throw Error('Trailing tokens');
  cache.set(source,fn);
  return fn;
}
export function value(x,v,fallback=0){
  if(typeof x==='number')return x;
  if(typeof x!=='string')return fallback;
  try{
    const result=compile(x)(v);
    if(Number.isFinite(result))return result;
  }catch{cache.set(x,()=>NaN)}
  return fallback;
}
export function curves(definitions,v){
  for(const [key,curve] of Object.entries(definitions)){

    const t=Math.min(1,Math.max(0,value(curve.input,v)/(value(curve.horizontal_range,v,1)||1)));
    if(curve.type==='bezier_chain'){
      // Bedrock stores values and derivatives, with time as the node key.
      const points=Object.entries(curve.nodes).sort(([a],[b])=>+a-+b);
      const index=points.findIndex(([at])=>+at>=t);
      const name=key.split('.').pop();
      if(index<=0){
        v[name]=value(points.at(index)[1].value,v);
        continue;
      }
      const [a,left]=points[index-1], [b,right]=points[index];
      const dt=b-a, f=(t-a)/dt, u=1-f;
      v[name]=(1+2*f)*u*u*value(left.value,v)+(1+2*u)*f*f*value(right.value,v)
        +dt*f*u*(u*value(left.slope,v)-f*value(right.slope,v));
      continue;
    }
    if(!Array.isArray(curve.nodes))continue;
    if(curve.type==='catmull_rom' && curve.nodes.length>=4){
      const x=t*(curve.nodes.length-3),i=Math.min(Math.floor(x),curve.nodes.length-4),f=x-i;
      const [a,b,c,d]=curve.nodes.slice(i,i+4).map(n=>value(n,v));
      v[key.split('.').pop()]=b+.5*f*(c-a+f*(2*a-5*b+4*c-d+f*(3*(b-c)+d-a)));
      continue;
    }
    const x=t*(curve.nodes.length-1),i=Math.floor(x),a=value(curve.nodes[i],v);
    v[key.split('.').pop()]=a+(value(curve.nodes[Math.ceil(x)],v)-a)*(x-i);
  }
}
