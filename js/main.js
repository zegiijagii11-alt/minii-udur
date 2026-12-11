/* ===================== Эхлүүлэх ===================== */
document.querySelectorAll('#tabs button').forEach(b=>b.onclick=()=>{if(b.dataset.v==='life')UI.life='health';if(b.dataset.v==='plan')UI.planCat='all';setView(b.dataset.v)});
try{const v=localStorage.getItem(KEY+'.view');if(v&&['today','plan','notes','money','life','more','hist'].includes(v))VIEW=v}catch(e){}
document.addEventListener('keydown',e=>{if(e.key==='Escape'){closeSheet();closeDrawer()}});
let _lastDay=today();
setInterval(()=>{checkReminders();if(typeof wxFetch==='function')wxFetch();const _ws=today()+'|'+Math.floor(new Date().getHours()/2);if(today()!==_lastDay||_ws!==window._wSlot){const nd=today()!==_lastDay;_lastDay=today();window._wSlot=_ws;if(nd||!D.settings.wordOff){if($('#sheet').classList.contains('hidden')&&!(document.activeElement&&/INPUT|TEXTAREA|SELECT/.test(document.activeElement.tagName)))render()}}},30000);
document.addEventListener('visibilitychange',()=>{if(!document.hidden){checkReminders();if($('#sheet').classList.contains('hidden'))render()}});
render();checkReminders();setTimeout(gcImages,3000);cloudInit();
if('serviceWorker' in navigator&&location.protocol.startsWith('http')&&!(window.NativeApp&&NativeApp.isNative))navigator.serviceWorker.register('sw.js').catch(()=>{});
