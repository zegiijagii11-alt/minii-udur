/* ---------- 📜 Үйлдлийн түүх: анх хэрэглэж эхэлснээс хойш юу хийснийг огноогоор ----------
   Тусдаа бүртгэл хөтлөхгүй — хадгалагдсан өгөгдлийн огноо (created, doneAt, doneDates, date, updated…)-оос бүтээнэ.
   Устгасан зүйл, апп нээсэн зэрэг нь орохгүй. */
const ACT_K={all:'Бүгд',work:'Ажил',med:'Эм',money:'Санхүү',health:'Эрүүл мэнд',note:'Тэмдэглэл'};
function actHM(ms){const d=new Date(ms);return pad(d.getHours())+':'+pad(d.getMinutes())}
function actAll(){
  const A=[],add=(d,tm,k,ic,t)=>{if(d&&/^\d{4}-\d\d-\d\d$/.test(d))A.push({d,tm:tm||'',k,ic,t})};
  const kindL=i=>i.appt?(APPT[i.appt]||APPT.other).l:i.type==='event'?'Уулзалт':'Ажил';
  (D.items||[]).forEach(i=>{
    if(i.created)add(ymd(new Date(i.created)),actHM(i.created),'work','➕','Нэмсэн · '+kindL(i)+': '+i.title+(i.date?' ('+i.date.slice(5).replace('-','/')+(i.time?' '+i.time:'')+')':''));
    if(i.repeat)(i.doneDates||[]).forEach(d=>add(d,'','work','✅','Хийсэн: '+i.title));
    else if(i.done&&i.doneAt)add(i.doneAt,'','work','✅',(i.type==='event'||i.appt?'Очсон: ':'Хийсэн: ')+i.title);
  });
  const medN={};(D.meds||[]).forEach(m=>medN[m.id]=m.name);
  Object.entries(D.medLog||{}).forEach(([d,L])=>{const ks=Object.keys(L||{}).filter(k=>L[k]);if(!ks.length)return;
    const nm=ks.map(k=>{const [id,x]=k.split('@');return (medN[id]||'Эм')+(x?' '+x:'')}).sort((a,b)=>a.slice(-5).localeCompare(b.slice(-5)));
    const cnt={};ks.forEach(k=>{const n=medN[k.split('@')[0]]||'Эм';cnt[n]=(cnt[n]||0)+1});
    add(d,'','med','💊','Эм: '+Object.entries(cnt).map(([n,c])=>n+(c>1?' ×'+c:'')).join(', '));A[A.length-1].st='💊 '+ks.length});
  (D.tx||[]).forEach(x=>add(x.date,x.created?actHM(x.created):'','money',x.type==='in'?'💵':'💸',(x.type==='in'?'Орлого':'Зарлага')+': '+(x.cat||'')+' · '+money(x.amount)+(x.note?' — '+x.note:'')));
  (D.health||[]).forEach(h=>{const M=MEAS[h.type]||{l:h.type,u:'',i:'📏'};add(h.date,h.created?actHM(h.created):'','health',M.i,M.l+': '+h.value+(h.type==='bp'&&h.value2?'/'+h.value2:'')+(M.u?' '+M.u:'')+(h.note?' — '+h.note:''))});
  Object.entries(D.water||{}).forEach(([d,n])=>{if(n>0){add(d,'','health','💧','Ус: '+n+' аяга');A[A.length-1].st='💧 '+n}});
  Object.entries(D.steps||{}).forEach(([d,n])=>{if(n>0){add(d,'','health','🚶','Алхам: '+Math.round(n).toLocaleString('en-US'));A[A.length-1].st='🚶 '+Math.round(n).toLocaleString('en-US')}});
  Object.entries(D.sleep||{}).forEach(([d,n])=>{if(n&&n.min){add(d,n.wake||'','health','😴','Нойр: '+Math.floor(n.min/60)+'ц '+pad(n.min%60)+'м ('+n.bed+' → '+n.wake+')');A[A.length-1].st='😴 '+Math.floor(n.min/60)+'ц'+pad(n.min%60)}});
  (D.notes||[]).forEach(n=>{if(n.updated)add(ymd(new Date(n.updated)),actHM(n.updated),'note','📝','Тэмдэглэл: '+(n.title||String(n.body||'').slice(0,50)))});
  Object.entries(D.journal||{}).forEach(([d,j])=>{if(j&&(j.good||j.mood||j.top))add(d,'21:00','note','✍️','Оройн 2 минут'+(j.good?': '+String(j.good).slice(0,60):''))});
  (D.reports||[]).forEach(r=>{const n=Object.values(r.rooms||{}).reduce((a,v)=>a+(typeof v==='object'&&v?(+v.n||0)+(+v.c||0):+v||0),0);add(r.date,'','work','🩻','Тайлан: '+n+' хүн')});
  (D.ot||[]).forEach(o=>add(o.date,o.start||'','work','⏱','Илүү цаг: '+(o.hours||'')+' цаг'+(o.note?' — '+o.note:'')));
  return A.sort((a,b)=>(b.d+b.tm).localeCompare(a.d+a.tm));
}
let ACT={k:'all',q:'',mo:null};
function actSheet(){
  const all=actAll(),t=today();
  if(!all.length){openSheet('<h3>📜 Юу хийсэн түүх</h3><p class="small">Одоохондоо бүртгэл алга.</p><div class="btns"><button class="btn" onclick="closeSheet()">Хаах</button></div>');return}
  const first=all[all.length-1].d,mo=ACT.mo||ym(t),q=ACT.q.trim().toLowerCase();
  const L=all.filter(a=>(ACT.k==='all'||a.k===ACT.k)&&(q?a.t.toLowerCase().includes(q):a.d.slice(0,7)===mo));
  const [y,m]=mo.split('-').map(Number),prev=ym(addDays(mo+'-01',-1)),next=ym(addDays(mo+'-01',32));
  // Өдөр бүр нэг карт: гарчиг дээр тоонууд (эм, алхам, ус, нойр) чипээр, доор нь зөвхөн үйлдлүүд
  const byD=new Map();L.forEach(a=>{if(!byD.has(a.d))byD.set(a.d,[]);byD.get(a.d).push(a)});
  const one=ACT.k!=='all';let body='';
  byD.forEach((arr,d)=>{
    const st=one?[]:arr.filter(a=>a.st),ev=one?arr:arr.filter(a=>!a.st);
    ev.sort((a,b)=>(a.tm||'99').localeCompare(b.tm||'99'));
    body+=`<div style="border:1px solid var(--line);border-radius:12px;padding:8px 10px;margin-top:8px;${d===t?'border:2px solid var(--pri);':''}">
      <div style="display:flex;flex-wrap:wrap;align-items:center;gap:6px"><b>${WD[parseD(d).getDay()]}, ${d.slice(5).replace('-','/')}</b>${d===t?'<span class="tag">Өнөөдөр</span>':''}<span class="sp" style="flex:1"></span>
      ${st.map(a=>`<span class="small" style="background:var(--bg);border-radius:8px;padding:1px 7px;white-space:nowrap" title="${esc(a.t)}">${esc(a.st)}</span>`).join('')}</div>
      ${ev.map(a=>`<div style="display:grid;grid-template-columns:2.8em 1.5em 1fr;gap:4px;padding:4px 0;border-top:1px solid var(--line);margin-top:4px;font-size:.92rem"><span class="small">${a.tm}</span><span>${a.ic}</span><span style="overflow-wrap:anywhere">${esc(a.t)}</span></div>`).join('')}
    </div>`});
  const chip=(k,l)=>`<button class="btn sm ${ACT.k===k?'primary':'ghost'}" onclick="ACT.k='${k}';actSheet()">${l}</button>`;
  openSheet(`<h3>📜 Юу хийсэн түүх</h3>
    <div class="small">Анх ${first.slice(0,4)} оны ${+first.slice(5,7)}/${+first.slice(8)}-нд эхэлсэн · нийт ${all.length} бичлэг. Устгасан зүйл орохгүй.</div>
    <div style="display:flex;flex-wrap:wrap;gap:5px;margin:8px 0">${Object.entries(ACT_K).map(([k,l])=>chip(k,l)).join('')}</div>
    <input id="actQ" placeholder="Хайх (бүх хугацаанаас)…" value="${esc(ACT.q)}" oninput="ACT.q=this.value;clearTimeout(window._actT);window._actT=setTimeout(()=>{actSheet();const e=$('#actQ');e.focus();e.setSelectionRange(e.value.length,e.value.length)},350)" style="width:100%">
    ${q?'':`<div style="display:flex;align-items:center;margin-top:8px"><button class="btn sm ghost" ${mo<=first.slice(0,7)?'disabled':''} onclick="ACT.mo='${prev}';actSheet()">‹</button><b style="flex:1;text-align:center">${y} оны ${m} сар</b><button class="btn sm ghost" ${mo>=ym(t)?'disabled':''} onclick="ACT.mo='${next}';actSheet()">›</button></div>`}
    <div class="small" style="margin-top:4px">${byD.size} өдөр · ${L.length} бичлэг${one?'':' · 💊 эм уусан · 🚶 алхам · 💧 ус · 😴 нойр'}</div>
    ${body||'<p class="small">Энэ хугацаанд бүртгэл алга.</p>'}
    <div class="btns" style="margin-top:12px"><button class="btn" onclick="ACT={k:'all',q:'',mo:null};closeSheet()">Хаах</button></div>`);
}
