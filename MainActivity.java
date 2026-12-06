package com.speedrun.app;
import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.speech.tts.TextToSpeech;
import android.webkit.JavascriptInterface;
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
        // Voz FEMININA, tom mais agudo, não grave
        try { tts = new TextToSpeech(this, s -> {
            if(s==TextToSpeech.SUCCESS && tts!=null){
                tts.setLanguage(new Locale("pt","BR"));
                tts.setPitch(1.35f); // mais aguda
                tts.setSpeechRate(1.05f);
                try {
                    Set<android.speech.tts.Voice> voices = tts.getVoices();
                    android.speech.tts.Voice best=null, bestFemaleBR=null, bestBR=null;
                    if(voices!=null){
                        for(android.speech.tts.Voice v: voices){
                            String loc = v.getLocale().toString().toLowerCase(Locale.ROOT); // ex: pt_br
                            String n = v.getName().toLowerCase(Locale.ROOT);
                            boolean isBR = loc.equals("pt_br") || loc.equals("pt-br") || n.contains("pt-br") || n.contains("pt_br") || n.contains("brasil") || n.contains("brazil") || n.contains("br_");
                            boolean isPT = loc.startsWith("pt_pt") || n.contains("pt-pt") || n.contains("portugal");
                            if(isPT) continue; // NUNCA pegar voz de Portugal
                            if(!isBR) continue; // Só aceitar Brasil
                            boolean female = n.contains("femin")||n.contains("female")||n.contains("luciana")||n.contains("camila")||n.contains("daniela")||n.contains("female")||n.contains("woman");
                            boolean male = n.contains("masc")||n.contains("male")||n.contains("daniel")||n.contains("felipe")||n.contains("man");
                            if(female && bestFemaleBR==null) bestFemaleBR=v;
                            if(!male && bestBR==null) bestBR=v;
                            if(best==null) best=v;
                        }
                    }
                    android.speech.tts.Voice chosen = (bestFemaleBR!=null)?bestFemaleBR:((bestBR!=null)?bestBR:best);
                    if(chosen!=null) tts.setVoice(chosen);
                    // Trava o idioma em Brasil, nunca Portugal
                    tts.setLanguage(new Locale("pt","BR"));
                } catch(Exception ignored) {}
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
