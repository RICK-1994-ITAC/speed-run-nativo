// Speed Run - ponte nativa v3 - VOZ NATIVA + NOTIFICACAO CORRIDA/TEMPO/DISTANCIA
(function(){
  window.__nativeLocation = null; window.__nativeHasGPS = false; window.__nativeDistance = 0;

  // --- GPS (mantido da v2) ---
  var origWatch = navigator.geolocation.watchPosition.bind(navigator.geolocation);
  var origGet = navigator.geolocation.getCurrentPosition.bind(navigator.geolocation);
  function fakePos(cb){
    if(window.__nativeLocation){
      var l = window.__nativeLocation;
      cb({ coords: { latitude: l.lat, longitude: l.lng, speed: l.speed||0, accuracy: l.accuracy||10, altitude: null, heading: null }, timestamp: l.time||Date.now() });
      return true;
    } return false;
  }
  navigator.geolocation.getCurrentPosition = function(su,er,opt){ if(fakePos(su)) return 999; return origGet(su,er,opt); };
  navigator.geolocation.watchPosition = function(su,er,opt){
    var id = setInterval(function(){ fakePos(su); }, 1000);
    var origId = origWatch(su,er,opt); return id;
  };
  window.__onNativeLocation = function(lat,lng,speed,accuracy,time){
    window.__nativeHasGPS = true;
    window.__nativeLocation = { lat: lat, lng: lng, speed: speed, accuracy: accuracy, time: time };
    window.dispatchEvent(new CustomEvent('native-location', { detail: window.__nativeLocation }));
  };

  // --- TIPO DE EXERCICIO: quando o usuario escolhe Corrida/Pedal/Caminhada, avisa o nativo p/ notificacao ---
  function setTipo(tipo){
    try{ if(window.AndroidTTS && window.AndroidTTS.setTipo) window.AndroidTTS.setTipo(tipo); }catch(e){}
    try{ localStorage.setItem('speedrun_tipo', tipo); }catch(e){}
  }
  window.__setTipoExercicio = setTipo;
  // Detecta clique nos botoes de tipo
  document.addEventListener('click', function(e){
    var t = (e.target && e.target.innerText || '').trim();
    if(/^(Corrida|Pedal|Caminhada|Bike|Ciclismo|Treino)$/i.test(t)) setTipo(t);
    var card = e.target && e.target.closest ? e.target.closest('[data-tipo],[data-exercicio]') : null;
    if(card){ var v = card.getAttribute('data-tipo') || card.getAttribute('data-exercicio'); if(v) setTipo(v); }
  }, true);
  // Se o app ja tem tipo salvo no state, manda ao abrir
  try{
    var saved = localStorage.getItem('speedrun_tipo');
    if(saved) setTipo(saved); else setTipo('Corrida');
  }catch(e){}

  // --- VOZ NATIVA: o WebView nao tem voz, entao usa o TTS do Android ---
  // 1. Engana a checagem do app: ele mostra "SEM SUPORTE" quando getVoices() vem vazio. Agora retorna 1 voz.
  var fakeVoices = [{ name: 'Speed Run Nativo', lang: 'pt-BR', default: true, localService: true, voiceURI: 'nativo' }];
  function falarNativo(texto){
    if(!texto) return;
    try{
      if(window.AndroidTTS && window.AndroidTTS.speak){ window.AndroidTTS.speak(String(texto)); return true; }
    }catch(e){}
    return false;
  }
  window.__speakSafe = function(texto){ if(!falarNativo(texto)){ try{ var u = new SpeechSynthesisUtterance(texto); u.lang='pt-BR'; window.speechSynthesis.speak(u); }catch(e){} } };
  // 2. Se o navegador ja tem speechSynthesis, sobrescreve para usar o nativo primeiro
  try{
    if(window.speechSynthesis){
      window.speechSynthesis.getVoices = function(){ return fakeVoices; };
      // Mantem o speak original como fallback
      var origSpeak = window.speechSynthesis.speak.bind(window.speechSynthesis);
      window.speechSynthesis.speak = function(u){
        var txt = (u && u.text) ? u.text : String(u||'');
        if(!falarNativo(txt)) origSpeak(u);
      };
    } else {
      // Se nem existe speechSynthesis, cria um falso que usa o nativo - ai o app nao mostra "SEM SUPORTE"
      window.speechSynthesis = {
        getVoices: function(){ return fakeVoices; },
        speak: function(u){ falarNativo(u && u.text ? u.text : String(u||'')); },
        cancel: function(){}, pause: function(){}, resume: function(){},
        onvoiceschanged: null, pending: false, speaking: false, paused: false
      };
      window.SpeechSynthesisUtterance = function(t){ this.text=t; this.lang='pt-BR'; this.rate=1; this.volume=1; };
    }
  }catch(e){}
  // 3. Desbloqueia audio no primeiro toque
  function unlock(){
    try{ if(window.AndroidTTS) window.AndroidTTS.speak(' '); }catch(e){}
    try{ var C = window.AudioContext || window.webkitAudioContext; if(C){ var c=new C(); if(c.state==='suspended') c.resume(); } }catch(e){}
  }
  document.addEventListener('touchstart', unlock, { once:true });
  document.addEventListener('click', unlock, { once:true });
  console.log('[SpeedRun Bridge v3] voz nativa + tipo exercicio ativos');
})();
