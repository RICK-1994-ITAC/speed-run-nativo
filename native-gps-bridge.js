/* Speed Run — ponte GPS nativo.
   No PWA (navegador) este arquivo NÃO FAZ NADA: o app usa o GPS normal.
   No APP NATIVO, ele assume o navigator.geolocation.watchPosition e passa
   a entregar os pontos do serviço em 1º plano (que o Android não congela).
   O index.html NÃO precisa de nenhuma alteração no código do GPS — basta
   incluir este arquivo antes de </body>. */
(function () {
  var isNative = !!(window.Capacitor && window.Capacitor.isNativePlatform && window.Capacitor.isNativePlatform());
  window.__isNativeApp = isNative;
  if (!isNative) return;

  var listeners = {};   // id -> success callback
  var nextId = 1;
  var queue = [];       // pontos que chegaram antes de alguém escutar

  // O serviço nativo chama isso a cada ponto de GPS (1x por segundo).
  window.__nativeGps = function (p) {
    var pos = {
      coords: {
        latitude: p.lat,
        longitude: p.lng,
        accuracy: (p.acc != null ? p.acc : 10),
        altitude: (p.alt != null ? p.alt : null),
        altitudeAccuracy: null,
        heading: null,
        speed: (p.speed != null ? p.speed / 3.6 : null) // volta para m/s
      },
      timestamp: p.t || Date.now()
    };
    queue.push(pos);
    if (queue.length > 5000) queue.shift();
    Object.keys(listeners).forEach(function (id) {
      try { listeners[id](pos); } catch (e) {}
    });
  };

  // Assume o watchPosition: o app continua chamando do mesmo jeito,
  // mas os pontos agora vêm do serviço nativo em 1º plano.
  var geo = navigator.geolocation;
  var origWatch = geo.watchPosition.bind(geo);
  var origClear = geo.clearWatch.bind(geo);
  geo.watchPosition = function (success, error, options) {
    var id = nextId++;
    listeners[id] = success;
    // Entrega os pontos que já chegaram (o serviço coleta desde que o app abriu)
    queue.slice().forEach(function (pos) { try { success(pos); } catch (e) {} });
    return id;
  };
  geo.clearWatch = function (id) {
    delete listeners[id];
    try { origClear(id); } catch (e) {}
  };

  // Permissões certas: precisa aceitar "Permitir o tempo todo" (2º plano).
  window.__askNativeGpsPermission = async function () {
    try {
      var Geo = window.Capacitor.Plugins && window.Capacitor.Plugins.Geolocation;
      if (!Geo) return false;
      var r = await Geo.requestPermissions({ permissions: ['location', 'coarseLocation'] });
      return !!(r && r.location === 'granted');
    } catch (e) { return false; }
  };
})();
