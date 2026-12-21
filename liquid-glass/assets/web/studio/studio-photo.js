// The live image changes parents twice. Its pixels are never cross-faded.
const captionSprings=new WeakMap();
function photoCaptions(box,progress,reset=false){
  const set=(selector,lag,direction,travel,text=false)=>{
    const u=clip((progress-lag)/(1-lag),0,1.09);
    for(const node of box.querySelectorAll(selector)){
      if(reset){for(const key of ['translate','scale','transform-origin'])node.style.removeProperty(key);continue}
      node.style.translate='0 '+direction*travel*(1-u)+'px';
      if(text){node.style.transformOrigin='0 100%';node.style.scale=String(u)}
      else node.style.scale=String(.76+.24*u)
    }
  };
  const shade=box.querySelector('.shade');
  if(shade)shade.style.scale=reset?'':'1 '+clip(progress);
  if(box.classList.contains('photoTop'))box.style.setProperty('--foot',reset?'1':clip(progress));
  set('.heroTop,.photoTools,.cardTop',.12,-1,92);
  set('.heroFoot',.19,1,135);
  set('.heroText .place,.imagebox>.place,.photoTop>.place',.025,1,23,true);
  set('.heroText h1',.09,1,30,true)
}
function returnCaptions(box,start){
  function finish(){
    photoCaptions(box,1,true);box.classList.remove('photoReturning');captionSprings.delete(box);
    if(box.isConnected)box.querySelectorAll('.optic').forEach(refract)
  }
  if(!S.motion){finish();return}
  box.classList.add('photoReturning');
  const state={progress:start,live:true};captionSprings.set(box,state);
  const render=t=>{if(state.live){state.progress=t;photoCaptions(box,t)}};
  render(start);
  const settle=spring(start,render,375,27,.001);
  settle(1,()=>{
    if(!state.live)return;
    finish()
  })
}
function showImage(src,s){
  if(viewer.open||!src||!src.naturalWidth||!s||dlg.dataset.closing)return;
  const box=src.parentElement,rw=src.naturalWidth,rh=src.naturalHeight;
  const pos=(parseFloat(src.style.getPropertyValue('--pos'))||50)/100;
  const baseStyle=src.style.cssText,prior=captionSprings.get(box);
  let captionLevel=prior?.progress??1;
  if(prior){prior.live=false;captionSprings.delete(box);box.classList.remove('photoReturning')}
  const inStory=box.classList.contains('photoTop'),appBars=inStory?[]:[$('head'),host];
  // Keep the layout slot in place. Only its children move to the top layer.
  const labels=box.cloneNode(false);labels.removeAttribute('id');labels.removeAttribute('style');
  labels.classList.add('photoLabels');labels.inert=true;labels.setAttribute('aria-hidden','true');
  for(const running of src.getAnimations())running.cancel();
  viewer.innerHTML=`<div id="photoFlight"></div>
    <div id="vTop"><button class="vglass" aria-label="退出全屏" id="vClose">${icon('x')}</button><span>${place(s)}</span>${bookmark(s)}</div>
    <div id="vBottom"><button class="vglass" id="vFit" aria-pressed="false">${icon('fitPhoto')}查看全图</button>
    <button class="vglass" id="vBack">${icon('down')}返回</button></div>`;
  const frame=$('photoFlight'),top=$('vTop'),bottom=$('vBottom');
  frame.append(src);labels.append(...box.childNodes);frame.append(labels);
  box.classList.add('photoVacancy');viewer.showModal();
  let w,h,a,base,fill,contain,amount=0,fit=0,showAll=false,controls=true,timer,closing=false;
  let pan=0,panY=0;
  function measure(){
    const b=box.getBoundingClientRect(),style=getComputedStyle(box);
    w=viewer.clientWidth;h=viewer.clientHeight;
    const sheet=inStory?dlg.getBoundingClientRect():null;
    const topClip=sheet?Math.max(0,sheet.top-b.top):0;
    const r=sheet?parseFloat(getComputedStyle(dlg).borderTopLeftRadius):parseFloat(style.borderTopLeftRadius);
    a={x:b.left,y:b.top+topClip,w:b.width,h:b.height-topClip,topClip,r:r||0,bottom:inStory?0:r||0};
    base=Math.max(b.width/rw,b.height/rh);fill=Math.max(w/rw,h/rh);contain=Math.min(w/rw,h/rh);
    a.ix=(b.width-rw*base)*.5;a.iy=(b.height-rh*base)*pos-topClip;
    labels.style.top=-topClip+'px'
  }
  function draw(t){
    amount=t;
    const f=clip(t),mix=(a,b)=>a+(b-a)*f;
    const ratio=mix(base,fill+(contain-fill)*fit);
    const fw=mix(a.w,w),fh=mix(a.h,h);
    const dx=(w-rw*fill)*(.5+pan),dy=(h-rh*fill)*(pos+panY);
    const ix=mix(a.ix,dx+( (w-rw*contain)*.5-dx)*fit);
    const iy=mix(a.iy,dy+( (h-rh*contain)*.5-dy)*fit);
    frame.style.width=fw+'px';frame.style.height=fh+'px';
    frame.style.transform=`translate3d(${a.x*(1-f)}px,${a.y*(1-f)}px,0)`;
    frame.style.borderRadius=`${a.r*(1-f)}px ${a.r*(1-f)}px ${a.bottom*(1-f)}px ${a.bottom*(1-f)}px`;
    src.style.transform=`translate3d(${ix}px,${iy}px,0) scale(${ratio})`;
    if(!closing){
      const q=Math.min(captionLevel,1-smooth(0,.31,f));
      if(q>0){labels.style.width=fw+'px';labels.style.height=(fh+a.topClip)+'px'}
      if(q!==captionLevel||f===0){captionLevel=q;photoCaptions(labels,q)}
      labels.hidden=q===0
    }
    appBars.forEach((el,i)=>el.style.translate=`0 ${(i?124:-124)*f}px`)
  }
  measure();
  const fly=spring(0,draw,206,25,.0006,true);
  const fitSpring=spring(0,t=>{if(!closing){fit=clip(t);draw(amount)}},255,30);
  function bars(t){
    top.style.transform=`translateY(${(t-1)*148}%)`;
    bottom.style.transform=`translateY(${(1-t)*148}%)`
  }
  const lift=spring(0,bars,311,23);
  function switchBars(show,auto=false){
    controls=show;clearTimeout(timer);lift(show?1:0);
    if(show&&auto)timer=setTimeout(()=>switchBars(false),2200+scaleTime(450))
  }
  function toggleFit(){
    if(closing)return;
    showAll=!showAll;
    $('vFit').innerHTML=showAll?icon('expand')+'铺满屏幕':icon('fitPhoto')+'查看全图';
    $('vFit').setAttribute('aria-pressed',showAll);
    fitSpring(+showAll);switchBars(true,true)
  }
  function resized(){measure();draw(amount)}
  function exit(pop=false){
    if(closing)return;
    closing=true;viewer.dataset.closing='yes';switchBars(false);measure();
    if(!pop&&history.state?.roamPhoto)history.back();
    fly(0,()=>{
      removeEventListener('resize',resized);
      // Reattach only at the original crop. Captions start their own spring after landing.
      src.style.cssText=baseStyle;
      box.classList.remove('photoVacancy');box.append(src,...labels.childNodes);
      appBars.forEach(el=>el.style.translate='');
      viewer.close();viewer.replaceChildren();viewing=null;delete viewer.dataset.closing;
      if(view==='saved'&&!dlg.open&&!saved(s))renderGrid();
      else returnCaptions(box,captionLevel);
      scheduleNavTone()
    })
  }
  viewing={exit};window.addEventListener('resize',resized);
  try{history.pushState({roamPhoto:s.i+1},'')}catch{}
  bars(0);draw(0);fly(1);switchBars(true,true);
  $('vClose').onclick=$('vBack').onclick=()=>exit();$('vFit').onclick=toggleFit;
  viewer.oncancel=e=>{e.preventDefault();exit()};
  let gesture=null,skip=false;
  viewer.onpointerdown=e=>{
    if(e.target.closest('button')||!e.isPrimary||closing)return;
    skip=false;gesture={id:e.pointerId,x:e.clientX,y:e.clientY,pan,panY};
    viewer.setPointerCapture(e.pointerId)
  };
  viewer.onpointermove=e=>{
    if(!gesture||e.pointerId!==gesture.id||closing)return;
    const dx=e.clientX-gesture.x,dy=e.clientY-gesture.y;
    if(Math.hypot(dx,dy)<7&&!gesture.axis)return;
    if(!gesture.axis)gesture.axis=Math.abs(dy)>Math.abs(dx)?'y':'x';
    skip=true;
    if(!showAll&&amount>.97){
      if(gesture.axis==='x'&&rw*fill>w+1)pan=clip(gesture.pan-dx/(rw*fill-w),-.5,.5);
      if(gesture.axis==='y'&&rh*fill>h+1&&dy<0)panY=clip(gesture.panY-dy/(rh*fill-h),-pos,1-pos);
      draw(amount)
    }
  };
  viewer.onpointerup=e=>{
    if(!gesture||e.pointerId!==gesture.id)return;
    if(gesture.axis!=='x'&&e.clientY-gesture.y>48)exit();
    gesture=null
  };
  viewer.onpointercancel=()=>{gesture=null};
  viewer.onclick=e=>{if(!skip&&!e.target.closest('button')&&!closing)switchBars(!controls)};
  viewer.onkeydown=e=>{if(e.key==='Tab')switchBars(true)}
}
window.addEventListener('popstate',()=>viewing?.exit(true));
