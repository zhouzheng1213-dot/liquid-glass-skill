let page='',fromPrefs=false;
const colorNames=['海蓝','青绿','翠绿','琥珀','珊瑚','玫红','紫罗兰'];
const colors=['#1268e9','#008d98','#268658','#e48115','#e0523b','#d53578','#7c4ae4'];
function scene(){
  const demo=stories[{home:0,places:1,saved:2}[demoChoice]];
  return `<div class="scene"><img id="demoPic" alt="" src="${photos[demo.id]}"><div class="imprint">${$('brand').innerHTML}</div><div id="caption">${place(demo)}</div><div id="demoSlot"></div></div>`
}
function modeChoices(){
  const sub=['只展开当前标签，其余保留图标','按住左右拖动，玻璃随手势拉伸回弹','自己决定标签显示方式和底栏宽度'];
  return `<div id="modes">${Object.entries(modes).map(([v,name],i)=>`<button data-key="mode" data-val="${v}" class="choice" aria-pressed="${S.mode===v}"><i class="mini ${v}">${v==='custom'?icon('sliders'):icon('compass')+icon('save')}</i><span>${name}<small>${sub[i]}</small></span><i class="radio">${icon('check')}</i></button>`).join('')}</div>
  <div id="customize" ${S.mode==='custom'?'':'hidden'}>${segments('custom',{both:'图文常驻',icons:'仅图标'})}${range('spacing','底栏宽度',.85,1.15,.05)}</div>`
}
function effects(){
  return `<div class="group">${toggle('motion','交互动效','照片、菜单和面板沿原路展开与收回')}${toggle('elastic','弹性拖拽','拖动卡片、底栏、搜索或更多按钮')}</div><div class="speed"><b>动效速度</b>${segments('speed',{'.25':'0.25×','.5':'0.5×','1.0':'1×','1.5':'1.5×'})}</div>`
}
function paintPanel(){
  return `<div class="group">${panelLink('look','外观与强调色',themes[S.theme],'swatch')}${panelLink('dock','底栏样式',modes[S.mode],'tabs')}${panelLink('motion','交互动效',S.motion?S.speed+'×'+(S.elastic?' · 弹性拖拽':''):'已关闭','motion')}${panelLink('glass','液态玻璃',S.glass?'折射强度 '+S.strength:'已关闭','drops')}</div>
    <button data-page="guide" class="replay">${icon('replay')}重新体验引导</button>`
}
function appearance(){
  return `<b>显示模式</b>${segments('theme',{light:icon('sun')+'浅色',dark:icon('moon')+'深色',system:icon('auto')+'跟随系统'})}<p id="themeNote">${themeNote()}</p><b>主题强调色</b><div class="palette">${colors.map((c,i)=>`<button data-key="accent" data-val="${c}" style="--c:${c}" aria-label="${colorNames[i]}" aria-pressed="${c===S.accent}">${icon('check')}</button>`).join('')}</div>
  <label class="pickColor">自定义颜色<span id="hex">${S.accent.toUpperCase()}</span><input type="color" aria-label="自定义强调色" value="${S.accent}"></label><p>所有底栏样式、按钮和开关共用这个颜色。</p>`
}
function details(key){
  if(key==='dock')return scene()+modeChoices();
  if(key==='look')return appearance();
  if(key==='motion')return effects()+'<p>点击照片进入全屏，轻点切换工具栏。下滑或按 Esc，让照片回到原处。</p>';
  return `<div class="glassTest photoTop">${img(stories[4])}<button id="sampleLens" class="optic">拖动试试</button></div><div class="group">${toggle('glass','液态玻璃','在玻璃边缘折射背景')}${toggle('disp','边缘色散','保留轻微的彩色高光')}${range('strength','折射强度',0,36,1)}</div>`
}
function backButton(){return `<button data-act="back" class="backBtn" aria-label="上一步">${icon('left')}</button>`}
function panelHTML(key){
  const titles={prefs:'偏好设置',look:'外观与强调色',motion:'交互动效',dock:'底栏样式',glass:'液态玻璃'};
  if(key==='guide'||key==='step'){
    const first=key==='guide';
    return `<div class="guideBody">${scene()}<div class="onboard">
      <div class="steps">${first?'':backButton()}<i></i><i class="${first?'pending':''}"></i><button data-act="finish">跳过</button></div>
      <h2>${first?'选择底栏样式':'设置交互动效'}</h2>
      <p>${first?'点按或滑动照片上的底栏，试试切换效果。':'进入漫游后，点照片看全屏，轻点隐藏工具栏，下滑返回原处。'}</p>
      ${first?modeChoices():effects()}
      <button class="next" data-act="${first?'next':'finish'}">${first?'下一步':'开始漫游'}${icon('arrow')}</button>
    </div></div>`
  }
  return `<div class="prefbody"><div class="ptop">${key==='prefs'?'':backButton()}<h2>${titles[key]}</h2><button data-act="close" class="closeBtn" aria-label="关闭设置">${icon('x')}</button></div><div id="detail">${key==='prefs'?paintPanel():details(key)}</div></div>`
}
function restoreDock(){
  if(host.contains(dock))return;
  host.append(dock);pickDock(view);dock.classList.remove('onPhoto');navFilter()
}
function populate(key,opener){
  page=key;restoreDock();
  const guide=['guide','step'].includes(key);
  panel.className=guide?'intro':'prefs';
  panel.setAttribute('aria-label',guide?'漫游志使用引导':'偏好设置');
  panel.innerHTML=panelHTML(key);panel.scrollTop=0;
  if($('demoSlot')){$('demoSlot').append(dock);pickDock(demoChoice);dock.classList.add('onPhoto')}
  if(!panel.open){panel.showModal();panel.focus({preventScroll:true});originate(panel,opener,true)}
  else{panel.querySelector('button[data-act]').focus({preventScroll:true})}
  if($('sampleLens'))bindSample();
  panel.querySelectorAll('[data-sw]').forEach(wireSwitch);
  refreshControls();updateGlass();moveOrb(dock.querySelector('.selected'))
}
function enterChild(key,btn){
  panel._tool?.settle();
  const pos=btn.getBoundingClientRect();
  const saved={isConnected:true,getBoundingClientRect:()=>pos};
  if(key==='guide'){fromPrefs=true;leaveDialog(panel,()=>populate('guide',null));return}
  const previous=panel.firstElementChild,from=panel.offsetHeight;
  populate(key);
  const child=panel.firstElementChild,to=panel.offsetHeight;
  previous.querySelector('#detail').removeAttribute('id');
  previous.querySelectorAll('button').forEach(b=>{b.removeAttribute('data-page');b.removeAttribute('data-act');b.removeAttribute('aria-label')});
  previous.inert=true;previous.classList.add('underPage');panel.prepend(previous);
  originate(child,saved,true,null,f=>{
    if(!child.isConnected)return;
    panel.style.height=f>=1?'':from+(to-from)*f+'px';
    previous.style.opacity=1-smooth(.05,.85,f);
    previous.style.transform='scale('+(1-.065*f)+')';
  })
}
function stepTo(key){
  const slot=panel.querySelector('.onboard'),dir=key==='step'?1:-1;
  if(!S.motion){populate(key);return}
  if(slot.inert)return;slot.inert=true;
  const path=s=>[{opacity:1,transform:'translateX(0)'},{opacity:0,transform:`translateX(${s*24}px)`}];
  slot.animate(path(-dir),{duration:scaleTime(145),easing:'cubic-bezier(.45,0,.8,.4)',fill:'forwards'}).onfinish=()=>{
    if(!panel.open||panel.dataset.leaving)return;
    populate(key);panel.querySelector('.onboard').animate(path(dir).reverse(),{duration:scaleTime(310),easing:'cubic-bezier(.16,.85,.25,1)'})
  }
}
function closePanel(){
  if(panel.classList.contains('intro'))S.done=true;
  leaveDialog(panel,()=>{
    restoreDock();panel.style.height='';panel.replaceChildren();updateGlass();
    page=''
    if(fromPrefs){fromPrefs=false;populate('prefs',$('prefs'))}
  })
}
function backPanel(){
  if(page==='step')return stepTo('guide');
  if(!page||page==='prefs'||page==='guide')return closePanel();
  const child=panel.lastElementChild,old=page;
  if(!child||child.inert)return;child.inert=true;
  originate(child,null,false,()=>{if(panel.open&&!panel.dataset.leaving){panel.style.height='';populate('prefs');panel.querySelector('[data-page="'+old+'"]')?.focus({preventScroll:true})}})
}
$('prefs').onclick=()=>populate('prefs',$('prefs'));
panel.oncancel=e=>{e.preventDefault();backPanel()};
function refreshControls(){
  for(const b of panel.querySelectorAll('[data-key]'))b.setAttribute('aria-pressed',String(S[b.dataset.key])===b.dataset.val||b.dataset.key==='speed'&&S.speed===+b.dataset.val);
  if($('customize'))$('customize').hidden=S.mode!=='custom';
  if($('themeNote')){
    $('themeNote').textContent=themeNote();$('hex').textContent=S.accent.toUpperCase();
    panel.querySelector('[type=color]').value=S.accent
  }
  for(const b of panel.querySelectorAll('[data-sw=elastic],[data-key=speed]'))b.disabled=!S.motion;
  for(const b of panel.querySelectorAll('[data-sw=disp],[data-range=strength]'))b.disabled=!S.glass;
}
panel.onclick=e=>{
  if(panel.dataset.leaving)return;
  if(e.target===panel){
    const r=panel.getBoundingClientRect();if(e.clientX<r.left||e.clientX>r.right||e.clientY<r.top||e.clientY>r.bottom)backPanel()
  }
  const b=e.target.closest('button');if(!b||b.disabled)return;
  const {key,val,act,page:dest}=b.dataset;
  if(dest)return enterChild(dest,b);
  if(act==='next')return stepTo('step');
  if(act==='back')return backPanel();
  if(act==='close'||act==='finish')return closePanel();
  if(!key)return;
  S[key]=key==='speed'?+val:val;
  refreshControls();updateGlass();moveOrb(dock.querySelector('.selected'));
  if(key==='mode'&&S.motion)dock.animate([{scale:'.93'},{scale:'1.025',offset:.55},{scale:'1'}],{duration:scaleTime(330),easing:'ease-out'})
};
panel.oninput=e=>{
  const el=e.target,k=el.dataset.range;
  if(el.type==='color')S.accent=el.value;
  else if(k){S[k]=+el.value;el.nextElementSibling.textContent=k==='spacing'?Math.round(S[k]*100)+'%':el.value}
  else return;
  refreshControls();updateGlass();if($('sampleLens'))refract($('sampleLens'))
};
function bindSample(){
  const el=$('sampleLens'),box=el.parentElement;
  el.onpointerdown=e=>{el.setPointerCapture(e.pointerId)};
  el.onpointermove=e=>{
    if(!el.hasPointerCapture(e.pointerId))return;
    const r=box.getBoundingClientRect();
    el.style.left=clip(e.clientX-r.left,el.offsetWidth/2,r.width-el.offsetWidth/2)+'px';
    el.style.top=clip(e.clientY-r.top,el.offsetHeight/2,r.height-el.offsetHeight/2)+'px';refract(el)
  }
}

