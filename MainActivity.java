package com.speedrun.app;
import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.speech.tts.TextToSpeech;
import android.webkit.GeolocationPermissions;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import com.getcapacitor.BridgeActivity;
import java.util.Locale;
import java.util.Set;
public class MainActivity extends BridgeActivity {
    private static TextToSpeech tts;
    public static class NativeBridge {
        private final MainActivity act;
        public NativeBridge(MainActivity a){ this.act=a; }
        @JavascriptInterface public void updateNotif(String txt){ GpsForegroundService.updateNotifStatic(txt); }
        @JavascriptInterface public void speak(String txt){ speakStatic(txt); }
        @JavascriptInterface public void startGps(){ startGpsService(act); }
        @JavascriptInterface public void stopGps(){ stopGpsService(act); }
    }
    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        GpsForegroundService.setBridge(getBridge());
        try { getBridge().getWebView().addJavascriptInterface(new NativeBridge(this), "SpeedRunNative"); } catch(Exception ignored) {}
        // WebView: liberar GPS do navegador também
        try {
            getBridge().getWebView().setWebChromeClient(new WebChromeClient(){
                @Override public void onGeolocationPermissionsShowPrompt(String origin, GeolocationPermissions.Callback cb){ cb.invoke(origin, true, false); }
            });
        } catch(Exception ignored) {}
        // Permissões: localização + notificação (Android 13+)
        try {
            java.util.ArrayList<String> need = new java.util.ArrayList<>();
            if(checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)!=PackageManager.PERMISSION_GRANTED) need.add(Manifest.permission.ACCESS_FINE_LOCATION);
            if(checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION)!=PackageManager.PERMISSION_GRANTED) need.add(Manifest.permission.ACCESS_COARSE_LOCATION);
            if(Build.VERSION.SDK_INT>=33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED) need.add(Manifest.permission.POST_NOTIFICATIONS);
            if(!need.isEmpty()) requestPermissions(need.toArray(new String[0]), 1001);
        } catch(Exception ignored) {}
        // Voz FEMININA, tom mais agudo, não grave
        try { tts = new TextToSpeech(this, s -> {
            if(s==TextToSpeech.SUCCESS && tts!=null){
                tts.setLanguage(new Locale("pt","BR"));
                tts.setPitch(1.35f); // mais aguda
                tts.setSpeechRate(1.05f);
                try {
                    Set<android.speech.tts.Voice> voices = tts.getVoices();
                    if(voices!=null){
                        android.speech.tts.Voice best=null;
                        for(android.speech.tts.Voice v: voices){
                            String n=v.getName().toLowerCase(Locale.ROOT);
                            if(!v.getLocale().toString().toLowerCase(Locale.ROOT).startsWith("pt")) continue;
                            if(n.contains("femin")||n.contains("female")||n.contains("luciana")||n.contains("camila")||n.contains("daniela")||n.contains("female")){ best=v; break; }
                            if(best==null && !n.contains("masc") && !n.contains("male") && !n.contains("daniel") && !n.contains("felipe")) best=v;
                        }
                        if(best!=null) tts.setVoice(best);
                    }
                } catch(Exception ignored) {}
            }
        }); } catch(Exception ignored) {}
    }
    public static void speakStatic(String txt){
        try { if(tts!=null && txt!=null && !txt.isEmpty()) tts.speak(txt, TextToSpeech.QUEUE_FLUSH, null, "sr"); } catch(Exception ignored) {}
    }
    public static void startGpsService(android.content.Context ctx){
        Intent i = new Intent(ctx, GpsForegroundService.class);
        i.setAction(GpsForegroundService.ACTION_START);
        if(Build.VERSION.SDK_INT>=Build.VERSION_CODES.O) ctx.startForegroundService(i); else ctx.startService(i);
    }
    public static void stopGpsService(android.content.Context ctx){
        Intent i = new Intent(ctx, GpsForegroundService.class);
        i.setAction(GpsForegroundService.ACTION_STOP);
        ctx.startService(i);
    }
}
