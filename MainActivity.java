package com.speedrun.app;

import android.Manifest;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.os.Build;
import android.os.Bundle;
import android.speech.tts.TextToSpeech;
import android.webkit.JavascriptInterface;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import com.getcapacitor.BridgeActivity;
import java.util.ArrayList;
import java.util.Locale;

public class MainActivity extends BridgeActivity {
    private static final int REQ = 1001;
    private TextToSpeech tts;
    private BroadcastReceiver locReceiver;

    public class TTSInterface {
        @JavascriptInterface public void speak(String text){ speakId(text, "id-"+System.currentTimeMillis()); }
        @JavascriptInterface public void falar(String text){ speak(text); }
        @JavascriptInterface public void speakId(String text, String id){
            if(tts==null || text==null) return;
            if(text.trim().isEmpty()) return;
            try{ tts.speak(text, TextToSpeech.QUEUE_ADD, null, id); }catch(Exception ignored){}
        }
        @JavascriptInterface public void cancel(){ try{ if(tts!=null) tts.stop(); }catch(Exception ignored){} }
        @JavascriptInterface public void setTipo(String tipo){
            if(tipo==null) return;
            MainActivity.this.getSharedPreferences("speedrun", MODE_PRIVATE).edit().putString("tipo_exercicio", tipo).apply();
        }
        @JavascriptInterface public boolean isNativeTTS(){ return true; }
        @JavascriptInterface public void startGravacao(String tipo){
            if(tipo!=null && !tipo.isEmpty()) MainActivity.this.getSharedPreferences("speedrun", MODE_PRIVATE).edit().putString("tipo_exercicio", tipo).apply();
            try{
                Intent i = new Intent(MainActivity.this, GpsForegroundService.class);
                if(tipo!=null) i.putExtra("tipo", tipo);
                i.putExtra("reset", true);
                if(Build.VERSION.SDK_INT>=Build.VERSION_CODES.O) startForegroundService(i); else startService(i);
            }catch(Exception ignored){}
        }
        @JavascriptInterface public void pararGravacao(){
            try{
                Intent i = new Intent(MainActivity.this, GpsForegroundService.class);
                i.putExtra("stop", true);
                startService(i);
            }catch(Exception ignored){}
            try{ stopService(new Intent(MainActivity.this, GpsForegroundService.class)); }catch(Exception ignored){}
        }
    }

    private void injetarTTS(){
        try{
            if(getBridge()!=null && getBridge().getWebView()!=null){
                getBridge().getWebView().addJavascriptInterface(new TTSInterface(), "AndroidTTS");
                getBridge().getWebView().evaluateJavascript("window.__androidTTSReady=true; window.dispatchEvent(new Event('android-tts-ready'));", null);
            }
        }catch(Exception ignored){}
    }

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        tts = new TextToSpeech(this, status -> {
            if(status==TextToSpeech.SUCCESS){
                try{
                    tts.setLanguage(new Locale("pt","BR"));
                    tts.setPitch(1.15f); tts.setSpeechRate(1.05f);
                    try{
                        for(android.speech.tts.Voice v : tts.getVoices()){
                            String n = v.getName().toLowerCase();
                            if(v.getLocale().toString().startsWith("pt") && (n.contains("fem") || n.contains("luciana") || n.contains("female"))){ tts.setVoice(v); break; }
                        }
                    }catch(Exception ignored){}
                    tts.setOnUtteranceProgressListener(new android.speech.tts.UtteranceProgressListener(){
                        @Override public void onStart(String id){}
                        @Override public void onDone(String id){
                            try{
                                final String js = "window.__onTtsEnd('"+id.replace("'","")+"');";
                                if(getBridge()!=null && getBridge().getWebView()!=null) getBridge().getWebView().post(new Runnable(){ @Override public void run(){ try{ getBridge().getWebView().evaluateJavascript(js, null); }catch(Exception ignored){} } });
                            }catch(Exception ignored){}
                        }
                        @Override public void onError(String id){ onDone(id); }
                    });
                }catch(Exception ignored){}
            }
        });
        pedirPermissoes();
        locReceiver = new BroadcastReceiver(){
            @Override public void onReceive(Context ctx, Intent intent){
                double lat=intent.getDoubleExtra("lat",0), lng=intent.getDoubleExtra("lng",0);
                double speed=intent.getDoubleExtra("speed",0), acc=intent.getDoubleExtra("accuracy",10);
                long time=intent.getLongExtra("time", System.currentTimeMillis());
                double dist=intent.getDoubleExtra("distance",0);
                try{
                    final String js = "window.__onNativeLocation("+lat+","+lng+","+speed+","+acc+","+time+"); window.__nativeDistance="+dist+";";
                    if(getBridge()!=null && getBridge().getWebView()!=null){
                        getBridge().getWebView().post(new Runnable(){ @Override public void run(){ try{ getBridge().getWebView().evaluateJavascript(js, null); }catch(Exception ignored){} } });
                    }
                }catch(Exception ignored){}
            }
        };
        try{ registerReceiver(locReceiver, new IntentFilter(GpsForegroundService.ACTION_LOCATION)); }catch(Exception ignored){}
        // PONTO CERTO: injeta quando a pagina TERMINOU de carregar - antes era no onCreate com WebView nulo
        try{
            if(getBridge()!=null && getBridge().getWebView()!=null){
                getBridge().getWebView().setWebViewClient(new WebViewClient(){
                    @Override public void onPageFinished(WebView view, String url){ super.onPageFinished(view, url); injetarTTS(); }
                });
            }
        }catch(Exception ignored){}
        injetarTTS();
    }
    private void pedirPermissoes(){
        ArrayList<String> lista = new ArrayList<>();
        if(ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)!=PackageManager.PERMISSION_GRANTED) lista.add(Manifest.permission.ACCESS_FINE_LOCATION);
        if(ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION)!=PackageManager.PERMISSION_GRANTED) lista.add(Manifest.permission.ACCESS_COARSE_LOCATION);
        if(Build.VERSION.SDK_INT>=33 && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED) lista.add(Manifest.permission.POST_NOTIFICATIONS);
        if(!lista.isEmpty()) ActivityCompat.requestPermissions(this, lista.toArray(new String[0]), REQ);
    }
    @Override public void onRequestPermissionsResult(int code, String[] perms, int[] res){
        super.onRequestPermissionsResult(code, perms, res);
        injetarTTS();
    }
}
