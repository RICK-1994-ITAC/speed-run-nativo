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
    private static String voiceGender = "feminina";
    public static class NativeBridge {
        private final MainActivity act;
        public NativeBridge(MainActivity a) { this.act = a; }
        @JavascriptInterface public void updateNotif(String txt) { GpsForegroundService.updateNotifStatic(txt); }
        @JavascriptInterface public void speak(String txt) { speakStatic(txt); }
        @JavascriptInterface public void startGps() { startGpsService(act); }
        @JavascriptInterface public void stopGps() { stopGpsService(act); }
        @JavascriptInterface public void setVoiceGender(String g) { setVoiceGenderStatic(g); }
        @JavascriptInterface public void closeNotif() { GpsForegroundService.closeNotifStatic(); }
        @JavascriptInterface public void setVoiceConfig(String json) { GpsForegroundService.setVoiceConfigStatic(json); setVoiceGenderFromJson(json); }
        @JavascriptInterface public void saveToGallery(String base64, String filename, String mime) {
            try {
                byte[] data = android.util.Base64.decode(base64, android.util.Base64.DEFAULT);
                android.content.ContentValues v = new android.content.ContentValues();
                v.put(android.provider.MediaStore.MediaColumns.DISPLAY_NAME, filename);
                v.put(android.provider.MediaStore.MediaColumns.MIME_TYPE, mime != null ? mime : "image/png");
                boolean isVideo = mime != null && mime.startsWith("video");
                android.net.Uri coll = isVideo ? android.provider.MediaStore.Video.Media.EXTERNAL_CONTENT_URI : android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI;
                if (android.os.Build.VERSION.SDK_INT >= 29) v.put(android.provider.MediaStore.MediaColumns.RELATIVE_PATH, isVideo ? "Movies/Speed Run" : "Pictures/Speed Run");
                android.net.Uri uri = act.getContentResolver().insert(coll, v);
                if (uri != null) { java.io.OutputStream os = act.getContentResolver().openOutputStream(uri); os.write(data); os.close();
                    act.runOnUiThread(new Runnable(){ public void run(){ android.widget.Toast.makeText(act, "Salvo na galeria!", android.widget.Toast.LENGTH_LONG).show(); } });
                }
            } catch (Exception e) {
                try { act.runOnUiThread(new Runnable(){ public void run(){ android.widget.Toast.makeText(act, "Não consegui salvar na galeria", android.widget.Toast.LENGTH_LONG).show(); } }); } catch (Exception ignored) {}
            }
        }
        @JavascriptInterface public void requestPermissions() { act.requestStep1(); }
        @JavascriptInterface public void requestStep1() { act.requestStep1(); }
        @JavascriptInterface public void requestBackground() { act.requestBackground(); }
        @JavascriptInterface public void openAppSettings() { act.openAppSettings(); }
    }
    private static void setVoiceGenderFromJson(String json){
        try{ if(json!=null && json.contains("masculina")) setVoiceGenderStatic("masculina"); else if(json!=null && json.contains("feminina")) setVoiceGenderStatic("feminina"); }catch(Exception ignored){}
    }
    public static void setVoiceGenderStatic(String g){
        voiceGender = (g!=null && g.toLowerCase(Locale.ROOT).contains("masc")) ? "masculina" : "feminina";
        applyVoiceSettings();
    }
    private static void applyVoiceSettings(){
        try{
            if(tts==null) return;
            tts.setLanguage(new Locale("pt","BR"));
            if("masculina".equals(voiceGender)){ tts.setPitch(0.60f); tts.setSpeechRate(0.95f); }
            else { tts.setPitch(1.0f); tts.setSpeechRate(1.0f); }
            try{
                Set<android.speech.tts.Voice> voices = tts.getVoices();
                if(voices!=null){
                    android.speech.tts.Voice best=null;
                    for(android.speech.tts.Voice v: voices){
                        String loc=v.getLocale().toString().toLowerCase(Locale.ROOT);
                        String n=v.getName().toLowerCase(Locale.ROOT);
                        if(loc.startsWith("pt_pt")||n.contains("pt-pt")||n.contains("portugal")) continue;
                        boolean isBR=loc.equals("pt_br")||loc.equals("pt-br")||n.contains("pt-br")||n.contains("brasil")||n.contains("brazil");
                        if(!isBR) continue;
                        boolean female=n.contains("femin")||n.contains("female")||n.contains("luciana")||n.contains("camila")||n.contains("woman");
                        boolean male=n.contains("masc")||n.contains("male")||n.contains("daniel")||n.contains("felipe")||n.contains("google")&&n.contains("masculino")||n.contains("pt-br-x-");
                        if("masculina".equals(voiceGender) && male){ best=v; break; }
                        if("feminina".equals(voiceGender) && female){ best=v; break; }
                        if(best==null && !female && !male) best=v;
                    }
                    if(best!=null) tts.setVoice(best);
                }
            }catch(Exception ignored){}
        }catch(Exception ignored){}
    }
    // PASSO 1: localização em uso + notificações + atividade — SEM background junto (o Android descarta o background se vier junto)
    public void requestStep1(){
        try{
            java.util.ArrayList<String> need=new java.util.ArrayList<>();
            if(checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)!=PackageManager.PERMISSION_GRANTED) need.add(Manifest.permission.ACCESS_FINE_LOCATION);
            if(checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION)!=PackageManager.PERMISSION_GRANTED) need.add(Manifest.permission.ACCESS_COARSE_LOCATION);
            if(Build.VERSION.SDK_INT>=33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED) need.add(Manifest.permission.POST_NOTIFICATIONS);
            if(Build.VERSION.SDK_INT>=29 && checkSelfPermission(Manifest.permission.ACTIVITY_RECOGNITION)!=PackageManager.PERMISSION_GRANTED) need.add(Manifest.permission.ACTIVITY_RECOGNITION);
            if(need.isEmpty()){ notifyPermJs(1, true); return; }
            requestPermissions(need.toArray(new String[0]), 1001);
        }catch(Exception ignored){}
    }
    // PASSO 2: SÓ background, SÓ depois que o foreground foi liberado — é assim que o Android aceita
    public void requestBackground(){
        try{
            if(Build.VERSION.SDK_INT<29){ notifyPermJs(2, true); return; }
            if(checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)!=PackageManager.PERMISSION_GRANTED){ notifyPermJs(2, false); return; }
            if(checkSelfPermission(Manifest.permission.ACCESS_BACKGROUND_LOCATION)==PackageManager.PERMISSION_GRANTED){ notifyPermJs(2, true); return; }
            requestPermissions(new String[]{Manifest.permission.ACCESS_BACKGROUND_LOCATION}, 1002);
        }catch(Exception ignored){}
    }
    public void requestAllPermissions(){ requestStep1(); }
    public void openAppSettings(){
        try{
            Intent i = new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
            i.setData(android.net.Uri.fromParts("package", getPackageName(), null));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
        }catch(Exception ignored){}
    }
    private void notifyPermJs(final int step, final boolean granted){
        try{
            runOnUiThread(new Runnable(){ @Override public void run(){
                try{ getBridge().getWebView().evaluateJavascript("if(window.srPermStepDone) window.srPermStepDone("+step+","+(granted?"true":"false")+");", null); }catch(Exception ignored){}
            }});
        }catch(Exception ignored){}
    }
    @Override public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults){
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        try{
            boolean all=true;
            for(int r : grantResults){ if(r!=PackageManager.PERMISSION_GRANTED) all=false; }
            // Se o usuário negou com "não perguntar de novo", o sistema não mostra mais o aviso — o JS mostra o botão Configurações
            if(requestCode==1001) notifyPermJs(1, all);
            if(requestCode==1002) notifyPermJs(2, all);
        }catch(Exception ignored){}
    }
    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        GpsForegroundService.setBridge(getBridge());
        try { getBridge().getWebView().addJavascriptInterface(new NativeBridge(this), "SpeedRunNative"); } catch (Exception ignored) {}
        // NÃO pede permissão sozinho — a tela de permissões do app pede quando o usuário apertar LIBERAR
        try {
            tts = new TextToSpeech(this, new TextToSpeech.OnInitListener() {
                @Override public void onInit(int s) { if(s==TextToSpeech.SUCCESS) applyVoiceSettings(); }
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
