/* Adapted for Canvas/SVG from AndroidLiquidGlass 2.0.2 Shaders.kt.
 * Copyright 2025 Kyant. Apache License 2.0. See the included source notes.
 * Photo controls use seven spectral samples. Sticky controls use a displacement texture.
 */
const systemMotion=matchMedia('(prefers-reduced-motion: reduce)');
const clip=(v,a=0,b=1)=>Math.max(a,Math.min(b,v));
const defaults={glass:true,disp:true,strength:24,speed:1,motion:!systemMotion.matches,elastic:true,mode:'expand',theme:'system',accent:'#1268e9',custom:'both',spacing:1,done:false};
const S={...defaults};
const reduceMotion={get matches(){return !S.motion}};
try{Object.assign(S,JSON.parse(localStorage.getItem('roam-studio-2')||'{}'))}catch{}
const scaleTime=ms=>reduceMotion.matches?1:ms/S.speed;
const opticsCache=new Map;
function opticalField(w,h,depth,dpr,radius=Infinity){
  const key=[w,h,depth,dpr,radius].join(':');if(opticsCache.has(key))return opticsCache.get(key);
  const a=w/2,b=h/2,r=Math.min(a,b,radius),out=new Float32Array(w*h*4);
  for(let y=0,j=0;y<h;y++)for(let x=0;x<w;x++,j+=4){
    const X=x+.5-a,Y=y+.5-b,qx=Math.abs(X)-a+r,qy=Math.abs(Y)-b+r;
    const dx=Math.max(0,qx),dy=Math.max(0,qy),len=Math.hypot(dx,dy);
    const sd=len-r+Math.min(0,Math.max(qx,qy));
    if(sd>0||-sd>=depth*dpr)continue;
    const gr=Math.min(a,b,1.5*r),gx=Math.max(0,Math.abs(X)-a+gr),gy=Math.max(0,Math.abs(Y)-b+gr),gl=Math.hypot(gx,gy);
    const nx=Math.sign(X)*gx/(gl||1),ny=Math.sign(Y)*gy/(gl||1);
    const z=clip(1+sd/(depth*dpr)),d=-(1-Math.sqrt(1-z*z))*dpr;
    out[j]=nx*d;out[j+1]=ny*d;out[j+2]=X*Y/(a*b);
    out[j+3]=Math.abs(nx+ny)*Math.SQRT1_2*clip(1+sd/(1.4*dpr));
  }
  if(opticsCache.size>36)opticsCache.clear();opticsCache.set(key,out);return out
}
const scratch=document.createElement('canvas'),srcCtx=scratch.getContext('2d',{willReadFrequently:true});
function refract(btn){if(btn.closest('.photoReturning,.photoLabels'))return;
  if(!S.glass||!btn.isConnected||!btn.offsetWidth)return;
  const area=btn.closest('.hero,.imagebox,.photoTop');if(!area)return;
  const image=area.querySelector('img.pic');if(!image?.naturalWidth)return;
  const a=area.getBoundingClientRect(),b=btn.getBoundingClientRect();
  const dpr=Math.min(2,devicePixelRatio),w=Math.round(b.width*dpr),h=Math.round(b.height*dpr);
  if(w<1||h<1)return;
  const k=Math.max(a.width/image.naturalWidth,a.height/image.naturalHeight);
  const iw=image.naturalWidth*k,ih=image.naturalHeight*k;
  const oy=(a.height-ih)*(parseFloat(image.style.getPropertyValue('--pos'))||50)/100;
  let cvs=btn.querySelector('canvas');if(!cvs){cvs=document.createElement('canvas');cvs.setAttribute('aria-hidden','true');btn.prepend(cvs)}
  cvs.width=w;cvs.height=h;
  const pad=Math.ceil(12*dpr),W=w+2*pad,H=h+2*pad;scratch.width=W;scratch.height=H;
  srcCtx.filter='saturate(150%) blur('+(2*dpr)+'px)';
  srcCtx.drawImage(image,pad+(a.left-b.left+(a.width-iw)/2)*dpr,pad+(a.top-b.top+oy)*dpr,iw*dpr,ih*dpr);
  const pixels=srcCtx.getImageData(0,0,W,H).data,dst=cvs.getContext('2d'),target=dst.createImageData(w,h),v=target.data,F=opticalField(w,h,12,dpr);
  const idx=(x,y)=>4*(clip(Math.round(y)+pad,0,H-1)*W+clip(Math.round(x)+pad,0,W-1));
  for(let y=0,j=0;y<h;y++)for(let x=0;x<w;x++,j+=4){
    const dx=F[j]*S.strength,dy=F[j+1]*S.strength,z=S.disp?F[j+2]:0;
    const X=x+dx,Y=y+dy,red=idx(X+dx*z,Y+dy*z),orange=idx(X+dx*z*2/3,Y+dy*z*2/3),yellow=idx(X+dx*z/3,Y+dy*z/3),green=idx(X,Y),cyan=idx(X-dx*z/3,Y-dy*z/3),blue=idx(X-dx*z*2/3,Y-dy*z*2/3),violet=idx(X-dx*z,Y-dy*z);
    const light=F[j+3]*112;
    v[j]=(pixels[red]+pixels[orange]+pixels[yellow]+pixels[violet]*.5)/3.5+light;
    v[j+1]=(pixels[orange+1]*.5+pixels[yellow+1]+pixels[green+1]+pixels[cyan+1])/3.5+light;
    v[j+2]=(pixels[cyan+2]+pixels[blue+2]+pixels[violet+2])/3+light;
    v[j+3]=212
  }
  dst.putImageData(target,0,0)
}
function smooth(a,b,t){
  const f=clip((t-a)/(b-a));return f*f*(3-2*f)
}
// Sample the photo once, then refract it against the changing union of drop and panel.
// The texture extends past the resting menu, including its bounce and return path.
function movingGlass(image,pane,a,q){
  const left=Math.floor(Math.min(q.x-q.w/2,a.x-a.w/2)-28),top=Math.floor(Math.min(q.y-q.h/2,a.y-a.h/2)-36);
  const w=Math.ceil(Math.max(q.x+q.w/2,a.x+a.w/2)-left+28),h=Math.ceil(Math.max(q.y+q.h/2,a.y+a.h/2)-top+40);
  const src=image.getBoundingClientRect(),k=Math.max(src.width/image.naturalWidth,src.height/image.naturalHeight);
  const iw=image.naturalWidth*k,ih=image.naturalHeight*k,pos=(parseFloat(image.style.getPropertyValue('--pos'))||50)/100;
  const canvas=document.createElement('canvas');
  canvas.width=w;canvas.height=h;canvas.style.left=left+'px';canvas.style.top=top+'px';
  pane.append(canvas);
  const ctx=canvas.getContext('2d',{willReadFrequently:true});
  ctx.filter='saturate(150%) blur(2.15px)';
  ctx.drawImage(image,src.left-left+(src.width-iw)/2,src.top-top+(src.height-ih)*pos,iw,ih);
  const source=ctx.getImageData(0,0,w,h).data,out=ctx.createImageData(w,h),pixels=out.data;
  const dist=(p,x,y)=>{
    const dx=Math.abs(x-p.x)-p.w/2+p.r,dy=Math.abs(y-p.y)-p.h/2+p.r;
    return (dx>0&&dy>0?Math.sqrt(dx*dx+dy*dy):Math.max(dx,dy))-p.r
  };
  const field=new Float32Array(w*h);
  const sample=(x,y,c)=>{
    const X=x|0,Y=y|0,i=(Y*w+X)*4+c,u=x-X,v=y-Y,j=i+w*4;
    return (source[i]*(1-u)+source[i+4]*u)*(1-v)+(source[j]*(1-u)+source[j+4]*u)*v
  };
  return ({plate:p,drop:b,blend},u)=>{
    const pad=5+blend*.26;
    const x0=Math.max(2,Math.floor(Math.min(p.x-p.w/2,b.x-b.w/2)-left-pad));
    const y0=Math.max(2,Math.floor(Math.min(p.y-p.h/2,b.y-b.h/2)-top-pad));
    const x1=Math.min(w-2,Math.ceil(Math.max(p.x+p.w/2,b.x+b.w/2)-left+pad));
    const y1=Math.min(h-2,Math.ceil(Math.max(p.y+p.h/2,b.y+b.h/2)-top+pad));
    const inv=blend>0 ? .25/blend : 0;
    for(let y=y0-1;y<=y1;y++)for(let x=x0-1,i=y*w+x;x<=x1;x++,i++){
      const X=x+left+.5,Y=y+top+.5,d=dist(p,X,Y),e=dist(b,X,Y),s=Math.max(0,blend-Math.abs(d-e));
      field[i]=Math.min(d,e)-s*s*inv
    }
    const amount=S.strength*(.55-.17*u),zoom=.045*S.strength/24,edge=12+2*u;
    for(let y=y0;y<y1;y++)for(let x=x0,i=y*w+x0;x<x1;x++,i++){
      const sd=field[i];if(sd>3)continue;
      const t=clip(1+sd/edge),d=(Math.sqrt(1-t*t)-1)*amount;
      const nx=.5*(field[i+1]-field[i-1]),ny=.5*(field[i+w]-field[i-w]);
      const X=x+left+.5-p.x,Y=y+top+.5-p.y;
      const dx=d*nx-X*zoom,dy=d*ny-Y*zoom,z=S.disp ? .28*clip(4*X*Y/(p.w*p.h),-1,1) : 0;
      const r=sample(x+dx*(1+z),y+dy*(1+z),0),g=sample(x+dx,y+dy,1),bl=sample(x+dx*(1-z),y+dy*(1-z),2);
      const lum=(.213*r+.715*g+.072*bl)/196,gain=.95/(1+lum*lum*.72*u);
      const shine=clip(1+sd/1.4)*Math.abs(nx+ny)*65+15*Math.pow(clip(.5-Y/p.h),3)+(1-u)*23;
      const j=4*i;
      pixels[j]=r*gain+shine+3;pixels[j+1]=g*gain+shine+7;pixels[j+2]=bl*gain+shine+12;pixels[j+3]=255
    }
    ctx.putImageData(out,0,0,x0,y0,x1-x0,y1-y0)
  }
}
function menuGlass(m){
  const setup=m.setup.bind(m),draw=m.draw.bind(m),reset=m.reset.bind(m);
  const pane=m.glass,shadow=pane.previousElementSibling,btn=m.button;
  let paint=null,pressed,from,closing=false;
  const mix=(a,b,t)=>a+(b-a)*t;
  const morph=(a,b,t)=>({x:mix(a.x,b.x,t),y:mix(a.y,b.y,t),w:mix(a.w,b.w,t),h:mix(a.h,b.h,t),r:mix(a.r,b.r,t)});
  m.setup=()=>{
    const r=btn.getBoundingClientRect();
    pressed={x:r.left+r.width/2,y:r.top+r.height/2,w:r.width,h:r.height,r:Math.min(r.width,r.height)/2};
    const glow=getComputedStyle(btn,'::after').opacity;
    // Measure the unpressed trigger separately, so hover/press never changes the return target.
    btn.classList.add('inFlight');
    setup();
    const ghost=m.glyph.firstElementChild;
    ghost.querySelector('canvas')?.remove();
    ghost.className='menuMark';
    ghost.style.transform='none';
    const hero=btn.closest('.hero'),image=hero?.querySelector('.pic'),area=hero?.getBoundingClientRect(),q=m.m;
    if(S.glass&&image?.naturalWidth&&q.x-q.w/2>=area.left&&q.y-q.h/2>=area.top&&q.x+q.w/2<=area.right&&q.y+q.h/2<=area.bottom){
      paint=movingGlass(image,pane,m.a,q)
    }
    m.layer.classList.toggle('photoMenu',!!paint);
    m.layer.classList.toggle('lightMark',btn.classList.contains('optic'));
    btn.style.setProperty('--start-glow',glow);
    closing=false;from=null
  };
  m.draw=(raw,t)=>{
    const close=m.state==='closing',a=m.a,q=m.m;
    if(close&&!closing){closing=true;from=m.last}
    const seed=.41*Math.min(a.w,a.h)+Math.max(0,a.w-a.h);
    const settle=close?0:smooth(.31,.45,t);
    const f={...raw,plate:morph(raw.plate,q,settle)};
    const grow=close?(from?.grow||0)*(1-smooth(0,.095,t)):1-smooth(0,.095,t);
    const anchor=morph(a,pressed,close?0:grow);
    const b=raw.drop;
    f.drop={x:b.x+anchor.x-a.x,y:b.y+anchor.y-a.y,w:b.w*anchor.w/a.w,h:b.h*anchor.h/a.h,r:b.r*anchor.r/a.r};
    f.grow=grow;
    if(close&&from){
      // Preserve the exact last outline even if close lands before the first spring settles.
      const join=1-smooth(0,.018,t);
      f.drop=morph(f.drop,from.drop,join);
      f.plate=morph(f.plate,from.plate,join)
    }
    const u=mix(clip((f.plate.w-seed)/(q.w-seed)),1,settle);
    f.blend=28*smooth(.005,.24,u);
    // A single silhouette spans both directions. Dots and rows follow its size.
    f.glyph=1-smooth(.12,.51,u);
    f.glyphBlur=(1-f.glyph)*1.2;
    f.opacity=smooth(.27,.91,u);
    // Keep the first and last rows inside the round corners until they relax.
    const inset=.25*f.plate.w*smooth(.22,.5,f.plate.r/f.plate.w);
    f.scale=(f.plate.w-inset*.78)/q.w;
    f.blur=2.5*(1-f.opacity);
    const material=smooth(0,.073,u);
    const skin=paint?1-smooth(.062,.125,u):1-material;
    if(skin>0){
      const dx=f.drop.x-a.x,dy=f.drop.y-a.y;
      btn.style.transform='translate('+dx+'px,'+dy+'px) scale('+(f.drop.w/a.w)+','+(f.drop.h/a.h)+')';
      btn.style.setProperty('--glow',grow*(1-material));
    }
    btn.style.opacity=skin;
    draw(f,t);
    // Once the silhouette is entirely the button, let its own SVG travel with it.
    // This avoids a sub-pixel alignment change when the fixed overlay is removed.
    const onButton=material===0;
    btn.classList.toggle('carryMark',onButton);
    if(onButton)m.glyph.style.opacity=0;
    pane.style.opacity=material;
    shadow.style.opacity=material;
    if(paint&&material>0)paint(f,smooth(.02,.84,u))
  };
  m.reset=()=>{
    reset();pane.replaceChildren();paint=from=null;
    btn.classList.remove('inFlight','carryMark');btn.style.removeProperty('transform');
    btn.style.removeProperty('--glow');btn.style.removeProperty('--start-glow')
  }
}

