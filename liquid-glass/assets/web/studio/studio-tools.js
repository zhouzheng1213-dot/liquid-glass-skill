// Keep browser Back inside an open tool, including a nested article or preference.
let toolEntry=null;
function trackTool(el){
  const key=Date.now()+'-'+el.id;
  try{history.pushState({studioTool:key},'');toolEntry={el,key}}catch{}
}
window.addEventListener('popstate',e=>{
  const entry=toolEntry;
  if(!entry||viewer.open||!entry.el.open||e.state?.studioTool===entry.key)return;
  toolEntry=null;
  if(entry.el.dataset.leaving)return;
  if(entry.el===panel){
    if(page!=='prefs')trackTool(panel);
    backPanel()
  }else{
    if(searchHistory)trackTool(dlg);
    closeSheet()
  }
});
// A single surface travels between the real toolbar control and its live dialog.
// The same spring runs in either direction, including an interruption before arrival.
function launchTool(el,source){
  trackTool(el);
  const search=source.id==='find';
  let active=false,closing=false,origin,end,radius,icon,goalIcon,scroll=0,value=0;
  const put=(k,v)=>el.style.setProperty('--tool-'+k,v);
  const props=['x','y','w','h','r','width','scroll','opacity','rows','shift','blur','shade','glass','ink','scale','field','dy','spread'];
  function measure(){
    if(!active)return;
    // Only live content participates in the destination measurement.
    icon.remove();el.classList.remove('unfolding');
    el.scrollTop=scroll;
    const s=source.getBoundingClientRect();
    origin={x:s.left+s.width/2,y:clip(s.top+s.height/2,0,innerHeight),w:s.width,h:s.height};
    end=el.getBoundingClientRect();
    const style=getComputedStyle(el);
    radius=parseFloat(style.borderTopLeftRadius);
    const borders=parseFloat(style.borderLeftWidth)+parseFloat(style.borderRightWidth);
    const dest=search?el.querySelector('.searchBox .i'):el.querySelector('.ptop h2');
    const box=dest?.getBoundingClientRect();
    goalIcon=box?{x:box.left-end.left+(search?box.width/2:12),y:box.top-end.top+box.height/2}:{x:36,y:44};
    el.classList.add('unfolding');el.append(icon);
    el.scrollTop=0;put('width',end.width-borders+'px');put('scroll',-scroll+'px');
    draw(value)
  }
  function draw(t){
    value=t;if(!active)return;
    // Ease out subpixel residuals before returning layout to the browser.
    t=1+(t-1)*smooth(.0035,.023,Math.abs(t-1));
    const f=clip(t),mix=(a,b,u)=>a+(b-a)*u;
    // A wide shoulder unfolds first. The lower edge carries more inertia.
    const tx=Math.max(0,t+.32*t*(1-t)),ty=t>0?t*t*(1.55-.55*t):0;
    const squeeze=1+Math.min(0,t)*2.6;
    const w=mix(origin.w,end.width,tx)*squeeze,h=mix(origin.h,end.height,ty)*squeeze;
    const cx=mix(origin.x,end.left+end.width/2,tx)-18*f*(1-f);
    const cy=mix(origin.y,end.top+end.height/2,ty)+54*f*(1-f);
    const x=cx-w/2,y=cy-h/2;
    const rim=mix(Math.min(origin.h,origin.w)/2,radius,smooth(.46,1,f))+15*Math.sin(Math.PI*f);
    put('x',x+'px');put('y',y+'px');put('w',w+'px');put('h',h+'px');
    put('r',Math.min(h/2,rim)+'px');
    const material=smooth(.015,.77,f),ink=smooth(.41,.87,f),reveal=smooth(.55,.955,f);
    const scale=Math.max(.62,(w-2)/(end.width-2));
    put('scale',scale);put('field',smooth(.61,.84,f));
    put('opacity',ink);put('rows',reveal);put('shift',(1-reveal)*19+'px');
    put('blur',10+material*20+'px');put('shade',.065+.155*material);
    put('dy',5+material*23+'px');put('spread',20+material*75+'px');
    put('glass',34+material*49+'%');put('ink',smooth(.78,.97,f));
    el.style.setProperty('--veil',smooth(.12,.95,f));
    const hand=smooth(.08,.69,f);
    const gx=mix(w/2,1+(goalIcon.x-1)*scale,hand),gy=mix(h/2,1+(goalIcon.y-1)*scale,hand);
    const turn=Math.sin(Math.PI*hand);
    icon.style.transform=`translate3d(${gx-12}px,${gy-12}px,0) scale(${mix(1,scale,hand)+.24*turn}) rotate(${(search?-12:19)*turn}deg)`;
    icon.style.opacity=1-smooth(search ? .78 : .27,search ? .97 : .55,f)
  }
  function begin(){
    if(active)return;
    active=true;scroll=el.scrollTop;
    icon=document.createElement('span');icon.className='travelIcon';icon.setAttribute('aria-hidden','true');
    icon.append(source.querySelector('svg').cloneNode(true));
    source.classList.add('toolOrigin');measure();
    addEventListener('resize',measure)
  }
  function endFlight(){
    active=false;removeEventListener('resize',measure);icon?.remove();
    el.classList.remove('unfolding');
    for(const k of props)el.style.removeProperty('--tool-'+k);
    el.scrollTop=scroll
  }
  const move=spring(0,draw,185,21.7,.0022,true);
  function arrived(){
    if(closing)return;
    endFlight();el.style.setProperty('--veil',1)
  }
  function route(target,done){
    closing=target===0;
    if(closing&&toolEntry?.el===el){
      const key=toolEntry.key;toolEntry=null;
      if(history.state?.studioTool===key)history.back()
    }
    if(closing&&active){
      // Preserve both position and velocity. No second layout on a rapid reversal.
      el.classList.add('folding')
    }else if(S.motion){
      value=closing?1:0;begin();
      if(closing)el.classList.add('folding')
    }
    move(target,()=>{
      if(target===1){if(active)arrived();else el.style.setProperty('--veil',1);return}
      if(active)endFlight();
      el.classList.remove('folding');el._tool=null;source.classList.remove('toolOrigin');
      el.style.removeProperty('--veil');done?.()
    })
  }
  el._tool={measure,settle(){if(active&&!closing)move(1,arrived,true)}};
  el._flight=route;route(1)
}
