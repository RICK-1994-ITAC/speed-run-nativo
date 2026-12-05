// Speed Run - ponte v9 FINAL - simples e estavel
(function(){
  window.__nativeLocation=null; window.__nativeHasGPS=false; window.__nativeDistance=0; window.__androidTTSReady=false; window.__gravando=false;
  var origWatch=navigator.geolocation.watchPosition.bind(navigator.geolocation);
  var origGet=navigator.geolocation.getCurrentPosition.bind(navigator.geolocation);
  function fakePos(cb){
    if(window.__nativeLocation){ var l=window.__nativeLocation; cb({coords:{latitude:l.lat,longitude:l.lng,speed:l.speed||0,accuracy:l.accuracy||10,altitude:null,heading:null},timestamp:l.time||Date.now()}); return true; } return false;
  }
  navigator.geolocation.getCurrentPosition=function(su,er,opt){ if(fakePos(su)) return 999; return origGet(su,er,opt); };
  navigator.geolocation.watchPosition=function(su,er,opt){ var id=setInterval(function(){fakePos(su);},1000); origWatch(su,er,opt); return id; };
  window.__onNativeLocation=function(lat,lng,speed,accuracy,time){ window.__nativeHasGPS=true; window.__nativeLocation={lat:lat,lng:lng,speed:speed,accuracy:accuracy,time:time}; window.dispatchEvent(new CustomEvent('native-location',{detail:window.__nativeLocation})); };
  function setTipo(t){ try{ if(window.AndroidTTS&&window.AndroidTTS.setTipo) window.AndroidTTS.setTipo(t); }catch(e){} try{ localStorage.setItem('speedrun_tipo',t);}catch(e){} }
  window.__setTipoExercicio=setTipo;
  try{ var s=localStorage.getItem('speedrun_tipo'); setTipo(s||'Corrida'); }catch(e){}
  var fila=[]; var fakeVoices=[{name:'Speed Run Nativo',lang:'pt-BR',default:true,localService:true,voiceURI:'nativo'}];
  window.__utterAtual=null;
  window.__onTtsEnd=function(id){ try{ if(window.__utterAtual&&window.__utterAtual.onend) window.__utterAtual.onend(); }catch(e){} window.__utterAtual=null; };
  function falarComRetry(txt,utt){
    if(utt) window.__utterAtual=utt;
    var id='tts-'+Date.now()+'-'+Math.floor(Math.random()*10000);
    try{ if(window.AndroidTTS&&window.AndroidTTS.speakId){ window.AndroidTTS.speakId(String(txt),id); return true; } }catch(e){}
    try{ if(window.AndroidTTS&&window.AndroidTTS.speak){ window.AndroidTTS.speak(String(txt)); return true; } }catch(e){}
    return false;
  }
  window.__speakSafe=falarComRetry;
  window.addEventListener('android-tts-ready',function(){ window.__androidTTSReady=true; });
  try{
    if(window.speechSynthesis){
      window.speechSynthesis.getVoices=function(){ return fakeVoices; };
      window.speechSynthesis.speak=function(u){ falarComRetry(u&&u.text?u.text:String(u||''),u); };
      window.speechSynthesis.cancel=function(){ try{ if(window.AndroidTTS&&window.AndroidTTS.cancel) window.AndroidTTS.cancel(); }catch(e){} };
    } else {
      window.speechSynthesis={ getVoices:function(){return fakeVoices;}, speak:function(u){falarComRetry(u&&u.text?u.text:String(u||''),u);}, cancel:function(){ try{ if(window.AndroidTTS&&window.AndroidTTS.cancel) window.AndroidTTS.cancel(); }catch(e){} }, pause:function(){}, resume:function(){}, onvoiceschanged:null, pending:false, speaking:false, paused:false };
      window.SpeechSynthesisUtterance=function(t){ this.text=t; this.lang='pt-BR'; this.rate=1; this.volume=1; };
    }
  }catch(e){}
  // Gravacao - funcoes que o index.html chama DIRETO (sem adivinhar texto de botao)
  window.__iniciarGravacao=function(tipo){ window.__gravando=true; var t=tipo||localStorage.getItem('speedrun_tipo')||'Corrida'; try{ if(window.AndroidTTS&&window.AndroidTTS.startGravacao) window.AndroidTTS.startGravacao(t); }catch(e){} };
  window.__pararGravacao=function(){ window.__gravando=false; try{ if(window.AndroidTTS&&window.AndroidTTS.pararGravacao) window.AndroidTTS.pararGravacao(); }catch(e){} };
  console.log('[SpeedRun Bridge v9 FINAL]');
})();