const visible=new IntersectionObserver(rows=>rows.forEach(r=>{if(r.isIntersecting)refract(r.target)}),{rootMargin:'130px'});
const registered=new WeakSet();
function paintLenses(){
  document.querySelectorAll('.optic').forEach(x=>{
    if(x.closest('.am-glyph'))return;
    if(!registered.has(x)){registered.add(x);visible.observe(x)}
    const r=x.getBoundingClientRect();if(r.bottom>-100&&r.top<innerHeight+100)refract(x)
  });
}
document.addEventListener('load',e=>{if(e.target.matches?.('img.pic'))e.target.parentElement.querySelectorAll('.optic').forEach(el=>refract(el))},true);
// One stationary glass surface. The tab icons and labels have no background.
function lensFilter(id,w,h,depth,strength,split){
  const cv=document.createElement('canvas');cv.width=w;cv.height=h;
  const ctx=cv.getContext('2d'),pic=ctx.createImageData(w,h),F=opticalField(w,h,depth,1);
  const channels=split?[1,0,-1]:[0];
  let stages='';
  for(const [i,ch] of channels.entries()){
    for(let j=0;j<F.length;j+=4){
      const rate=124*(1+ch*F[j+2]*.09);
      pic.data[j]=128+F[j]*rate;pic.data[j+1]=128+F[j+1]*rate;pic.data[j+3]=255;
    }
    ctx.putImageData(pic,0,0);
    stages+='<feImage href="'+cv.toDataURL()+'" x="0" y="0" width="100%" height="100%" preserveAspectRatio="none" result="map"/>'+
      '<feDisplacementMap in="SourceGraphic" in2="map" scale="'+strength*2+'" xChannelSelector="R" yChannelSelector="G"/>';
    if(split){
      const mask=[0,1,2].map(n=>n===i?1:0);
      stages+='<feColorMatrix values="'+mask[0]+' 0 0 0 0 0 '+mask[1]+' 0 0 0 0 0 '+mask[2]+' 0 0 0 0 0 1 0" result="c'+i+'"/>';
    }
  }
  if(split)stages+='<feBlend in="c0" in2="c1" mode="screen" result="mix"/><feBlend in="mix" in2="c2" mode="screen"/>';
  return '<filter id="'+id+'" x="0" y="0" width="100%" height="100%" color-interpolation-filters="sRGB">'+stages+'</filter>'
}
function navFilter(){
  const nav=document.querySelector('#nav'),defs=document.getElementById('filters');
  const active=S.glass&&S.strength>0&&CSS.supports('backdrop-filter','url(#navLens)');
  nav.classList.toggle('refracting',active);
  scheduleNavTone();
  if(!active){defs.replaceChildren();return}
  defs.innerHTML=lensFilter('navLens',nav.offsetWidth,nav.offsetHeight,14,14*S.strength/24,S.disp)+lensFilter('roundLens',48,48,10,12*S.strength/24,S.disp)+lensFilter('dockLens',70,44,11,11*S.strength/24,S.disp);
}
function updateGlass(){tone();
  document.body.classList.toggle('noGlass',!S.glass);
  document.documentElement.style.setProperty('--speed',1/S.speed);
  const revision=[S.strength,S.disp,S.glass,dock.offsetWidth,dock.offsetHeight,innerWidth,innerHeight,devicePixelRatio].join('/');
  if(revision!==updateGlass.revision){updateGlass.revision=revision;navFilter();paintLenses()}
  else scheduleNavTone();
  try{localStorage.setItem('roam-studio-2',JSON.stringify(S))}catch{}
}
let press=null;
function highlight(e){
  if(!press||press.id!==e.pointerId)return;
  const {el,rect:r,x,y}=press,dx=e.clientX-x,dy=e.clientY-y,h=r.height,w=r.width;
  if(!w||!h)return;
  const m=Math.min(w,h),stretch=4/h;
  el.style.setProperty('--px',(e.clientX-r.left)+'px');el.style.setProperty('--py',(e.clientY-r.top)+'px');
  el.style.setProperty('--bx',m*Math.tanh(.05*dx/m)+'px');el.style.setProperty('--by',m*Math.tanh(.05*dy/m)+'px');
  el.style.setProperty('--sx',1+stretch+stretch*Math.min(Math.abs(dx)/w,1));el.style.setProperty('--sy',1+stretch+stretch*Math.min(Math.abs(dy)/h,1));
}
function release(){
  if(!press)return;
  let {el}=press;el.classList.remove('pressing');
  for(const key of ['--bx','--by','--sx','--sy'])el.style.removeProperty(key);
  press=null
}
document.addEventListener('pointerdown',e=>{
  if(reduceMotion.matches)return;
  const el=e.target.closest('button.optic,button.glass,.pill');if(!el)return;
  release();press={el,rect:el.getBoundingClientRect(),x:e.clientX,y:e.clientY,id:e.pointerId};el.classList.add('pressing');highlight(e);
});
document.addEventListener('pointermove',highlight);for(const evt of ['pointerup','pointercancel','blur'])window.addEventListener(evt,release);
function positionLens(rail,instant=false,x=null){
  const el=rail.querySelector('button.selected'),lens=rail.querySelector('.lens');if(!el)return;
  const target=x??el.offsetLeft+el.offsetWidth/2,w=el.offsetWidth;
  const st=rail._physics??={x:target,v:0,s:1,u:0,z:0,d:0,width:w};
  if(!Number.isFinite(target))return;
  cancelAnimationFrame(st.raf);
  function draw(){
    const z=clip(st.z),stretch=clip(st.s,.84,1.24);
    const width=(st.width+26*z)*stretch;
    lens.style.width=width+'px';
    lens.style.transform='translateX('+(st.x-width/2)+'px) scaleY('+((1+.44*z)/Math.pow(stretch,1.07))+')'
  }
  if(instant||reduceMotion.matches){Object.assign(st,{x:target,v:0,s:1,u:0,z:0,d:0,width:w});draw();rail.classList.remove('moving');return}
  rail.classList.add('moving');let before=performance.now();
  function step(now){
    let dt=clip((now-before)*S.speed/1000,0,.05);before=now;
    const n=Math.ceil(dt/.004),h=dt/n;
    for(let i=0;i<n;i++){
      const drag=x!==null;
      st.v+=((drag?500:240.25)*(target-st.x)-(drag?39:26.35)*st.v)*h;st.x+=st.v*h;
      st.d+=(600*((drag||Math.abs(target-st.x)>32?1:0)-st.z)-48*st.d)*h;st.z+=st.d*h;
      st.u+=(162*(1+.00012*Math.abs(st.v)/1.286-st.s)-7.6*st.u)*h;st.s+=st.u*h;
      st.width+=(w-st.width)*20*h
    }
    draw();
    if(Math.abs(st.x-target)>.03||Math.abs(st.v)>.1||Math.abs(st.z-(x===null?0:1))>.002||Math.abs(st.s-1)>.002||Math.abs(st.u)>.02||Math.abs(st.width-w)>.1)st.raf=requestAnimationFrame(step);
    else if(x===null)positionLens(rail,true)
  }
  st.raf=requestAnimationFrame(step)
}
function attachRail(rail,select){
  let drag=null,block=false;
  const buttons=[...rail.querySelectorAll('button')];
  const choose=btn=>{buttons.forEach(b=>{b.classList.toggle('selected',b===btn);b.setAttribute('aria-pressed',b===btn)});positionLens(rail);select(btn)};
  rail.onclick=e=>{if(block){block=false;return}const b=e.target.closest('button');if(b)choose(b)};
  rail.onpointerdown=e=>{
    block=false;if(e.button!==0)return;
    drag={id:e.pointerId,x:e.clientX};
  };
  rail.onpointermove=e=>{
    if(!drag||drag.id!==e.pointerId)return;
    if(!drag.active&&Math.abs(e.clientX-drag.x)<5)return;
    drag.active=true;rail.setPointerCapture(e.pointerId);
    const bounds=rail.getBoundingClientRect(),x=(e.clientX-bounds.left)*rail.offsetWidth/bounds.width;
    drag.button=buttons.reduce((a,b)=>Math.abs(x-a.offsetLeft-a.offsetWidth/2)<Math.abs(x-b.offsetLeft-b.offsetWidth/2)?a:b);
    positionLens(rail,false,clip(x,buttons[0].offsetWidth/2,rail.offsetWidth-buttons.at(-1).offsetWidth/2))
  };
  rail.onpointerup=()=>{if(drag?.active){block=true;choose(drag.button)}drag=null};rail.onpointercancel=()=>{drag=null;positionLens(rail)};
  positionLens(rail,true)
}

