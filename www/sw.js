/* Speed Run SW v12 - mínimo: não guarda cache, nunca serve arquivo velho. Timer vive aqui: a notificação atualiza mesmo com o telefone bloqueado. */
self.addEventListener('install',e=>{self.skipWaiting();});
self.addEventListener('activate',e=>{e.waitUntil(caches.keys().then(ks=>Promise.all(ks.filter(k=>k!=='speedrun-tiles').map(k=>caches.delete(k)))).then(()=>self.clients.claim()))});
self.addEventListener('fetch',e=>{let u=e.request.url;let isTile=u.includes('tile.openstreetmap.org')||u.includes('arcgisonline.com')||u.includes('basemaps.cartocdn.com');if(!isTile){e.respondWith(fetch(e.request));return;}e.respondWith((async()=>{try{let cache=await caches.open('speedrun-tiles');let hit=await cache.match(e.request);if(hit)return hit;let res=await fetch(e.request);if(res&&res.ok){try{await cache.put(e.request,res.clone());}catch(_){}}return res;}catch(_){let cache=await caches.open('speedrun-tiles');let hit=await cache.match(e.request);if(hit)return hit;throw _;}})());});
self.addEventListener('notificationclick',e=>{
  e.notification.close();
  if(e.action==='close')return; // só fecha a notificação, a atividade CONTINUA contando
  const url=self.registration.scope+'index.html';
  e.waitUntil((async()=>{
    const all=await self.clients.matchAll({type:'window',includeUncontrolled:true});
    for(const c of all){if('focus' in c)return c.focus();}
    if(self.clients.openWindow)return self.clients.openWindow(url);
  })());
});
let live={startTime:0,dist:0,name:'Speed Run',frozen:null,lastPageMsg:0,voiceEvery:'km1',swAnnouncedKm:0,swAnnouncedMin:0},liveTimer=null;
// Persistência: se o Chrome reiniciar o SW com o app minimizado/bloqueado, o timer volta de onde parou
function idbOpen(){return new Promise((res,rej)=>{let r=indexedDB.open('speedrun-sw',1);r.onupgradeneeded=()=>{try{r.result.createObjectStore('kv');}catch(e){}};r.onsuccess=()=>res(r.result);r.onerror=()=>rej(r.error);});}
let _idbSaveT=0;
async function idbSave(){try{if(!live.startTime&&live.frozen==null)return;let now=Date.now();if(now-_idbSaveT<5000)return;_idbSaveT=now;let db=await idbOpen();let tx=db.transaction('kv','readwrite');tx.objectStore('kv').put({startTime:live.startTime,dist:live.dist,name:live.name,frozen:live.frozen,voiceEvery:live.voiceEvery,swAnnouncedKm:live.swAnnouncedKm,swAnnouncedMin:live.swAnnouncedMin,ts:now},'live');}catch(e){}}
async function idbClear(){try{let db=await idbOpen();db.transaction('kv','readwrite').objectStore('kv').delete('live');}catch(e){}}
async function idbRestore(){try{let db=await idbOpen();let req=db.transaction('kv','readonly').objectStore('kv').get('live');req.onsuccess=()=>{let d=req.result;if(!d)return;if(Date.now()-(d.ts||0)>86400000)return;if(!d.startTime&&d.frozen==null)return;live={startTime:d.startTime||0,dist:d.dist||0,name:d.name||'Speed Run',frozen:d.frozen!=null?d.frozen:null,_lastBody:'',lastPageMsg:0,voiceEvery:d.voiceEvery||'km1',swAnnouncedKm:d.swAnnouncedKm||0,swAnnouncedMin:d.swAnnouncedMin||0};if(!liveTimer)liveTimer=setInterval(tickLive,1000);tickLive();};}catch(e){}}
idbRestore();
function fmtS(s){let h=Math.floor(s/3600),m=Math.floor(s%3600/60),ss=s%60;return String(h).padStart(2,'0')+':'+String(m).padStart(2,'0')+':'+String(ss).padStart(2,'0');}
async function tickLive(){if(!live.startTime&&live.frozen==null)return;let el=live.frozen!=null?live.frozen:Math.floor((Date.now()-live.startTime)/1000);idbSave();
  // Voz com o celular bloqueado: a página está congelada, então o SW avisa por notificação escrita
  let pageSilent=Date.now()-(live.lastPageMsg||0)>10000;
  if(pageSilent&&live.voiceEvery&&live.voiceEvery!=='off'){
    let ev=live.voiceEvery,dueKm=0,dueMin=0;
    if(ev[0]==='k'){let n=parseInt(ev.replace('km',''))||1;let mark=Math.floor(live.dist/n)*n;if(mark>0&&mark>(live.swAnnouncedKm||0))dueKm=mark;}
    else if(ev.indexOf('min')===0){let n=parseInt(ev.slice(3))||5;let mm=Math.floor(el/60);if(mm>0&&Math.floor(mm/n)>Math.floor((live.swAnnouncedMin||0)/n))dueMin=mm;}
    if(dueKm||dueMin){if(dueKm)live.swAnnouncedKm=dueKm;if(dueMin)live.swAnnouncedMin=dueMin;let pace=live.dist>0?el/live.dist:0;let pm=Math.floor(pace/60),ps=String(Math.round(pace%60)).padStart(2,'0');try{await self.registration.showNotification('🔊 Speed Run — aviso de voz',{body:'Distância '+live.dist.toFixed(1).replace('.',',')+' km • Ritmo '+pm+':'+ps+' /km • Tempo '+fmtS(el),icon:'notif-icon.png',badge:'notif-badge.png',tag:'speedrun-voice',renotify:true,silent:false});}catch(e){}}
  }
  let body=fmtS(el)+' • '+live.dist.toFixed(2)+' km';if(body===live._lastBody)return;live._lastBody=body;try{await self.registration.showNotification(live.name||'Speed Run',{body:body,icon:'notif-icon.png',badge:'notif-badge.png',tag:'speedrun-live',renotify:false,silent:true,requireInteraction:true,actions:[{action:'open',title:'▶ Abrir app'},{action:'close',title:'✖ Fechar'}]});}catch(e){}}
