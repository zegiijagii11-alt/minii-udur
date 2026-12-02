/* ===================== Ажил / уулзалт логик ===================== */
function occurs(i,day){
  if(!i.date||day<i.date)return false;
  switch(i.repeat){
    case 'day':return true;
    case 'week':return diffDays(i.date,day)%7===0;
    case 'month':return day.slice(8)===i.date.slice(8);
    case 'year':return day.slice(5)===i.date.slice(5);
    default:return day===i.date;
  }
}
const isDone=(i,day)=>i.repeat?(i.doneDates||[]).includes(day):!!i.done;
function toggleItem(id,day){
  const i=D.items.find(x=>x.id===id);if(!i)return;
  if(i.repeat){i.doneDates=i.doneDates||[];const k=i.doneDates.indexOf(day);k>=0?i.doneDates.splice(k,1):i.doneDates.push(day);
    i.doneDates=i.doneDates.filter(x=>x>=addDays(today(),-400))}
  else{i.done=!i.done;i.doneAt=i.done?today():null}
  save();render();
}
const byTime=(a,b)=>(a.time||'99').localeCompare(b.time||'99');
const isOverdue=i=>i.type!=='event'&&!i.repeat&&!i.done&&!!i.date&&i.date<today();
function itemRow(i,day,opts={}){
  const done=isDone(i,day);const c=CATS[i.cat]||CATS.huviin;
  const overdue=!done&&isOverdue(i);
  const late=!done&&i.type!=='event'&&!i.appt&&(overdue||day<today()||(day===today()&&!!i.time&&i.time<now().toTimeString().slice(0,5))); // уулзалт хоцордоггүй
  const meta=[`<span class="dot" style="background:${c.c}"></span>${c.l}`];
  if(opts.showDate&&i.date)meta.push(dayLabel(i.date));
  if(i.end)meta.push('дуусах '+i.end);
  if(i.appt){meta.push((APPT[i.appt]||APPT.other).l);if(i.place)meta.push(esc(i.place))}
  else if(i.type==='event')meta.push('уулзалт');
  if(i.repeat)meta.push('↻ давтагдана');
  if(late)meta.push('<span class="tag bad">✗ хоцорсон</span>');
  if(i.note)meta.push('📎');
  const st=(done?'st-ok':late?'st-no':'')+(i.star?' star':'');
  return `<div class="row ${st}">
    <input type="checkbox" class="cb" ${done?'checked':''} onchange="toggleItem('${i.id}','${day}')" aria-label="Дууссан">
    ${i.time?`<span class="tm">${i.time}</span>`:''}
    <div class="main" onclick="itemForm('${i.id}')"><div class="ttl">${i.star?'⭐ ':''}${i.appt&&!opts.kind?(APPT[i.appt]||APPT.other).i+' ':''}${esc(i.title)}</div><div class="meta">${meta.join(' · ')}</div></div>
    ${opts.kind?`<span class="kind${i.appt?' ap':i.type==='event'?' ev':''}">${i.appt?'Эмчийн цаг':i.type==='event'?'Уулзалт':'Ажил'}</span>`:''}
  </div>`;
}
/* ===================== Эм: давтамж, хэдэн хоног, давтан сануулга ===================== */
// m.days = хэдэн хоног уух (хоосон = тогтмол), m.start = эхэлсэн өдөр, m.rep = давтан сануулах минут (0 = давтахгүй)
const medOn=(m,day)=>!m.days||(day>=(m.start||day)&&diffDays(m.start||day,day)<m.days);
const medDayN=(m,day)=>diffDays(m.start||day,day)+1;
const medRep=m=>m.rep===undefined||m.rep===null?5:+m.rep;
function medDoses(day){const L=[];D.meds.forEach(m=>{if(medOn(m,day))(m.times||[]).forEach(x=>L.push({m,x}))});return L.sort((a,b)=>a.x.localeCompare(b.x))}
function medCourse(m,day){ // "7 хоног: 3-р өдөр" / "дууссан" / "эхлээгүй"
  if(!m.days)return '';const s=m.start||day;if(day<s)return 'эхлэх: '+dayLabel(s);const n=medDayN(m,day);
  return n>m.days?'дууссан':m.days+' хоногоос '+n+'-р өдөр'+(m.days-n?' ('+(m.days-n)+' үлдсэн)':' (сүүлийн)')}
// Өнөөдөр: "5 уухаас 2 уусан"
function medTodayTxt(m,day){if(!medOn(m,day))return '';const T=m.times||[],log=D.medLog[day]||{};const n=T.filter(x=>log[m.id+'@'+x]).length;
  return 'Өнөөдөр '+T.length+' уухаас '+n+' уусан'}
// Өдөрт n удаа → цагуудыг жигд хуваана (1: 08:00, 3: 08/14/20, 5: 07–21)
function medAutoTimes(n){if(n<=1)return ['08:00'];const a=n>=5?420:480,b=n>=5?1260:1200,st=(b-a)/(n-1);
  return [...Array(n)].map((_,i)=>{const v=Math.round((a+st*i)/15)*15;return pad(Math.floor(v/60))+':'+pad(v%60)})}

// Тухайн өдөр хийгдээгүй ажил (уулзалт, эмчийн цаг биш) — оройн 20:00-ийн сануулгад
const UNDONE_AT='20:00';
function undoneTasks(day){return D.items.filter(i=>i.type!=='event'&&!i.appt&&occurs(i,day)&&!isDone(i,day))}
function undoneBody(L){return L.length+' ажил үлдсэн: '+L.slice(0,3).map(i=>i.title).join(', ')+(L.length>3?'…':'')}