// Measure only the photo boxes, ignoring the animated icons and text.
let pendingNavTone=0;
function scheduleNavTone(){
  if(pendingNavTone)return;
  pendingNavTone=requestAnimationFrame(()=>{
    pendingNavTone=0;
    const r=dock.getBoundingClientRect(),middle=(r.top+r.bottom)*.5;
    let coverage=0;
    if(S.glass)for(const pic of stage.querySelectorAll('.hero,.imagebox,.destination')){
      const b=pic.getBoundingClientRect();
      if(middle<b.top||middle>b.bottom)continue;
      coverage+=Math.max(0,Math.min(b.right,r.right)-Math.max(b.left,r.left));
    }
    dock.classList.toggle('onPhoto',!!dock.closest('#panel')||coverage>r.width*.42)
  })
}
function compactNav(nav,select){
  const tabs=Array.from(nav.querySelectorAll('button'),button=>({button,open:0,v:0}));
  let target=null,frame=0,last=0,drag=null,blockClick=false;
  function draw(tab){
    const {button,open,v}=tab,o=clip(open,0,1.08);
    button.style.setProperty('--open',o);
    button.style.setProperty('--fill',smooth(.24,.72,o));
    button.style.setProperty('--label',smooth(.48,.92,o));
    button.style.setProperty('--pop',reduceMotion.matches?1:1+clip(v*.014,-.07,.14))
  }
  function tick(now){
    const dt=clip((now-last)*S.speed/1000,0,.05),steps=Math.max(1,Math.ceil(dt/.004)),h=dt/steps;
    last=now;
    let moving=false;
    for(const tab of tabs){
      const goal=tab.button===target?1:0;
      for(let i=0;i<steps;i++){
        tab.v+=(510*(goal-tab.open)-31*tab.v)*h;
        tab.open+=tab.v*h
      }
      if(!reduceMotion.matches&&(Math.abs(goal-tab.open)>.0008||Math.abs(tab.v)>.015))moving=true;
      else{tab.open=goal;tab.v=0}
      draw(tab)
    }
    frame=moving?requestAnimationFrame(tick):0
  }
  function expand(button){
    if(button&&!drag?.active)moveOrb(button);
    if(!button||button===target)return;
    const instant=!target||reduceMotion.matches;
    target=button;
    for(const tab of tabs)tab.button.classList.toggle('active',tab.button===button);
    if(instant){cancelAnimationFrame(frame);frame=0;for(const tab of tabs){tab.open=tab.button===target?1:0;tab.v=0;draw(tab)}}
    else if(!frame){last=performance.now();frame=requestAnimationFrame(tick)}
  }
  const current=()=>nav.querySelector('button.selected');
  const cancel=()=>{drag=null;releaseOrb();expand(current())};
  nav.onpointerdown=e=>{
    const b=e.target.closest('button');
    if(!e.isPrimary||e.button!==0||!b)return;
    blockClick=false;
    // Freeze hit regions while the three labels trade space.
    drag={id:e.pointerId,x:e.clientX,button:b,edges:tabs.map(t=>t.button.getBoundingClientRect().right)};
    pressOrb(b,current(),e.clientX);b.setPointerCapture(e.pointerId)
  };
  nav.onpointermove=e=>{
    if(!drag||e.pointerId!==drag.id)return;
    if(!drag.active&&Math.abs(e.clientX-drag.x)<6)return;
    drag.active=true;
    const i=drag.edges.findIndex(right=>e.clientX<right);
    drag.button=tabs[i<0?tabs.length-1:i].button;
    expand(drag.button);moveOrb(drag.button,e.clientX)
  };
  nav.onpointerup=e=>{
    if(!drag||drag.id!==e.pointerId)return;
    const {active,button}=drag;releaseOrb();
    drag=null;
    if(active){blockClick=true;select(button)}
  };
  nav.onpointercancel=nav.onlostpointercapture=()=>{if(drag)cancel()};
  window.addEventListener('blur',cancel);
  nav.onclick=e=>{
    if(blockClick&&e.detail){blockClick=false;return}
    const button=e.target.closest('button');if(button)select(button)
  };
  nav.onkeydown=e=>{
    const index=tabs.findIndex(t=>t.button===e.target);
    if(index<0)return;
    const next={ArrowLeft:(index+tabs.length-1)%tabs.length,ArrowRight:(index+1)%tabs.length,Home:0,End:tabs.length-1}[e.key];
    if(!Number.isInteger(next))return;
    e.preventDefault();tabs[next].button.focus({preventScroll:true});select(tabs[next].button)
  };
  return ()=>{expand(current());scheduleNavTone()}
}
