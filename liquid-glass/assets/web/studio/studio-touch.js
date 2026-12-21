// Gesture dimensions and response adapted from prism_ui switch.dart, navigation_dock.dart.
function wireSwitch(btn){
  const key=btn.dataset.sw,thumb=btn.firstChild;
  let start=null,progress=+S[key],lift=0,timer,handled=false;
  function paint(){
    const stretch=Math.sin(Math.PI*clip(progress));
    const width=24+16*lift+10*stretch,height=24+16*lift-2*stretch;
    thumb.style.width=width+'px';thumb.style.height=height+'px';
    thumb.style.transform=`translate3d(${16+20*progress-width/2}px,${16-height/2}px,0)`;
    thumb.style.setProperty('--lift',clip(lift));
    btn.style.setProperty('--position',clip(progress))
  }
  const move=spring(progress,x=>{progress=x;paint()},540,29);
  const raise=spring(0,x=>{lift=x;paint()},775,47);
  function release(value){
    S[key]=!!value;btn.setAttribute('aria-checked',S[key]);tone();move(+value);
    clearTimeout(timer);
    if(S.motion)timer=setTimeout(()=>raise(0),scaleTime(110));else raise(0);
    refreshControls();updateGlass();
    if($('sampleLens'))refract($('sampleLens'))
  }
  paint();
  btn.onpointerdown=e=>{
    if(e.button||!e.isPrimary||btn.disabled)return;
    clearTimeout(timer);handled=false;start={x:e.clientX,t:+S[key]};
    btn.setPointerCapture(e.pointerId);raise(1)
  };
  btn.onpointermove=e=>{
    if(!start||!btn.hasPointerCapture(e.pointerId))return;
    const dx=e.clientX-start.x;
    if(Math.abs(dx)>3)start.drag=true;
    if(start.drag)move(clip(start.t+dx/20),null,true)
  };
  btn.onpointerup=()=>{
    if(!start)return;handled=true;release(start.drag?progress>=.5:!S[key]);start=null
  };
  btn.onlostpointercapture=btn.onpointercancel=()=>{if(start){start=null;move(+S[key]);raise(0)}};
  btn.onclick=e=>{if(!e.detail||!handled){raise(1);release(!S[key])}handled=false};
}
const rubber=(d,L)=>Math.sign(d)*L*(1-1/(1+.55*Math.abs(d)/L));
let held=null,suppress=null;
const followers=new WeakMap();
function follow(el){
  if(followers.has(el))return followers.get(el);
  let dx=0,dy=0;
  function redraw(){
    el.style.translate=dx||dy?`${dx}px ${dy}px`:'';
    if(el.matches('.optic')&&el.classList.contains('menu'))refract(el)
  }
  const x=spring(0,n=>{dx=n;redraw()},311,20.9,.08),y=spring(0,n=>{dy=n;redraw()},311,20.9,.08);
  const f=(a,b,direct)=>{x(a,null,direct);y(b,null,direct)};
  followers.set(el,f);return f
}
document.addEventListener('pointerdown',e=>{
  suppress=null;
  if(e.button||!e.isPrimary||!S.motion||!S.elastic||viewer.open)return;
  const el=e.target.closest('.menu,#nav,#find,#prefs,#sorter,.card,.destination');
  if(!el||el.matches('.card')&&e.target.closest('button')||el.closest('.am-layer'))return;
  held={el,x:e.clientX,y:e.clientY,id:e.pointerId,nav:el===dock,move:follow(el)}
},true);
document.addEventListener('pointermove',e=>{
  if(!held||held.id!==e.pointerId)return;
  const dx=e.clientX-held.x,dy=e.clientY-held.y,{nav,move,el}=held;
  if(!held.drag&&Math.hypot(dx,dy)<7)return;
  if(!held.drag){
    held.drag=true;held.vertical=nav&&Math.abs(dy)>Math.abs(dx);
    if(held.vertical)dock.onpointercancel();
    if(!nav||held.vertical)el.setPointerCapture(e.pointerId)
  }
  if(nav&&!held.vertical){
    const r=dock.getBoundingClientRect();
    move(rubber(e.clientX-clip(e.clientX,r.left,r.right),40),rubber(dy,30),true)
  }else{
    const big=el.matches('.card,.destination');
    move(rubber(dx,big?94:55),rubber(dy,big?82:56),true)
  }
},true);
function dropHeld(e){
  if(!held||e.pointerId!=null&&held.id!==e.pointerId)return;
  const h=held;held=null;
  if(!h.drag)return;
  h.move(0,0,false);
  if(!h.nav||h.vertical)suppress=h.el;
}
for(const name of ['pointerup','pointercancel'])document.addEventListener(name,dropHeld,true);
window.addEventListener('blur',dropHeld);
document.addEventListener('click',e=>{if(suppress&&e.detail){e.preventDefault();e.stopImmediatePropagation();suppress=null}},true);
window.addEventListener('resize',()=>moveOrb(dock.querySelector('.selected')));
tone();render();updateGlass();if(!S.done)populate('guide');