// Тухайн өдрийн (ба хоцорсон) хийгдээгүй, давтагддаггүй ажлыг маргааш руу шилжүүлнэ. Буцаах: хэдийг шилжүүлсэн
function movableTasks(day){return D.items.filter(i=>i.type!=='event'&&!i.appt&&!i.repeat&&!i.done&&i.date&&i.date<=day)}
function moveUndone(day){const L=movableTasks(day),to=addDays(day,1);L.forEach(i=>{i.date=to});return L.length}
function moveUndoneUI(){const t=today(),n=movableTasks(t).length;if(!n)return toast('Шилжүүлэх ажил алга');
  askConfirm(n+' ажлыг маргааш руу шилжүүлэх үү?','Өнөөдрийн болон хоцорсон, хийгдээгүй ажлууд.','Шилжүүлэх').then(ok=>{if(!ok)return;moveUndone(t);save();render();toast('✓ '+n+' ажлыг маргааш руу шилжүүллээ')})}
const byStar=(a,b)=>(b.star?1:0)-(a.star?1:0);

/* ===================== Долоо хоногийн дүн (Ням гарагийн 19:00) ===================== */
const WEEK_AT='19:00';
function weekStart(day){const d=parseD(day),w=(d.getDay()+6)%7;return addDays(day,-w)} // Даваа гараг
function weekStats(ws){
  const t=today(),days=[...Array(7)].map((_,k)=>addDays(ws,k)).filter(d=>d<=t),inW=d=>d&&d>=ws&&d<=addDays(ws,6);
  let done=0;D.items.forEach(i=>{if(i.type==='event'&&!i.appt)return;if(i.repeat)done+=(i.doneDates||[]).filter(inW).length;else if(i.done&&inW(i.doneAt))done++});
  let ms=0,mk=0;days.forEach(d=>{const log=D.medLog[d]||{};medDoses(d).forEach(({m,x})=>{ms++;if(log[m.id+'@'+x])mk++})});
  const water=days.length?days.reduce((a,d)=>a+(D.water[d]||0),0)/days.length:0;
  const notes=D.notes.filter(n=>n.updated&&inW(ymd(new Date(n.updated)))).length;
  let best=null,bestN=0;days.forEach(d=>{let n=0;D.items.forEach(i=>{if(i.repeat?(i.doneDates||[]).includes(d):(i.done&&i.doneAt===d))n++});if(n>bestN){bestN=n;best=d}});
  const sd=days.filter(d=>(D.steps||{})[d]),steps=sd.length?Math.round(sd.reduce((a,d)=>a+D.steps[d],0)/sd.length):null;
  return {done,medPct:ms?Math.round(100*mk/ms):null,water,notes,best,bestN,days:days.length,steps};
}
function weekLine(){const ws=weekStart(today()),a=weekStats(ws),b=weekStats(addDays(ws,-7));const df=a.done-b.done;
  return a.done+' ажил хийсэн'+(df>0?' (өмнөхөөс +'+df+' 💪)':df<0?' ('+df+')':'')+(a.medPct!=null?', эм '+a.medPct+'%':'')}
function weekSheet(){
  const ws=weekStart(today()),a=weekStats(ws),b=weekStats(addDays(ws,-7));
  const cmp=(x,y,u)=>y==null||x==null?'':x>y?`<small style="color:var(--ok)">▲ ${Math.round((x-y)*10)/10}${u||''}</small>`:x<y?`<small style="color:var(--bad)">▼ ${Math.round((y-x)*10)/10}${u||''}</small>`:'<small>өмнөхтэй адил</small>';
  const msg=a.done>b.done?'Өмнөх долоо хоногоос илүү ажилласан байна. Гайхалтай! 💪':a.medPct===100?'Эмээ нэг ч удаа алгасаагүй. Баяр хүргэе! 🎉':a.done?'Сайн ажиллалаа. Ирэх долоо хоногт ч ингээд үргэлжлүүлээрэй 🌱':'Шинэ долоо хоног — шинэ эхлэл. Чи чадна 🌱';
  openSheet(`<h3>📊 Долоо хоногийн дүн</h3><div class="small">${dayLabel(ws)} – ${dayLabel(addDays(ws,6))}</div>
    <div class="stats" style="grid-template-columns:repeat(2,1fr);margin:10px 0">
      <div class="stat"><small>✅ Хийсэн ажил</small><b>${a.done}</b>${cmp(a.done,b.done)}</div>
      <div class="stat"><small>💊 Эм уусан</small><b>${a.medPct!=null?a.medPct+'%':'—'}</b>${cmp(a.medPct,b.medPct,'%')}</div>
      <div class="stat"><small>💧 Ус (өдөрт)</small><b>${fmtH(a.water)} аяга</b>${cmp(Math.round(a.water*10)/10,Math.round(b.water*10)/10)}</div>
      <div class="stat"><small>📝 Тэмдэглэл</small><b>${a.notes}</b>${cmp(a.notes,b.notes)}</div>
      ${a.steps!=null?`<div class="stat" style="grid-column:span 2"><small>👣 Алхам (өдөрт дунджаар)</small><b>${a.steps.toLocaleString('en-US')}</b>${cmp(a.steps,b.steps)}</div>`:''}</div>
    ${a.best?`<div class="small">🏆 Хамгийн бүтээлтэй өдөр: <b>${dayLabel(a.best)}</b> — ${a.bestN} ажил</div>`:''}
    <div class="card" style="margin-top:10px;text-align:center;font-weight:600">${msg}</div>
    <div class="row-btns"><span class="sp"></span><button class="btn primary" onclick="closeSheet()">Хаах</button></div>`);
}
