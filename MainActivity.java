package com.speedrun.app;
import android.app.PendingIntent;
import android.content.Intent;
import android.os.Bundle;
import android.speech.tts.TextToSpeech;
import android.webkit.JavascriptInterface;
import com.getcapacitor.BridgeActivity;
import java.util.Locale;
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
        try { tts = new TextToSpeech(this, s -> { if(s==TextToSpeech.SUCCESS && tts!=null){ tts.setLanguage(new Locale("pt","BR")); tts.setSpeechRate(1.0f); } }); } catch(Exception ignored) {}
    }
    public static void speakStatic(String txt){
        try { if(tts!=null && txt!=null && !txt.isEmpty()) tts.speak(txt, TextToSpeech.QUEUE_FLUSH, null, "sr"); } catch(Exception ignored) {}
    }
    public static void startGpsService(android.content.Context ctx){
        Intent i = new Intent(ctx, GpsForegroundService.class);
        i.setAction(GpsForegroundService.ACTION_START);
        if(android.os.Build.VERSION.SDK_INT>=android.os.Build.VERSION_CODES.O) ctx.startForegroundService(i); else ctx.startService(i);
    }
    public static void stopGpsService(android.content.Context ctx){
        Intent i = new Intent(ctx, GpsForegroundService.class);
        i.setAction(GpsForegroundService.ACTION_STOP);
        ctx.startService(i);
    }
}
