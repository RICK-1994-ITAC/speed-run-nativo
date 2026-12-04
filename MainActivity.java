package com.speedrun.app;

import android.Manifest;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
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

    public class TTSInterface {
        @JavascriptInterface public void speak(String text){
            if(tts==null || text==null) return;
            try{ tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "speedrun"); }catch(Exception ignored){}
        }
        @JavascriptInterface public void setTipo(String tipo){
            if(tipo==null) return;
            getSharedPreferences("speedrun", MODE_PRIVATE).edit().putString("tipo_exercicio", tipo).apply();
            // Manda pro servico atualizar o titulo da notificacao
            try{
                Intent i = new Intent(MainActivity.this, GpsForegroundService.class);
                i.putExtra("tipo", tipo);
                if(Build.VERSION.SDK_INT>=Build.VERSION_CODES.O) startForegroundService(i); else startService(i);
            }catch(Exception ignored){}
        }
        @JavascriptInterface public boolean isNativeTTS(){ return true; }
    }

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // TTS nativo - e o que faz a voz funcionar no WebView, onde speechSynthesis nao tem voz
        tts = new TextToSpeech(this, status -> {
            if(status==TextToSpeech.SUCCESS){
                try{ tts.setLanguage(new Locale("pt","BR")); tts.setSpeechRate(1.0f); }catch(Exception ignored){}
            }
        });
        pedirPermissoes();
        iniciarServico();
        // Recebe GPS do servico e injeta dentro do WebView
        locReceiver = new BroadcastReceiver(){
            @Override public void onReceive(Context ctx, Intent intent){
                double lat=intent.getDoubleExtra("lat",0), lng=intent.getDoubleExtra("lng",0);
                double speed=intent.getDoubleExtra("speed",0), acc=intent.getDoubleExtra("accuracy",10);
                long time=intent.getLongExtra("time", System.currentTimeMillis());
                double dist=intent.getDoubleExtra("distance",0);
                try{
                    String js = "window.__onNativeLocation("+lat+","+lng+","+speed+","+acc+","+time+"); window.__nativeDistance="+dist+";";
                    getBridge().getWebView().post(() -> getBridge().getWebView().evaluateJavascript(js, null));
                }catch(Exception ignored){}
            }
        };
        IntentFilter f = new IntentFilter(GpsForegroundService.ACTION_LOCATION);
        if(Build.VERSION.SDK_INT>=33) registerReceiver(locReceiver, f, Context.RECEIVER_NOT_EXPORTED);
        else registerReceiver(locReceiver, f);
        // Expoe o TTS para o JS: window.AndroidTTS.speak("...")
        try{ getBridge().getWebView().addJavascriptInterface(new TTSInterface(), "AndroidTTS"); }catch(Exception ignored){}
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
        iniciarServico();
    }
    @Override protected void onDestroy(){
        try{ if(locReceiver!=null) unregisterReceiver(locReceiver); }catch(Exception ignored){}
        try{ if(tts!=null){ tts.stop(); tts.shutdown(); } }catch(Exception ignored){}
        super.onDestroy();
    }
}
