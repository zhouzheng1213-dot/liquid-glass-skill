// GPL-3.0. Offline test artwork and controls. Replace this file with app bindings.
(() => {
  const $=s=>document.querySelector(s);
  const views=['home','places','saved'];
  const scenes=[
    ['蓝色潮汐','#91daff','#086ab6','#053867','#062247','#a6ffec'],
    ['落日群岛','#fbd49a','#f17f69','#78446b','#251d55','#ffdf9d'],
    ['松林晨雾','#c5f3db','#2eaaa5','#196969','#002f43','#e1f9aa']
  ];
  let current=0;
  function show(index){
    current=index;
    const [title,a,b,c,d,glint]=scenes[index];
    // Draw the backdrop locally. This remains readable by Canvas under file://.
    const canvas=document.createElement('canvas');canvas.width=1600;canvas.height=1000;
    const g=canvas.getContext('2d');
    function grad(x,y,x2,y2,...colors){
      const paint=g.createLinearGradient(x,y,x2,y2);
      colors.forEach((col,i)=>paint.addColorStop(i/(colors.length-1),col));
      return paint;
    }
    g.fillStyle=grad(0,0,1200,1080,a,b,c);g.fillRect(0,0,1600,1000);
    g.fillStyle=grad(800,100,810,470,'#ffffffe8',glint+'66');
    g.beginPath();g.arc(904,313,147,0,Math.PI*2);g.fill();
    for(let i=0;i<6;i++){
      const wave=x=>365+i*118+Math.sin(x/268+i*.78)*144+Math.sin(x/154+i*.37)*46+(i%2?x-800:800-x)*.15;
      const row=new Path2D();row.moveTo(0,1000);
      for(let x=0;x<=1600;x+=2)row.lineTo(x,wave(x));
      row.lineTo(1600,1000);row.closePath();
      g.fillStyle=grad(0,i*102+250,180,980+i*72,i<3?b:d,i<2?c:d,d);
      g.fill(row);g.save();g.clip(row);
      for(let j=0;j<92;j++){
        g.strokeStyle=(i%2?glint:a)+Math.round(142*Math.exp(-j/12)).toString(16).padStart(2,'0');
        g.lineWidth=2.5;g.beginPath();
        for(let x=0;x<=1600;x+=4)g.lineTo(x,wave(x)+(j*j*.045+j*2)*(1+.55*Math.sin(x/150+i)));
        g.stroke()
      }
      g.restore()
    }
    $('#title').textContent=title;$('.pic').src=canvas.toDataURL();
  }
  const apply=()=>LiquidGlass.configure({speed:Number($('#speed').value),strength:Number($('#strength').value),disp:$('#disp').checked,glass:$('#glass').checked});
  $('.controls').addEventListener('input',apply);
  $('#nav').addEventListener('viewchange',e=>show(views.indexOf(e.detail)));
  LiquidGlass.attachMenu($('#moreMenu'),$('#options'),choice=>{
    if(choice==='next')$('#nav button[data-view="'+views[(current+1)%3]+'"]').click();
    if(choice==='slow')$('#speed').value='.25';
    if(choice==='disp')$('#disp').checked=!$('#disp').checked;
    if(choice==='reset'){
      $('#speed').value='1';$('#strength').value='24';
      $('#disp').checked=$('#glass').checked=true
    }
    apply()
  });
  show(0);apply();
})();
