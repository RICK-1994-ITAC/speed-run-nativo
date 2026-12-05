package com.speedrun.app;

import android.Manifest;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.speech.tts.TextToSpeech;
import android.webkit.JavascriptInterface;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import com.getcapacitor.BridgeActivity;
import java.util.ArrayList;
import java.util.Locale;

public class MainActivity extends BridgeActivity {
    private static final int REQ = 1001;
    private TextToSpeech tts;
    private BroadcastReceiver locReceiver;
    private Handler handler = new Handler(Looper.getMainLooper());
    private int tentativasTTS = 0;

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
            // SO salva o tipo. NUNCA liga o servico aqui - senao a notificacao abre sozinha ao abrir o app.
            // O servico so liga em startGravacao(), que so o botao Gravar chama.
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

    // Tenta injetar o AndroidTTS varias vezes ate o WebView existir - antes era so 1 vez e o WebView ainda era nulo
    private void injetarTTS(){
        try{
            if(getBridge()!=null && getBridge().getWebView()!=null){
                getBridge().getWebView().addJavascriptInterface(new TTSInterface(), "AndroidTTS");
                getBridge().getWebView().evaluateJavascript("window.__androidTTSReady=true; window.dispatchEvent(new Event('android-tts-ready'));", null);
                return;
            }
        }catch(Exception ignored){}
        // Sem limite - tenta para sempre, porque o WebView perde a interface a cada navegacao
        handler.postDelayed(new Runnable(){ @Override public void run(){ injetarTTS(); } }, 500);
    }

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        tts = new TextToSpeech(this, status -> {
            if(status==TextToSpeech.SUCCESS){
                try{
                    tts.setLanguage(new Locale("pt","BR"));
                    tts.setPitch(1.15f); // menos grave
                    tts.setSpeechRate(1.05f);
                    // Tenta pegar voz feminina pt-BR (Luciana / feminina) se existir
                    try{
                        for(android.speech.tts.Voice v : tts.getVoices()){
                            String n = v.getName().toLowerCase();
                            if(v.getLocale().toString().startsWith("pt") && (n.contains("fem") || n.contains("luciana") || n.contains("female") || n.contains("mulher"))){
                                tts.setVoice(v); break;
                            }
                        }
                    }catch(Exception ignored){}
                }catch(Exception ignored){}
                // Avisa o JS quando cada frase termina - sem isso o app trava na 1a frase
                try{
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
        // NAO inicia o servico aqui - so quando apertar Gravar. Antes ele ligava sozinho ao abrir o app.
        locReceiver = new BroadcastReceiver(){
            @Override public void onReceive(Context ctx, Intent intent){
                double lat=intent.getDoubleExtra("lat",0);
                double lng=intent.getDoubleExtra("lng",0);
                double speed=intent.getDoubleExtra("speed",0);
                double acc=intent.getDoubleExtra("accuracy",10);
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
        // Injeta agora E repete ate pegar - nao depende do WebView estar pronto no onCreate
        injetarTTS();
        handler.postDelayed(new Runnable(){ @Override public void run(){ injetarTTS(); } }, 2000);
    }
    private void pedirPermissoes(){
        ArrayList<String> lista = new ArrayList<>();
        if(ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)!=PackageManager.PERMISSION_GRANTED) lista.add(Manifest.permission.ACCESS_FINE_LOCATION);
        if(ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION)!=PackageManager.PERMISSION_GRANTED) lista.add(Manifest.permission.ACCESS_COARSE_LOCATION);
        if(Build.VERSION.SDK_INT>=33 && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED) lista.add(Manifest.permission.POST_NOTIFICATIONS);
        if(!lista.isEmpty()) ActivityCompat.requestPermissions(this, lista.toArray(new String[0]), REQ);
    }
    private void iniciarServico(){
        try{
            Intent i = new Intent(this, GpsForegroundService.class);
            if(Build.VERSION.SDK_INT>=Build.VERSION_CODES.O) startForegroundService(i); else startService(i);
        }catch(Exception ignored){}
    }
    @Override public void onRequestPermissionsResult(int code, String[] perms, int[] res){
        super.onRequestPermissionsResult(code, perms, res);
        injetarTTS();
    }
    // PUBLICO - o BridgeActivity tem onResume/onStart publicos, protected quebra a compilacao
    @Override public void onResume(){
        super.onResume();
        tentativasTTS = 0;
        injetarTTS();
    }
    @Override public void onStart(){
        super.onStart();
        injetarTTS();
    }
}
