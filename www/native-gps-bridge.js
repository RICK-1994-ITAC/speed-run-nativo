// Speed Run - ponte nativa v2
// Corrige 3 coisas que nao funcionam no WebView: GPS, notificacao e voz
(function(){
  window.__nativeLocation = null;
  window.__nativeHasGPS = false;

  // 1. GPS: o servico nativo manda broadcast, o MainActivity injeta aqui via JS.
  // Se o app web pedir navigator.geolocation, a gente devolve a posicao nativa primeiro.
  var origWatch = navigator.geolocation.watchPosition.bind(navigator.geolocation);
  var origGet = navigator.geolocation.getCurrentPosition.bind(navigator.geolocation);
  function fakePos(cb){
    if(window.__nativeLocation){
      var l = window.__nativeLocation;
      cb({ coords: { latitude: l.lat, longitude: l.lng, speed: l.speed || 0, accuracy: l.accuracy || 10, altitude: null, heading: null }, timestamp: l.time || Date.now() });
      return true;
    }
    return false;
  }
  navigator.geolocation.getCurrentPosition = function(su, er, opt){
    if(fakePos(su)) return 999;
    return origGet(su, er, opt);
  };
  navigator.geolocation.watchPosition = function(su, er, opt){
    // Chama de 1 em 1s com a posicao nativa + mantem o watch original como fallback
    var id = setInterval(function(){ fakePos(su); }, 1000);
    var origId = origWatch(su, er, opt);
    window.__nativeWatchIds = window.__nativeWatchIds || [];
    window.__nativeWatchIds.push({interval: id, orig: origId});
    return id;
  };
  // Funcao que o MainActivity chama: window.__onNativeLocation(lat,lng,speed,accuracy,time)
  window.__onNativeLocation = function(lat, lng, speed, accuracy, time){
    window.__nativeHasGPS = true;
    window.__nativeLocation = { lat: lat, lng: lng, speed: speed, accuracy: accuracy, time: time };
    // Dispara evento para o app escutar se quiser
    window.dispatchEvent(new CustomEvent('native-location', { detail: window.__nativeLocation }));
  };

  // 2. VOZ: no WebView o speechSynthesis trava se nao der resume. Forca desbloqueio no primeiro toque.
  function unlockVoice(){
    try{
      if('speechSynthesis' in window){
        window.speechSynthesis.cancel();
        var u = new SpeechSynthesisUtterance(' ');
        u.volume = 0; window.speechSynthesis.speak(u);
      }
    }catch(e){}
    try{
      var Ctx = window.AudioContext || window.webkitAudioContext;
      if(Ctx){ var ctx = new Ctx(); if(ctx.state === 'suspended') ctx.resume(); }
    }catch(e){}
  }
  document.addEventListener('touchstart', unlockVoice, { once: true });
  document.addEventListener('click', unlockVoice, { once: true });
  var origSpeak = window.speechSynthesis ? window.speechSynthesis.speak.bind(window.speechSynthesis) : null;
  if(origSpeak){
    window.__speakSafe = function(texto){
      try{
        window.speechSynthesis.cancel();
        var u = new SpeechSynthesisUtterance(texto);
        u.lang = 'pt-BR'; u.rate = 1; u.volume = 1;
        window.speechSynthesis.speak(u);
      }catch(e){ console.log('voz falhou', e); }
    };
    // Se o app chamar speechSynthesis.speak direto, passa pelo safe
    window.speechSynthesis.speak = function(u){ window.__speakSafe(u.text); };
  }
  console.log('[SpeedRun Bridge v2] carregado - GPS nativo + voz desbloqueada');
})();
