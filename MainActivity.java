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
        public NativeBridge(MainActivity a) { this.act = a; }
        @JavascriptInterface public void updateNotif(String txt) { GpsForegroundService.updateNotifStatic(txt); }
        @JavascriptInterface public void speak(String txt) { speakStatic(txt); }
        @JavascriptInterface public void startGps() { startGpsService(act); }
        @JavascriptInterface public void stopGps() { stopGpsService(act); }
    }
    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        GpsForegroundService.setBridge(getBridge());
        try { getBridge().getWebView().addJavascriptInterface(new NativeBridge(this), "SpeedRunNative"); } catch (Exception ignored) {}
        try {
            java.util.ArrayList<String> need = new java.util.ArrayList<>();
            if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) need.add(Manifest.permission.ACCESS_FINE_LOCATION);
            if (checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) need.add(Manifest.permission.ACCESS_COARSE_LOCATION);
            if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) need.add(Manifest.permission.POST_NOTIFICATIONS);
            if (Build.VERSION.SDK_INT >= 29 && checkSelfPermission(Manifest.permission.ACCESS_BACKGROUND_LOCATION) != PackageManager.PERMISSION_GRANTED) need.add(Manifest.permission.ACCESS_BACKGROUND_LOCATION);
            if (!need.isEmpty()) requestPermissions(need.toArray(new String[0]), 1001);
        } catch (Exception ignored) {}
        try {
            tts = new TextToSpeech(this, new TextToSpeech.OnInitListener() {
                @Override public void onInit(int s) {
                    if (s != TextToSpeech.SUCCESS || tts == null) return;
                    tts.setLanguage(new Locale("pt", "BR"));
                    tts.setPitch(1.35f);
                    tts.setSpeechRate(1.05f);
                    try {
                        Set<android.speech.tts.Voice> voices = tts.getVoices();
                        android.speech.tts.Voice bestFemaleBR = null;
                        android.speech.tts.Voice bestBR = null;
                        if (voices != null) {
                            for (android.speech.tts.Voice v : voices) {
                                String loc = v.getLocale().toString().toLowerCase(Locale.ROOT);
                                String n = v.getName().toLowerCase(Locale.ROOT);
                                boolean isPT = loc.startsWith("pt_pt") || n.contains("pt-pt") || n.contains("portugal");
                                if (isPT) continue;
                                boolean isBR = loc.equals("pt_br") || loc.equals("pt-br") || n.contains("pt-br") || n.contains("pt_br") || n.contains("brasil") || n.contains("brazil");
                                if (!isBR) continue;
                                boolean female = n.contains("femin") || n.contains("female") || n.contains("luciana") || n.contains("camila") || n.contains("daniela") || n.contains("woman");
                                boolean male = n.contains("masc") || n.contains("male") || n.contains("daniel") || n.contains("felipe");
                                if (female && bestFemaleBR == null) bestFemaleBR = v;
                                if (!male && bestBR == null) bestBR = v;
                            }
                        }
                        android.speech.tts.Voice chosen = (bestFemaleBR != null) ? bestFemaleBR : bestBR;
                        if (chosen != null) tts.setVoice(chosen);
                        tts.setLanguage(new Locale("pt", "BR"));
                    } catch (Exception ignored) {}
                }
            });
        } catch (Exception ignored) {}
    }
    public static void speakStatic(String txt) {
        try { if (tts != null && txt != null && !txt.isEmpty()) tts.speak(txt, TextToSpeech.QUEUE_FLUSH, null, "sr"); } catch (Exception ignored) {}
    }
    public static void startGpsService(android.content.Context ctx) {
        Intent i = new Intent(ctx, GpsForegroundService.class);
        i.setAction(GpsForegroundService.ACTION_START);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) ctx.startForegroundService(i); else ctx.startService(i);
    }
    public static void stopGpsService(android.content.Context ctx) {
        Intent i = new Intent(ctx, GpsForegroundService.class);
        i.setAction(GpsForegroundService.ACTION_STOP);
        ctx.startService(i);
    }
}
