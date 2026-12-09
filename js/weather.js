/* ---------- 🌡 Цаг агаар (Улаанбаатар) — Open-Meteo, түлхүүргүй, үнэгүй ----------
   Одоогийн байдал + дараагийн цагууд + зөвлөгөө. 30 мин тутам шинэчилнэ (апп нээлттэй үед), сүүлийн мэдээг localStorage mu.wx-д хадгална. */
const WX_URL='https://api.open-meteo.com/v1/forecast?latitude=47.92&longitude=106.92'+
  '&current=temperature_2m,apparent_temperature,weather_code,wind_speed_10m,is_day'+
  '&hourly=temperature_2m,apparent_temperature,weather_code,precipitation_probability,is_day'+
  '&daily=temperature_2m_max,temperature_2m_min,weather_code&timezone=Asia%2FUlaanbaatar&forecast_days=2&wind_speed_unit=ms';
let _wxBusy=false;
function wxFetch(force){
  const c=lsGet('mu.wx');
  if(_wxBusy||(!force&&c&&Date.now()-c.at<30*60000))return;
  if(typeof navigator!=='undefined'&&navigator.onLine===false)return;
  _wxBusy=true;
  fetch(WX_URL).then(r=>r.ok?r.json():null).then(j=>{
    if(j&&j.current){lsSet('mu.wx',{at:Date.now(),j});if(VIEW==='today'||VIEW==='home')scheduleRender()}
  }).catch(()=>{}).finally(()=>{_wxBusy=false});
}
// WMO цаг агаарын код → дүрс, тайлбар
function wxDesc(c,night){
  if(c===0)return[night?'🌙':'☀️','Цэлмэг'];if(c<=2)return[night?'☁️':'🌤','Багавтар үүлтэй'];if(c===3)return['☁️','Үүлэрхэг'];
  if(c===45||c===48)return['🌫','Манантай'];if(c>=51&&c<=57)return['🌦','Шиврээ бороо'];if(c>=61&&c<=67)return['🌧','Бороотой'];
  if(c>=71&&c<=77)return['🌨','Цастай'];if(c>=80&&c<=82)return['🌧','Аадар бороо'];if(c===85||c===86)return['🌨','Цас орно'];
  if(c>=95)return['⛈','Аянга цахилгаантай'];return['🌡',''];
}
const wxSnow=c=>(c>=71&&c<=77)||c===85||c===86, wxRain=c=>(c>=51&&c<=67)||(c>=80&&c<=82)||c>=95;
// Зөвлөгөө: мэдрэгдэх температур, цас/бороо, салхи
function wxAdvice(feel,code,wind,minT){
  const a=[];const f=Math.min(feel,minT??feel);
  if(f<=-30)a.push('Маш хүйтэн байна! Дулаан хувцас, малгай, бээлий, ороолтоо заавал 🧤🧣');
  else if(f<=-15)a.push('Өнөөдөр хүйтэн байна, дулаан хувцаслаарай 🧣');
  else if(f<=0)a.push('Хүйтэвтэр байна, дулаан хүрэм өмсөөрэй 🧥');
  else if(f<=12)a.push('Сэрүүхэн байна, хүрэм авч яваарай');
  else if(feel>=28)a.push('Халуун байна, ус их уугаарай 💧');
  else a.push('Тааламжтай цаг агаар 🌤');
  if(wxSnow(code))a.push('Цас орно, гулгамтгай, болгоомжтой алхаарай');
  else if(wxRain(code))a.push('Шүхрээ авч яваарай ☂');
  if(wind>=10)a.push('Салхи ихтэй 🌬');
  return a.join('. ');
}
const wxT=v=>(Math.round(v)>0?'+':'')+Math.round(v)+'°';
function wxCard(){
  wxFetch();
  const c=lsGet('mu.wx');if(!c||!c.j||!c.j.current)return '';
  const j=c.j,cu=j.current,[ic,ds]=wxDesc(cu.weather_code,cu.is_day===0);
  const tmin=j.daily?.temperature_2m_min?.[0],tmax=j.daily?.temperature_2m_max?.[0];
  // дараагийн 6 цаг (одоогоос хойш, цаг бүр)
  const H=j.hourly||{},nowH=(cu.time||'').slice(0,13);let k=(H.time||[]).findIndex(x=>x.slice(0,13)>nowH);
  // ойрын цагуудад цас/бороо байвал зөвлөгөөнд тооцно
  let code=cu.weather_code;
  const hrs=k<0?[]:[...Array(6)].map((_,n)=>k+n).filter(i=>i<H.time.length);
  hrs.forEach(i=>{if(!wxSnow(code)&&!wxRain(code)&&(wxSnow(H.weather_code[i])||wxRain(H.weather_code[i])))code=H.weather_code[i]});
  const strip=hrs.map(i=>`<div style="flex:1;text-align:center;font-size:.78rem;color:var(--muted)">${H.time[i].slice(11,13)}<div style="font-size:1.05rem">${wxDesc(H.weather_code[i],H.is_day&&H.is_day[i]===0)[0]}</div><b style="color:var(--text);font-size:.85rem">${wxT(H.temperature_2m[i])}</b></div>`).join('');
  const old=Date.now()-c.at>3*3600000;
  return `<div class="card wx">
    <div style="display:flex;align-items:center;gap:12px">
      <div style="font-size:2.4rem;line-height:1">${ic}</div>
      <div style="flex:1;min-width:0"><div style="font-size:1.7rem;font-weight:700;line-height:1.1">${wxT(cu.temperature_2m)}</div>
        <div class="small">${ds} · мэдрэгдэх ${wxT(cu.apparent_temperature)}${cu.wind_speed_10m>=1?` · салхи ${Math.round(cu.wind_speed_10m)} м/с`:''}</div></div>
      <div class="small" style="text-align:right">Улаанбаатар${tmin!=null?`<br>${wxT(tmin)} / ${wxT(tmax)}`:''}</div>
    </div>
    <div style="margin:10px 0 2px;font-weight:600">${wxAdvice(cu.apparent_temperature,code,cu.wind_speed_10m,tmin)}</div>
    ${strip?`<div style="display:flex;gap:2px;margin-top:10px;padding-top:8px;border-top:1px solid var(--line)">${strip}</div>`:''}
    <div class="small" style="margin-top:6px;${old?'color:var(--warn)':''}">${cu.time.slice(11,16)}-ийн мэдээ${old?' · хуучирсан, интернэт шалгана уу':''}</div>
  </div>`;
}
