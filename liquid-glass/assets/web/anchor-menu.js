// GPL-3.0. Web adaptation of prism_ui 56c7cde: popup.dart, goo.dart and motion.dart.
// Geometry is in CSS pixels. The optical material uses CSS in place of a Flutter shader.
(function () {
  'use strict';
  const mix = (a,b,t) => a+(b-a)*t;
  const clamp = (v,lo=0,hi=1) => Math.max(lo,Math.min(hi,v));
  const peak = (t,at,n) => t<=0 ? 0 : (t/at)**n*Math.exp(n*(1-t/at));
  function spring(t,k,z) {
    const w=Math.sqrt(k), d=w*Math.sqrt(1-z*z);
    return 1-Math.exp(-w*z*t)*(Math.cos(d*t)+z*w/d*Math.sin(d*t));
  }
  function bez(x,a,b,c,d) {
    if(x<=0 || x>=1) return clamp(x);
    const f=(t,j,k)=>3*t*(1-t)*((1-t)*j+t*k)+t*t*t;
    let l=0,r=1;
    for(let i=0;i<16;i++){const t=(l+r)/2; if(f(t,a,c)<x)l=t;else r=t}
    return f((l+r)/2,b,d);
  }
  const rect=(x,y,w,h,r)=>({x,y,w,h,r:Math.max(0,Math.min(w/2,h/2,r??Infinity))});
  function opening(t,a,m) {
    const p=t>=.45?1:spring(t,400,.754), u=clamp(p);
    const s=mix(.41*Math.min(a.w,a.h)/m.w,1,p), h=mix(m.w,m.h,p);
    const dy=m.y-a.y, dist=Math.abs(dy);
    const dip=Math.sign(dy)*(Math.min(1,dist/30)*23+.124*dist)*peak(t,.098,3.3);
    const radius=t>=.45?24:24+.48*m.w*(1-spring(Math.max(0,t-.07),324,.75));
    const plate=rect(mix(a.x,m.x,p),mix(a.y,m.y,p)+dip,
      m.w*s+Math.max(0,a.w-a.h)*(1-u),h*s+Math.max(0,a.h-a.w)*(1-u),
      Math.min(h/2,radius)*s);
    const inset=Math.max(a.w,a.h)/8+36;
    const target=(x,y,w)=>Math.min(m.w,m.h)<=2*inset?y:clamp(mix(x,y,.25),y-w/2+inset,y+w/2-inset);
    const drop=rect(mix(a.x,target(a.x,m.x,m.w),p),mix(a.y,target(a.y,m.y,m.h),p),
      a.w*(1-.75*p),a.h*(1-.75*p));
    const under=clamp(u/.25);
    return {plate,drop,blend:28,opacity:u,scale:plate.w/m.w,
      blur:t>=.45?0:Math.hypot(4*(1-u),1.9*peak(t,.069,2.1)),
      glyph:1-under,glyphBlur:4*under};
  }
  function closing(t,a,m,start) {
    const f=start?.plate??m;
    const b=start?.drop??rect(mix(a.x,f.x,.25),mix(a.y,f.y,.25),a.w*.25,a.h*.25);
    const ring=1-bez((t-.4)/.1,.42,0,1,1);
    const p=1+(spring(t,165,.8)-1)*ring, dy=f.y-a.y;
    const dip=Math.min(.21*Math.abs(dy),22)*peak(t,.072,2.4);
    const lift=Math.min(.25*Math.abs(dy),19)*peak(t,.176,4.9);
    const s=mix(1,.41*Math.min(a.w,a.h)/Math.max(f.w,f.h),p);
    const plate=rect(mix(f.x,a.x,p),mix(f.y,a.y,p)+Math.sign(dy)*dip*ring,
      f.w*s+Math.max(0,a.w-a.h)*clamp(p),mix(f.h,f.w,p)*s+Math.max(0,a.h-a.w)*clamp(p),
      mix(f.r,f.w/2,p)*s);
    const drop=rect(mix(b.x,a.x,p),mix(b.y,a.y,p)-Math.sign(dy)*lift*ring,mix(b.w,a.w,p),mix(b.h,a.h,p));
    const opacity=(start?.opacity??1)*(1-bez(t/.1,0,0,.58,1));
    return {plate,drop,blend:28*clamp(t/.05)*(1-bez((t-.3)/.15,.42,0,.58,1)),
      opacity,scale:Math.min(plate.w/m.w,plate.h/m.h),blur:8*(1-opacity),
      glyph:.2+.8*bez(t/.47,.25,.1,.25,1),glyphBlur:0};
  }
  function distance(q,x,y) {
    const i=Math.abs(x-q.x)-q.w/2+q.r,j=Math.abs(y-q.y)-q.h/2+q.r;
    return Math.hypot(Math.max(i,0),Math.max(j,0))+Math.min(Math.max(i,j),0)-q.r;
  }
  function rounded({x,y,w,h,r}) {
    const l=x-w/2,t=y-h/2,R=x+w/2,B=y+h/2,A='A'+r+' '+r+' 0 0 1 ';
    return 'M'+(l+r)+' '+t+'H'+(R-r)+A+R+' '+(t+r)+'V'+(B-r)+A+(R-r)+' '+B+'H'+(l+r)+A+l+' '+(B-r)+'V'+(t+r)+A+(l+r)+' '+t+'Z';
  }
  // Two rounded shapes plus the smooth connection traced from the droplet center.
  function outline(a,b,k) {
    const path=rounded(a)+rounded(b);
    if(k<.01 || distance(a,b.x,b.y)<-k-Math.hypot(b.w,b.h)/2)return path;
    let bridge='';
    for(let i=0;i<128;i++) {
      const x=Math.cos(i*Math.PI/64),y=Math.sin(i*Math.PI/64);
      let r=0;
      for(let j=0;j<48;j++) {
        const X=b.x+r*x,Y=b.y+r*y,d=distance(a,X,Y);
        if(d < -k) break;
        const e=distance(b,X,Y),h=clamp(.5+.5*(e-d)/k);
        const q=mix(e,d,h)-k*h*(1-h);
        if(q>=-.05)break;
        r+=Math.max(.15,Math.min(-q,d+k));
      }
      bridge+=(i?'L':'M')+(b.x+r*x).toFixed(2)+' '+(b.y+r*y).toFixed(2);
    }
    return path+bridge+'Z';
  }

  class AnchorMenu {
    constructor(button,menu,{onPick=()=>{},onFrame=()=>{},speed=()=>1}={}) {
      this.button=button;this.menu=menu;this.onPick=onPick;this.onFrame=onFrame;
      this.speed=speed;this.state='closed';this.raf=0;
      this.layer=document.createElement('div');
      this.layer.className='am-layer';this.layer.hidden=true;
      this.layer.innerHTML='<div class="am-shadow"></div><div class="am-glass"></div><div class="am-clip"></div><div class="am-glyph" aria-hidden="true"></div>';
      this.glass=this.layer.querySelector('.am-glass');
      this.clip=this.layer.querySelector('.am-clip');
      this.glyph=this.layer.querySelector('.am-glyph');
      this.clip.append(menu);document.body.append(this.layer);
      menu.hidden=false;menu.setAttribute('role','menu');
      button.setAttribute('aria-haspopup','menu');button.setAttribute('aria-expanded','false');
      if(menu.id)button.setAttribute('aria-controls',menu.id);
      this.options=[...menu.querySelectorAll('button')];
      for(const item of this.options) {if(!item.hasAttribute('role'))item.setAttribute('role','menuitem');item.tabIndex=-1}
      this.listen=new AbortController();
      const listen=(node,event,fn)=>node.addEventListener(event,fn,{signal:this.listen.signal});
      listen(button,'click',()=>this.open());
      listen(button,'keydown',e=>{if(e.key==='ArrowDown'){e.preventDefault();this.open()}});
      listen(this.layer,'click',e=>{
        const item=e.target.closest('button');
        if(item&&menu.contains(item))this.close(item);
        else if(!menu.contains(e.target))this.close();
      });
      listen(document,'keydown',e=>{
        if(this.state==='closed'||this.state==='closing')return;
        if(e.key==='Escape'){e.preventDefault();this.close();return}
        if(['Tab','ArrowDown','ArrowUp','Home','End'].includes(e.key)){
          e.preventDefault();const list=this.options.filter(o=>!o.disabled);if(!list.length)return;
          const i=list.indexOf(document.activeElement);
          const j=e.key==='Home'?0:e.key==='End'?list.length-1:(i+(e.key==='ArrowUp'||e.shiftKey?-1:1)+list.length)%list.length;
          list[j].focus({preventScroll:true});
        }
      });
      listen(window,'resize',()=>{if(this.state!=='closed')this.reset()});
      // An earlier scroll event can arrive after setup has measured the new position.
      listen(window,'scroll',()=>{
        if(this.state!=='closed'&&(window.scrollX!==this.originX||window.scrollY!==this.originY))this.reset();
      });
    }
    setup(){
      this.originX=window.scrollX;this.originY=window.scrollY;
      const a=this.button.getBoundingClientRect(),w=this.menu.offsetWidth,h=this.menu.offsetHeight;
      this.a=rect(a.left+a.width/2,a.top+a.height/2,a.width,a.height);
      const x=clamp(a.right-w,16,Math.max(16,innerWidth-w-16)), y=clamp(a.top-8,Math.max(0,Math.min(16,a.top-8)),Math.max(0,innerHeight-h-16));
      this.m=rect(x+w/2,y+h/2,w,h,24);
      const ghost=this.button.cloneNode(true);ghost.removeAttribute('id');ghost.removeAttribute('aria-controls');ghost.tabIndex=-1;
      ghost.style.width=a.width+'px';ghost.style.height=a.height+'px';ghost.style.background='transparent';ghost.style.boxShadow='none';
      this.glyph.replaceChildren(ghost);
    }
    draw(f,t){
      const {drop:b,plate:p}=f;
      this.glass.style.clipPath='path("'+outline(p,b,f.blend)+'")';
      this.glass.previousElementSibling.style.setProperty('--am-path',this.glass.style.clipPath);
      this.clip.style.clipPath='path("'+rounded(p)+'")';
      this.menu.style.transform='translate('+(p.x-this.m.w/2)+'px,'+(p.y-this.m.h/2)+'px) scale('+f.scale+')';
      this.menu.style.opacity=f.opacity;this.menu.style.filter=f.blur<.1?'none':'blur('+f.blur+'px)';
      this.glyph.style.transform='translate('+(b.x-this.a.w/2)+'px,'+(b.y-this.a.h/2)+'px) scale('+b.w/this.a.w+','+b.h/this.a.h+')';
      this.glyph.style.opacity=f.glyph;this.glyph.style.filter='blur('+f.glyphBlur+'px)';
      this.last=f;this.onFrame(this.state,t);
    }
    animate(duration,draw,done){
      cancelAnimationFrame(this.raf);
      const rate=Math.max(.05,Number(this.speed())||1),start=performance.now();
      const tick=now=>{
        const t=matchMedia('(prefers-reduced-motion: reduce)').matches?duration:clamp((now-start)*rate,0,duration);
        draw(t/1000);
        if(t<duration)this.raf=requestAnimationFrame(tick);else done();
      };
      tick(start);
    }
    open(){
      if(this.state!=='closed')return;
      this.state='opening';this.layer.hidden=false;this.setup();this.button.style.opacity='0';
      this.button.setAttribute('aria-expanded','true');
      this.animate(450,t=>this.draw(opening(t,this.a,this.m),t),()=>{
        this.state='open';this.onFrame('open',.45);
        if(!this.menu.contains(document.activeElement))this.options.find(o=>!o.disabled)?.focus({preventScroll:true});
      });
    }
    close(choice){
      if(this.state==='closed'||this.state==='closing')return;
      const from=this.state==='opening'?this.last:null;this.state='closing';
      this.animate(500,t=>this.draw(closing(t,this.a,this.m,from),t),()=>{
        this.reset();this.button.focus({preventScroll:true});
        if(choice)this.onPick(choice.dataset.value??choice.textContent.trim(),choice);
      });
    }
    reset(){
      cancelAnimationFrame(this.raf);
      this.state='closed';this.button.style.opacity='';this.button.setAttribute('aria-expanded','false');
      this.layer.hidden=true;this.glyph.replaceChildren();this.onFrame('closed',.5);
    }
    destroy(){this.reset();this.listen.abort();this.menu.hidden=true;this.button.after(this.menu);this.layer.remove()}
  }
  window.AnchorMenu=AnchorMenu;
})();
