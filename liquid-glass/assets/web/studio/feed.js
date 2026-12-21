const $=id=>document.getElementById(id);
const icon=name=>`<svg aria-hidden="true" class="i"><use href="#${name}"/></svg>`;
const img=s=>`<img class="pic" alt="${s.country} · ${s.place}" style="--pos:${s.y}%" src="${photos[s.id]}">`;
const image=s=>img(s)+'<div class="shade"></div>';
const place=s=>`<span class="place">${icon('pin')}${s.country} · ${s.place}</span>`;
const stage=$('main'),dlg=$('sheet'),dock=$('nav');
let view='home',current=0,category='全部',country='',order='默认排序',pins=[],lastFocus=null;
let toastTimer,menus=[],sheetTimer;
try{pins=JSON.parse(localStorage.getItem('roam-studio-pins')||'[]').filter(i=>stories[i])}catch{}
const saved=s=>pins.includes(s.i);
function toast(str){clearTimeout(toastTimer);$('toast').textContent=str;$('toast').classList.add('visible');toastTimer=setTimeout(()=>$('toast').classList.remove('visible'),2000)}
const more=(s,onHero=false)=>`<button aria-label="更多操作 · ${s.place}" class="${onHero?'optic circle':'plain'} menu" data-story="${s.i}">${icon('more')}</button>`;
const bookmark=s=>`<button class="optic circle ${saved(s)?'saved':''}" aria-label="${saved(s)?'取消收藏':'收藏'} · ${s.place}" aria-pressed="${saved(s)}" data-pin="${s.i}">${icon('save')}</button>`;
function toggleSave(s){
  const on=!saved(s);pins=on?[s.i,...pins]:pins.filter(i=>i!==s.i);
  try{localStorage.setItem('roam-studio-pins',JSON.stringify(pins))}catch{}
  document.querySelectorAll('[data-pin="'+s.i+'"]').forEach(btn=>{
    btn.classList.toggle('saved',on);btn.setAttribute('aria-label',(on?'取消收藏':'收藏')+' · '+s.place);btn.setAttribute('aria-pressed',on);
    if(btn.classList.contains('textSave'))btn.innerHTML=icon('save')+(on?'已收藏':'加入收藏');
    btn.querySelector('svg').animate([{transform:'scale(1)'},{transform:'scale(1.26)',offset:.42},{transform:'scale(.94)',offset:.77},{transform:'scale(1)'}],{duration:scaleTime(350),easing:'ease-in-out'})
  });
  if(!dlg.open&&!viewer.open)toast(on?'已加入收藏':'已取消收藏');
  if(view==='saved'&&!dlg.open&&!viewer.open)renderGrid();
}
function removeMenus(root){
  menus=menus.filter(m=>{if(!root.contains(m.button))return true;m.destroy();m.menu.remove();return false});
  root.querySelectorAll('.optic').forEach(x=>visible.unobserve(x));
}
function popup(btn,choices,handler){
  const menu=document.createElement('div');menu.setAttribute('aria-label',btn.getAttribute('aria-label'));
  menu.innerHTML=choices.map(([i,text,active],n)=>`<button data-value="${n}" ${active===undefined?'':'role="menuitemradio" aria-checked="'+active+'"'}>${icon(i)}${text}</button>`).join('');
  const m=new AnchorMenu(btn,menu,{speed:()=>S.speed,onPick:v=>handler(+v)});menuGlass(m);menus.push(m);return m
}
function addMenus(el){
  el.querySelectorAll('button.menu').forEach(btn=>{
    const s=stories[+btn.dataset.story],m=popup(btn,[['book','阅读手记'],['save',saved(s)?'取消收藏':'加入收藏'],['map','探索'+s.country],['copy','复制摘录']],idx=>{
      if(idx===0)article(s,btn);if(idx===1)toggleSave(s);if(idx===2)changeView('places',s.country);
      if(idx===3)copyStory(s)
    });
    btn.addEventListener('click',()=>{m.options[1].lastChild.textContent=saved(s)?'取消收藏':'加入收藏'},true)
  })
}
async function copyStory(s){
  const summary=`《${s.title}》 · ${s.country}，${s.place}\n${s.p1}`;
  try{await navigator.clipboard.writeText(summary);toast('已复制摘录')}catch{
    sheet('手记摘录',`<p>${summary}</p>`);
    const range=document.createRange();range.selectNodeContents(dlg.querySelector('p'));getSelection().removeAllRanges();getSelection().addRange(range)
  }
}
function changeView(v,placeName=''){
  if(dlg.open)dlg.close();
  view=v;country=placeName;category='全部';order='默认排序';window.scrollTo(0,0);render()
}
function render(){
  removeMenus(stage);
  const title={home:'发现',places:'目的地',saved:'收藏'}[view];
  document.title='漫游志 · '+(country||title);
  dock.querySelectorAll('button').forEach(b=>{b.classList.toggle('selected',b.dataset.view===view);b.setAttribute('aria-pressed',b.dataset.view===view)});
  syncNav();
  if(view==='places'&&!country){
    const countries=[...new Set(stories.map(s=>s.country))];
    stage.innerHTML=`<div class="pageTitle"><h1>目的地</h1><p>从一个地方开始，读一段旅程。</p></div><section class="grid countries">${countries.map(n=>{
      let entries=stories.filter(s=>s.country===n);
      return `<button class="destination" data-country="${n}">${image(entries[0])}<strong>${n}</strong><span class="count">${entries.length} 篇手记</span></button>`
    }).join('')}</section>`;
    stage.querySelectorAll('[data-country]').forEach(b=>b.onclick=()=>changeView('places',b.dataset.country));bringIn(stage.querySelectorAll('.destination'));return
  }
  stage.innerHTML=(view==='home'?'<section class="hero" id="hero" aria-label="编辑精选" aria-roledescription="轮播"></section>':view==='places'?'<button class="back" id="backCountries">'+icon('left')+'全部目的地</button>':'')+
    `<div class="headrow"><h2>${view==='home'?'旅行灵感':view==='places'?country:'我的收藏'}</h2>
    <div class="filters"><div class="rail" id="topics" aria-label="分类"><i class="lens"></i>${topics.map((n,i)=>`<button class="${i?'':'selected'}" aria-pressed="${!i}">${n}</button>`).join('')}</div><button class="glass circle" id="sorter" aria-label="手记排序" title="手记排序">${icon('sort')}</button></div></div><section class="grid" id="cards" aria-label="旅行手记"></section>`;
  if($('backCountries'))$('backCountries').onclick=()=>changeView('places');
  if(view==='home')hero();
  attachRail($('topics'),b=>{if(category!==b.textContent){category=b.textContent;renderGrid()}});
  const sorts=['默认排序','按目的地排序','先看早期手记'];
  const sortMenu=popup($('sorter'),sorts.map(t=>['sort',t,t===order]),i=>{order=sorts[i];sortMenu.options.forEach((b,j)=>b.setAttribute('aria-checked',j===i));renderGrid()});
  renderGrid()
}
function hero(dir=0){
  const root=$('hero'),s=stories[featured[current]];if(!root)return;
  removeMenus(root);
  root.innerHTML=image(s)+`<div class="heroTop"><span class="optic badge">${icon('star')}编辑精选</span>${more(s,true)}</div>
  <div class="heroText">${place(s)}<h1>${s.title}</h1></div>
  <div class="heroFoot"><div class="actions"><button class="optic read">阅读手记 ${icon('arrow')}</button>${bookmark(s)}</div>
  <div class="switcher"><div class="counter">0${current+1}<i style="--fraction:${(current+1)*25}%"></i><b>04</b></div>
  <button aria-label="上一篇精选" class="optic circle" data-step="-1">${icon('left')}</button><button aria-label="下一篇精选" class="optic circle" data-step="1">${icon('right')}</button></div></div>`;
  if(dir){
    root.querySelector('.pic').animate([{opacity:.1,transform:'scale(1.05) translateX('+dir*1.9+'%)'},{opacity:1,transform:'none'}],{duration:scaleTime(550),easing:'cubic-bezier(.2,.8,.25,1)'});
    root.querySelector('.heroText').animate([{opacity:0,transform:'translateY(15px)'},{opacity:1,transform:'none'}],{duration:scaleTime(420),easing:'ease-out'})
  }
  const shift=n=>{current=(current+n+featured.length)%featured.length;hero(n)};
  let touch=null;
  root.onpointerdown=e=>{root.dataset.skip="";if(!e.target.closest('button'))touch=e.clientX};
  root.onpointerup=e=>{let diff=e.clientX-touch;if(touch!==null&&Math.abs(diff)>56){root.dataset.skip="1";shift(diff<0?1:-1)}touch=null};
  root.onpointercancel=()=>touch=null;
  root.onclick=e=>{
    if(root.dataset.skip){root.dataset.skip='';return}const btn=e.target.closest('button');if(btn?.dataset.step){shift(+btn.dataset.step);root.querySelector('[data-step="'+btn.dataset.step+'"]').focus({preventScroll:true});return}
    if(!btn)showImage(root.querySelector('.pic'),s);else if(btn.classList.contains('read'))article(s,btn)
  };
  addMenus(root);paintLenses()
}
function bringIn(nodes){
  if(reduceMotion.matches)return;
  nodes.forEach((n,i)=>n.animate([{opacity:.18,transform:'translateY(12px)'},{opacity:1,transform:'none'}],{duration:scaleTime(320),delay:scaleTime(Math.min(6,i)*33),easing:'cubic-bezier(.2,.8,.2,1)',fill:'backwards'}))
}
function renderGrid(){
  scheduleNavTone();
  const root=$('cards');if(!root)return;removeMenus(root);
  let list=view==='home'?stories.slice(1).concat(stories[0]):view==='saved'?pins.map(i=>stories[i]):stories.filter(s=>s.country===country);
  if(category!=='全部')list=list.filter(s=>s.cat===category);
  if(order==='按目的地排序')list.sort((a,b)=>a.country.localeCompare(b.country,'zh-CN'));else if(order!=='默认排序')list.reverse();
  root.innerHTML=list.map(s=>`<article class="card" data-id="${s.i}"><div class="imagebox">${image(s)}<div class="cardTop">${bookmark(s)}</div>${place(s)}</div>
  <div class="meta"><h3><button>${s.title}</button></h3>${more(s)}</div><div class="kicker">${s.cat}　·　${['湖上泛舟','黄昏散步','公路旅行','日出时分','渔村漫步','高地徒步','湖畔古寺','极光之夜','水城慢船','山谷漫步','海岛假日','远山与塔','巷子里的光'][s.i]}</div></article>`).join('');
  if(!list.length){
    const empty=view==='saved'&&!pins.length;
    root.innerHTML=`<div class="empty">${icon(empty?'save':'map')}<h2>${empty?'还没有收藏':'这个分类暂时没有手记'}</h2><p>${empty?'点照片上的书签，把想去的地方存下来。':'看看其他分类里的旅程。'}</p><button class="pill">${empty?'去发现':'查看全部'} ${icon('arrow')}</button></div>`;
    root.querySelector('button').onclick=()=>empty?changeView('home'):$('topics').querySelector('button').click()
  }
  root.querySelectorAll('.card').forEach(n=>{n.onclick=e=>{if(e.target.closest('.imagebox')&&!e.target.closest('button'))return showImage(n.querySelector('.pic'),stories[+n.dataset.id]);if(!e.target.closest('.menu,[data-pin]'))article(stories[+n.dataset.id],n.querySelector('h3 button'))}});
  addMenus(root);paintLenses();bringIn(root.querySelectorAll('.card'))
}
function openDialog(content,type='',focus=null){
  cancelAnimationFrame(sheetTimer);if(!dlg.open)lastFocus=focus||document.activeElement;
  dlg.querySelectorAll('.optic').forEach(x=>visible.unobserve(x));dlg.className=type;dlg.innerHTML=content;dlg.scrollTop=0;
  if(dlg.querySelector('.license pre'))dlg.querySelector('.license pre').textContent=legal.content.textContent;
  if(!dlg.open){dlg.showModal();if(!dlg.querySelector('.searchBox'))originate(dlg,lastFocus,true)}else dlg.querySelector('.close').focus({preventScroll:true});
  dlg.querySelector('.close').onclick=closeSheet;
  if(type==='story'){const image=dlg.querySelector('.photoTop .pic');image.parentElement.onclick=e=>{if(!e.target.closest('button'))showImage(image,stories.find(s=>image.alt.endsWith('· '+s.place)))};paintLenses();setTimeout(paintLenses,scaleTime(420))}
}
function closeSheet(){
  if(!dlg.open||dlg.dataset.closing)return;if(searchHistory)return returnToSearch();dlg.dataset.closing='true';
  leaveDialog(dlg,()=>{delete dlg.dataset.closing})
}
dlg.oncancel=e=>{e.preventDefault();closeSheet()};dlg.onclick=e=>{const r=dlg.getBoundingClientRect();if(e.target===dlg&&(e.clientX<r.left||e.clientX>r.right||e.clientY<r.top||e.clientY>r.bottom))closeSheet()};
dlg.onclose=()=>{dlg.querySelectorAll('.optic').forEach(x=>visible.unobserve(x));dlg.replaceChildren();if(view==='saved')renderGrid();if(lastFocus?.isConnected)lastFocus.focus({preventScroll:true});updateGlass()};
function sheet(name,content){openDialog(`<div class="sheetbody"><div class="sheethead"><h2>${name}</h2><button aria-label="关闭" class="circle close">${icon('x')}</button></div>${content}</div>`)}
function article(s,focus){
  const prev=dlg.open;
  openDialog(`<div class="photoTop">${image(s)}<div class="photoTools"><button aria-label="关闭" class="circle optic close">${icon('x')}</button>${bookmark(s)}</div>${place(s)}</div>
  <div class="prose"><h1>${s.title}</h1><h3>${s.h1}</h3><p>${s.p1}</p><h3>${s.h2}</h3><p>${s.p2}</p><aside><b>摄影笔记</b>${s.note}</aside>
  <div class="storyBar"><button class="textSave ${saved(s)?'saved':''}" data-pin="${s.i}">${icon('save')}${saved(s)?'已收藏':'加入收藏'}</button><button id="nextStory" class="pill">下一篇 ${icon('arrow')}</button></div></div>`,'story',focus);
  $('nextStory').onclick=()=>article(stories[(s.i+1)%stories.length]);
  if(prev&&!openingSearchItem)bringIn(dlg.querySelectorAll('.photoTop,.prose'))
}
$('find').onclick=()=>{
  $('find').focus({preventScroll:true});sheet('搜索手记',`<div class="searchBox">${icon('search')}<input type="search" aria-label="搜索" placeholder="输入地名、国家或关键词" autocomplete="off"></div><div class="results" id="results"></div>`);
  const ip=dlg.querySelector('input');ip.focus();
  ip.oninput=()=>{let str=ip.value.trim(),list=stories.filter(s=>[s.title,s.country,s.place,s.cat,s.p1,s.p2].some(v=>v.includes(str)));
    $('results').innerHTML=list.map(s=>`<button class="result" data-result="${s.i}"><img src="${photos[s.id]}" alt=""><span>${s.title}<small>${s.country} · ${s.place}</small></span>${icon('right')}</button>`).join('')||'<p>没找到相关手记，试试「日本」或「海岸」。</p>';
    $('results').querySelectorAll('button').forEach(b=>b.onclick=()=>searchArticle(b))
  };
  ip.onkeydown=e=>{if(e.key==='Enter'&&!e.isComposing)$('results').querySelector('button')?.click()};ip.oninput();originate(dlg,$("find"),true);ip.addEventListener("input",()=>dlg._tool?.measure())
};
$('credits').onclick=()=>sheet('影像与动效',`<p>漫游志是旅行阅读原型。手记为配图创作的短篇，收藏与偏好仅保存在当前浏览器。</p><p>照片按钮的圆角折射和色散依据 Kyant 的 AndroidLiquidGlass 2.0.2 移植，使用 Apache-2.0 许可。按钮菜单与弹簧交互改编自 FlClash 75e06da 和 prism_ui 56c7cde，代码按 GPL-3.0 提供。</p><p>摄影来自 Unsplash。点击地名查看图片来源。</p><p>${stories.map(s=>'<a href="https://images.unsplash.com/photo-'+sourceIDs[s.id]+'" target="_blank" rel="noopener">'+s.place+'</a>').join('　')}</p><details class='license'><summary>查看开源许可</summary><pre></pre></details>`);
$('up').onclick=()=>window.scrollTo({top:0,behavior:reduceMotion.matches?'instant':'smooth'});
$('brand').onclick=()=>changeView('home');
document.addEventListener('click',e=>{let b=e.target.closest('[data-pin]');if(b&&!b.closest('.am-glyph'))toggleSave(stories[+b.dataset.pin])});
document.addEventListener('keydown',e=>{if(e.key==='/'&&!$('viewer').open&&!$('panel').open&&!dlg.open&&!menus.some(m=>m.state!=='closed')){e.preventDefault();$('find').click()}});
window.addEventListener('scroll',()=>{document.body.classList.toggle('scrolled',scrollY>32);scheduleNavTone()},{passive:true});
let rTimer;window.addEventListener('resize',()=>{clearTimeout(rTimer);rTimer=setTimeout(()=>{document.querySelectorAll('.rail').forEach(r=>positionLens(r,true));updateGlass()},100)});