self.addEventListener('message',e=>{let d=e.data||{};if(d.type==='start-live'){live={startTime:d.startTs||Date.now(),dist:d.dist||0,name:d.name||'Speed Run',frozen:null,_lastBody:'',lastPageMsg:Date.now(),voiceEvery:d.voiceEvery||live.voiceEvery||'km1',swAnnouncedKm:0,swAnnouncedMin:0};if(liveTimer)clearInterval(liveTimer);liveTimer=setInterval(tickLive,1000);tickLive();}else if(d.type==='update-live'){live.dist=d.dist!=null?d.dist:live.dist;live.lastPageMsg=Date.now();if(d.voiceEvery)live.voiceEvery=d.voiceEvery;tickLive();}else if(d.type==='pause-live'){live.frozen=d.elapsed||0;live.startTime=0;tickLive();}else if(d.type==='ping'){live.lastPageMsg=Date.now();if(d.voiceEvery)live.voiceEvery=d.voiceEvery;if(live.startTime||live.frozen!=null){tickLive();if(!liveTimer)liveTimer=setInterval(tickLive,1000);}}else if(d.type==='stop-live'){if(liveTimer)clearInterval(liveTimer);liveTimer=null;live={startTime:0,dist:0,name:'Speed Run',frozen:null,lastPageMsg:0,voiceEvery:'km1',swAnnouncedKm:0,swAnnouncedMin:0};idbClear();try{self.registration.getNotifications({tag:'speedrun-live'}).then(ns=>ns.forEach(n=>n.close()));}catch(e){}}});
