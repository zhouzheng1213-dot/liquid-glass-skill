const panel=$('panel'),viewer=$('viewer'),host=$('dockHost'),systemDark=matchMedia('(prefers-color-scheme: dark)');
const rootEl=document.documentElement;
function tone(){
  const dark=S.theme==='dark'||S.theme==='system'&&systemDark.matches;
  rootEl.classList.toggle('dark',dark);
  rootEl.classList.toggle('still',!S.motion);
  rootEl.style.setProperty('--accent',S.accent);
  const channel=S.accent.match(/\w\w/g).map(s=>parseInt(s,16)/255).map(c=>c<.04045?c/12.92:((c+.055)/1.055)**2.4);
  const lum=channel[0]*.2126+channel[1]*.7152+channel[2]*.0722;
  rootEl.style.setProperty('--contrast',lum>.18?'#0c1120':'white');
  rootEl.style.setProperty('--blue',dark&&lum<.33?'color-mix(in srgb,var(--accent),white 37%)':!dark&&lum>.32?'color-mix(in srgb,var(--accent),black 42%)':'var(--accent)');
  dock.dataset.mode=S.mode;dock.dataset.custom=S.custom;
  dock.style.setProperty('--spacing',S.spacing);
  if(!S.motion){document.querySelectorAll('.card,.destination,#nav,#find,#prefs,.menu').forEach(el=>el.style.translate='')}
}
systemDark.onchange=()=>{tone();if($('themeNote'))$('themeNote').textContent=themeNote()};
function spring(start,paint,k=311,c=20.9,precision=.0006,stopAtOrigin=false){
  let x=start,v=0,goal=start,id=0,last,finish;
  function frame(now){
    let dt=clip((now-last)*S.speed/1000,0,.06);last=now;
    while(dt>0){const h=Math.min(dt,.004);v+=(k*(goal-x)-c*v)*h;x+=v*h;dt-=h}
    if(!S.motion||(stopAtOrigin&&goal===0&&x<=0)||Math.abs(goal-x)<precision&&Math.abs(v)<precision*19){
      x=goal;v=0;id=0;paint(x,v);const f=finish;finish=null;f?.()
    }else{paint(x,v);id=requestAnimationFrame(frame)}
  }
  return (to,cb,instant=false)=>{
    goal=to;finish=cb;
    if(instant||!S.motion){cancelAnimationFrame(id);x=goal;v=0;id=0;paint(x,v);finish=null;cb?.();return}
    if(!id){last=performance.now();id=requestAnimationFrame(frame)}
  }
}
const orb=dock.querySelector('.orb');
// The leading edge tracks the finger. A second, softer spring carries the trailing edge.
const lensBody={x:0,v:0,tail:0,tv:0,lift:0,lv:0,target:0,grab:0,down:false,ready:false,raf:0,last:0};
function renderOrb(){
  const q=lensBody,elastic=S.motion&&S.elastic;
  const pull=elastic?30*Math.tanh((q.x-q.tail)/29):0;
  const lift=elastic?q.lift:0;
  const reach=35+3*lift;
  // Constrain the two ends separately. At a stop the lens bunches up vertically.
  const left=Math.max(3,q.x-reach-Math.max(0,pull));
  const right=Math.min(dock.clientWidth-3,q.x+reach-Math.min(0,pull));
  const w=right-left,h=clip((44+5*lift)*Math.pow(2*reach/w,.88),34,52);
  const lead=h*.52,trail=lead+Math.abs(pull)*.47;
  const a=pull>0?trail:lead,b=pull>0?lead:trail;
  orb.style.transform='translate3d('+left+'px,'+((dock.clientHeight-h)/2)+'px,0)';
  orb.style.width=w+'px';orb.style.height=h+'px';
  orb.style.borderRadius=a+'px '+b+'px '+b+'px '+a+'px / 50%';
  orb.style.setProperty('--shine-x',(29+pull*.65)+'%');
  orb.style.setProperty('--lift',clip(lift))
}
function orbFrame(now){
  const q=lensBody,lift=+(q.down&&S.elastic&&S.motion);
  let dt=clip((now-q.last)*(q.down?1:S.speed)/1000,0,.06);q.last=now;
  while(dt>0){
    const h=Math.min(dt,.003);
    q.v+=((q.down?4100:600)*(q.target-q.x)-(q.down?108:37)*q.v)*h;q.x+=q.v*h;
    q.tv+=(490*(q.x-q.tail)-28*q.tv)*h;q.tail+=q.tv*h;
    q.lv+=(600*(lift-q.lift)-31*q.lv)*h;q.lift+=q.lv*h;
    dt-=h
  }
  const error=Math.abs(q.x-q.target)+Math.abs(q.x-q.tail)+Math.abs(lift-q.lift)*10;
  if(!S.motion||!q.ready||error<.025&&Math.abs(q.v)+Math.abs(q.tv)+Math.abs(q.lv)*10<.6){
    q.x=q.tail=q.target;q.lift=lift;q.v=q.tv=q.lv=q.raf=0
  }else q.raf=requestAnimationFrame(orbFrame);
  if(q.ready)renderOrb()
}
function wakeOrb(){
  const q=lensBody;
  if(!q.raf){q.last=performance.now();q.raf=requestAnimationFrame(orbFrame)}
}
function pressOrb(b,current,client){
  const q=lensBody;
  if(!q.ready||S.mode!=='orb')return;
  q.grab=b===current?client-dock.getBoundingClientRect().left-(b.offsetLeft+b.offsetWidth/2):0;
  q.down=true;if(S.motion)wakeOrb()
}
function releaseOrb(){
  const q=lensBody;
  if(!q.down)return;
  q.down=false;q.grab=0;if(q.ready&&S.motion)wakeOrb()
}
function moveOrb(b,client){
  const q=lensBody;
  if(!b||S.mode!=='orb'){q.ready=q.down=false;q.grab=0;return}
  const r=dock.getBoundingClientRect(),btn=b.getBoundingClientRect();
  const x=client==null?btn.left+btn.width/2-r.left:client-r.left-q.grab;
  const scale=dock.clientWidth/r.width;
  q.target=clip(x*scale,client==null?38:33,dock.clientWidth-(client==null?38:33));
  if(!q.ready||!S.motion){
    cancelAnimationFrame(q.raf);q.ready=true;q.x=q.tail=q.target;
    q.lift=q.v=q.tv=q.lv=q.raf=0;renderOrb();return
  }
  wakeOrb()
}
function pickDock(key){
  dock.querySelectorAll('button').forEach(b=>{
    const on=b.dataset.view===key;b.classList.toggle('selected',on);b.setAttribute('aria-pressed',on)
  });syncNav()
}
let demoChoice='home';
const syncNav=compactNav(dock,b=>{
  const key=b.dataset.view;
  if(!dock.closest('#panel')){if(view===key&&!country)syncNav();else changeView(key);return}
  demoChoice=key;pickDock(key);
  const s=stories[{home:0,places:1,saved:2}[key]],photo=$('demoPic');
  if(!photo)return;
  photo.src=photos[s.id];$('caption').innerHTML=place(s);
  if(S.motion)photo.animate([{transform:'scale(1.055)'},{transform:'scale(1)'}],{duration:scaleTime(470),easing:'cubic-bezier(.2,.8,.25,1)'})
});
function originate(el,source,enter,done,blend){
  if(enter&&(source===$('find')||source===$('prefs'))){launchTool(el,source);return}
  if(!enter&&el._flight){el._flight(0,done);return}
  const r=el.getBoundingClientRect(),a=source?.isConnected&&source!==document.body?source.getBoundingClientRect():null;
  const x=a?a.left+a.width/2-r.left-r.width/2:0,y=a?a.top+a.height/2-r.top-r.height/2:12;
  const w=a?clip(a.width/r.width,.065,1):.94,h=a?clip(a.height/r.height,.055,1):.94;
  el._flight=spring(0,t=>{
    if(blend)blend(clip(t));
    el.style.transform=`translate3d(${x*(1-t)}px,${y*(1-t)}px,0) scale(${w+(1-w)*t},${h+(1-h)*t})`;
    el.style.opacity=smooth(0,.55,t);el.style.setProperty('--veil',clip(t))
  },410,35);
  el._flight(0,null,true);
  el._flight(enter?1:0,()=>{el.style.transform='';if(el.isConnected&&el.querySelector('.optic'))paintLenses();done?.()})
}
function leaveDialog(el,cb){
  if(el.dataset.leaving)return;
  el.dataset.leaving='1';originate(el,null,false,()=>{
    el.close();el.style.transform='';el.style.opacity='';delete el.dataset.leaving;el._flight=null;cb?.()
  })
}
function panelLink(key,title,subtitle,ico){
  return `<button data-page="${key}" class="entry"><i>${icon(ico)}</i><span>${title}<small>${subtitle}</small></span>${icon('right')}</button>`
}
const modes={expand:'标签展开',orb:'滑动玻璃',custom:'自定义'},themes={light:'浅色',dark:'深色',system:'跟随系统'};
const themeNote=()=>S.theme==='system'?'当前随系统使用'+(systemDark.matches?'深色':'浅色')+'模式。':'已使用'+themes[S.theme]+'模式。';
function segments(k,items){
  return `<div class="segments" data-group="${k}">${Object.entries(items).map(([v,n])=>`<button data-key="${k}" data-val="${v}" aria-pressed="${S[k]==v}">${n}</button>`).join('')}</div>`
}
function toggle(k,title,note){
  return `<div class="control"><span>${title}<small>${note}</small></span><button class="prism" data-sw="${k}" role="switch" aria-label="${title}" aria-checked="${S[k]}"><i></i></button></div>`
}
function range(k,label,min,max,step){
  return `<label class="sliderline">${label}<input type="range" data-range="${k}" min="${min}" max="${max}" step="${step}" value="${S[k]}"><output>${k==='spacing'?Math.round(S[k]*100)+'%':S[k]}</output></label>`
}

