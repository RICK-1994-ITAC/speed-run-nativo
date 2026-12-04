// Speed Run - ponte nativa v6 - VOZ com retry (corrige AndroidTTS nulo no onCreate)
(function(){
  window.__nativeLocation = null; window.__nativeHasGPS = false; window.__nativeDistance = 0;
  window.__androidTTSReady = false;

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
  navigator.geolocation.watchPosition = function(su,er,opt){ var id=setInterval(function(){ fakePos(su); },1000); var o=origWatch(su,er,opt); return id; };
  window.__onNativeLocation = function(lat,lng,speed,accuracy,time){
    window.__nativeHasGPS = true;
    window.__nativeLocation = { lat: lat, lng: lng, speed: speed, accuracy: accuracy, time: time };
    window.dispatchEvent(new CustomEvent('native-location', { detail: window.__nativeLocation }));
  };

  function setTipo(tipo){
    try{ if(window.AndroidTTS && window.AndroidTTS.setTipo) window.AndroidTTS.setTipo(tipo); }catch(e){}
    try{ localStorage.setItem('speedrun_tipo', tipo); }catch(e){}
  }
  window.__setTipoExercicio = setTipo;
  document.addEventListener('click', function(e){
    var t = (e.target && e.target.innerText || '').trim();
    if(/^(Corrida|Pedal|Caminhada|Bike|Ciclismo|Treino)$/i.test(t)) setTipo(t);
  }, true);
  try{ var saved = localStorage.getItem('speedrun_tipo'); if(saved) setTipo(saved); else setTipo('Corrida'); }catch(e){}

  // --- VOZ: tenta falar, se AndroidTTS ainda nao chegou, guarda na fila e tenta de novo ---
  var filaVoz = [];
  var fakeVoices = [{ name: 'Speed Run Nativo', lang: 'pt-BR', default: true, localService: true, voiceURI: 'nativo' }];
  function falarNativo(texto){
    if(!texto) return false;
    try{
      if(window.AndroidTTS && window.AndroidTTS.speak){ window.AndroidTTS.speak(String(texto)); return true; }
    }catch(e){}
    return false;
  }
  function falarComRetry(texto){
    if(falarNativo(texto)) return true;
    // AndroidTTS ainda nao injetado - guarda e tenta por 3 segundos
    filaVoz.push(texto);
    var tent = 0;
    var iv = setInterval(function(){
      tent++;
      if(falarNativo(texto)){ clearInterval(iv); filaVoz = filaVoz.filter(function(x){ return x!==texto; }); }
      if(tent > 12) clearInterval(iv);
    }, 250);
    return true; // diz que falou para o app nao marcar falando:false
  }
  window.__speakSafe = falarComRetry;
  // Quando o MainActivity avisar que injetou, esvazia a fila
  window.addEventListener('android-tts-ready', function(){
    window.__androidTTSReady = true;
    while(filaVoz.length){ var t = filaVoz.shift(); falarNativo(t); }
  });
  try{
    if(window.speechSynthesis){
      window.speechSynthesis.getVoices = function(){ return fakeVoices; };
      var origSpeak = window.speechSynthesis.speak.bind(window.speechSynthesis);
      window.speechSynthesis.speak = function(u){
        var txt = (u && u.text) ? u.text : String(u||'');
        // Nao chama o origSpeak mudo - vai direto pro nativo com retry
        falarComRetry(txt);
      };
      // Faz o app ler falando:true - ele checa speaking/pending
      try{ Object.defineProperty(window.speechSynthesis, 'speaking', { get: function(){ return filaVoz.length>0; }, configurable: true }); }catch(e){}
    } else {
      window.speechSynthesis = {
        getVoices: function(){ return fakeVoices; },
        speak: function(u){ falarComRetry(u && u.text ? u.text : String(u||'')); },
        cancel: function(){ filaVoz=[]; }, pause: function(){}, resume: function(){},
        onvoiceschanged: null, pending: false, speaking: false, paused: false
      };
      window.SpeechSynthesisUtterance = function(t){ this.text=t; this.lang='pt-BR'; this.rate=1; this.volume=1; };
    }
  }catch(e){}
  function unlock(){
    try{ if(window.AndroidTTS) window.AndroidTTS.speak(' '); }catch(e){}
    try{ var C = window.AudioContext || window.webkitAudioContext; if(C){ var c=new C(); if(c.state==='suspended') c.resume(); } }catch(e){}
  }
  document.addEventListener('touchstart', unlock, { once:true });
  document.addEventListener('click', unlock, { once:true });

  // --- GRAVACAO: notificacao SO quando apertar Gravar, e some quando apertar Fechar/Parar ---
  window.__iniciarGravacao = function(tipo){
    var t = tipo || localStorage.getItem('speedrun_tipo') || 'Corrida';
    try{ if(window.AndroidTTS && window.AndroidTTS.startGravacao) window.AndroidTTS.startGravacao(t); }catch(e){}
  };
  window.__pararGravacao = function(){
    try{ if(window.AndroidTTS && window.AndroidTTS.pararGravacao) window.AndroidTTS.pararGravacao(); }catch(e){}
  };
  // Detecta os botoes do app
  document.addEventListener('click', function(e){
    var el = e.target && e.target.closest ? (e.target.closest('button, a, [role="button"]') || e.target) : e.target;
    var txt = ((el && el.innerText) || (e.target && e.target.innerText) || '').trim().toLowerCase();
    // Gravar / Iniciar / Comecar
    if(txt.includes('gravar') || txt.includes('iniciar') || txt.includes('começar') || txt.includes('comecar') || txt === 'start' || txt.includes('▶') || txt.includes('iniciar treino')){
      window.__iniciarGravacao();
    }
    // Fechar / Parar / Encerrar / Finalizar / Salvar - para e some a notificacao
    if(txt.includes('fechar') || txt.includes('parar') || txt.includes('encerrar') || txt.includes('finalizar') || txt.includes('concluir') || txt.includes('salvar') || txt.includes('encerrar treino') || txt === '■' || txt === 'x'){
      // So para se ja estava gravando (evita fechar o app ao apertar X de um popup)
      // Fechar tambem para - voce pediu que o botao Fechar feche a notificacao
      if(txt.includes('fechar') || txt.includes('parar') || txt.includes('encerrar') || txt.includes('finalizar') || txt.includes('concluir') || txt.includes('salvar')){
        window.__pararGravacao();
      }
    }
  }, true);
    // Reaplica a voz a cada 1s - o app recria o speechSynthesis e apagava o override
  setInterval(function(){
    try{
      if(window.speechSynthesis && window.speechSynthesis.getVoices().length===0){
        window.speechSynthesis.getVoices = function(){ return fakeVoices; };
      }
      if(window.speechSynthesis && !window.speechSynthesis.__speedrunPatched){
        window.speechSynthesis.__speedrunPatched = true;
        window.speechSynthesis.speak = function(u){ falarComRetry(u && u.text ? u.text : String(u||'')); };
      }
    }catch(e){}
  }, 1000);
  // Ao apertar Gravar, fala uma confirmacao para desbloquear a voz no Android
  document.addEventListener('click', function(e){
    var txt = ((e.target && e.target.innerText) || '').toLowerCase();
    if(txt.includes('gravar') || txt.includes('iniciar')){ setTimeout(function(){ falarComRetry('Gravação iniciada'); }, 300); }
  }, true);
  console.log('[SpeedRun Bridge v6] setTipo nao liga servico + voz reaplicada');

})();
