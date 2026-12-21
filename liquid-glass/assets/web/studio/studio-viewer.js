let viewing=null;
let searchHistory=null,openingSearchItem=false;
function searchArticle(row){
  dlg._tool?.settle();
  const box=row.getBoundingClientRect(),list=$('results');
  searchHistory={content:dlg.firstElementChild,top:list.scrollTop,scroll:dlg.scrollTop,row,flight:dlg._flight};
  const under=document.createElement('div');under.id='searchUnder';under.inert=true;
  const surface=document.createElement('div');surface.className='searchBase';
  under.append(surface);document.body.append(under);surface.append(searchHistory.content);
  surface.scrollTop=searchHistory.scroll;list.scrollTop=searchHistory.top;
  searchHistory.under=under;
  openingSearchItem=true;article(stories[+row.dataset.result]);openingSearchItem=false;
  originate(dlg,{isConnected:true,getBoundingClientRect:()=>box},true)
}
function returnToSearch(){
  dlg.dataset.closing='true';
  const state=searchHistory;
  originate(dlg,null,false,()=>{
    dlg.querySelectorAll('.optic').forEach(x=>visible.unobserve(x));
    dlg.className='';dlg.replaceChildren(state.content);dlg.style.transform='';dlg.style.opacity='';
    state.under.remove();
    dlg.style.setProperty('--veil',1);dlg._flight=state.flight;
    dlg.scrollTop=state.scroll;$('results').scrollTop=state.top;state.row.focus({preventScroll:true});
    searchHistory=null;delete dlg.dataset.closing
  })
}

