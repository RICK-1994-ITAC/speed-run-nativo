package com.speedrun.app;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.speech.tts.TextToSpeech;
import androidx.core.app.NotificationCompat;
import com.getcapacitor.Bridge;
import org.json.JSONObject;
import java.util.Locale;
public class GpsForegroundService extends Service {
    public static final String ACTION_START = "com.speedrun.app.START_GPS";
    public static final String ACTION_STOP = "com.speedrun.app.STOP_GPS";
    public static final String ACTION_PAUSE = "com.speedrun.app.PAUSE_GPS";
    public static final String ACTION_FINISH = "com.speedrun.app.FINISH_GPS";
    public static final String ACTION_OPEN = "com.speedrun.app.OPEN_APP";
    private static final String CHANNEL_ID = "speedrun-gps";
    private static final int NOTIF_ID = 1001;
    private static Bridge bridge;
    private static GpsForegroundService instance;
    private static String lastNotif = "Speed Run - GPS ativo";
    private static String voiceGender = "feminina";
    private static int voiceEverySec = 60;
    private static boolean voiceRunning = false;
    private static double voiceDist = 0;
    private static int voiceElapsed = 0;
    private static String voiceMode = "motivacional";
    private LocationManager locationManager;
    private LocationListener listener;
    private boolean running = false;
    private TextToSpeech tts;
    private Handler voiceHandler;
    private int lastAnnouncedElapsed = 0;
    private int lastAnnouncedKm = -1;
    public static void setBridge(Bridge b) { bridge = b; }
    public static void updateNotifStatic(String txt){ lastNotif = txt; try{ if(instance!=null) instance.updateNotification("Speed Run", txt); }catch(Exception ignored){} }
    public static void setVoiceConfigStatic(String json){
        try{
            if(json==null) return;
            JSONObject o = new JSONObject(json);
            if(o.has("gender")) voiceGender = o.getString("gender");
            if(o.has("every")) voiceEverySec = o.optInt("every", 60);
            if(voiceEverySec<30) voiceEverySec=30;
            if(o.has("mode")) voiceMode = o.getString("mode");
            voiceRunning = o.optBoolean("running", false);
            if(o.has("dist")) voiceDist = o.optDouble("dist", 0);
            if(o.has("elapsed")) voiceElapsed = o.optInt("elapsed", 0);
            if(instance!=null) instance.applyVoiceSettings();
        }catch(Exception ignored){}
    }
    @Override public void onCreate() { super.onCreate(); locationManager = (LocationManager) getSystemService(LOCATION_SERVICE); initTts(); }
    private void initTts(){
        try{ tts = new TextToSpeech(this, s -> { if(s==TextToSpeech.SUCCESS) applyVoiceSettings(); }); }catch(Exception ignored){}
    }
    private void applyVoiceSettings(){
        try{
            if(tts==null) return;
            tts.setLanguage(new Locale("pt","BR"));
            if("masculina".equals(voiceGender)){ tts.setPitch(0.85f); tts.setSpeechRate(1.0f); } else { tts.setPitch(1.35f); tts.setSpeechRate(1.05f); }
            try{
                java.util.Set<android.speech.tts.Voice> voices = tts.getVoices();
                if(voices!=null){
                    android.speech.tts.Voice best=null;
                    for(android.speech.tts.Voice v: voices){
                        String loc=v.getLocale().toString().toLowerCase(Locale.ROOT);
                        String n=v.getName().toLowerCase(Locale.ROOT);
                        if(loc.startsWith("pt_pt")||n.contains("portugal")) continue;
                        boolean isBR=loc.equals("pt_br")||n.contains("brasil")||n.contains("brazil");
                        if(!isBR) continue;
                        boolean female=n.contains("femin")||n.contains("female")||n.contains("luciana")||n.contains("camila");
                        boolean male=n.contains("masc")||n.contains("male")||n.contains("daniel");
                        if("masculina".equals(voiceGender) && male){ best=v; break; }
                        if("feminina".equals(voiceGender) && female){ best=v; break; }
                    }
                    if(best!=null) tts.setVoice(best);
                }
            }catch(Exception ignored){}
        }catch(Exception ignored){}
    }
    private void speakSvc(String txt){
        try{ if(tts!=null && txt!=null) tts.speak(txt, TextToSpeech.QUEUE_FLUSH, null, "sr-svc"); }catch(Exception ignored){}
    }
    private void startVoiceLoop(){
        if(voiceHandler!=null) return;
        voiceHandler = new Handler(Looper.getMainLooper());
        Runnable r = new Runnable(){
            @Override public void run(){
                try{
                    // Fala a cada intervalo mesmo com tela bloqueada, porque o serviço não pausa
                    if(running && voiceRunning){
                        int km = (int)Math.floor(voiceDist);
                        boolean byTime = (voiceElapsed - lastAnnouncedElapsed) >= voiceEverySec;
                        boolean byKm = (km != lastAnnouncedKm && km>0 && lastAnnouncedKm>=0);
                        if(byTime || byKm){
                            lastAnnouncedElapsed = voiceElapsed;
                            lastAnnouncedKm = km;
                            int min = voiceElapsed/60;
                            int sec = voiceElapsed%60;
                            String msg;
                            if("zoacao".equals(voiceMode)) msg = "E aí, tá andando ou tá passeando? Já são " + km + " quilômetros em " + min + " minutos. Bora!";
                            else msg = "Você já percorreu " + km + " quilômetros em " + min + " minutos e " + sec + " segundos. Continue assim, você consegue!";
                            speakSvc(msg);
                        }
                        if(lastAnnouncedKm<0) lastAnnouncedKm = km;
                    }
                }catch(Exception ignored){}
                if(voiceHandler!=null) voiceHandler.postDelayed(this, 10000);
            }
        };
        voiceHandler.postDelayed(r, 5000);
    }
    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        if(intent!=null){
            String a=intent.getAction();
            if(ACTION_STOP.equals(a)){ stopGps(); stopSelf(); return START_NOT_STICKY; }
            if(ACTION_PAUSE.equals(a)){ callJs("__onNotifAction('pause')"); return START_STICKY; }
            if(ACTION_FINISH.equals(a)){ callJs("__onNotifAction('finish')"); return START_STICKY; }
            if(ACTION_OPEN.equals(a)){ Intent open=new Intent(this, MainActivity.class); open.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_SINGLE_TOP); startActivity(open); return START_STICKY; }
        }
        startGps();
        return START_STICKY;
    }
    private void callJs(String js){
        try{ if(bridge!=null && bridge.getWebView()!=null) bridge.getWebView().post(() -> bridge.getWebView().evaluateJavascript(js, null)); }catch(Exception ignored){}
    }
    private void startGps() {
        if(running) return;
        running = true; instance = this;
        lastAnnouncedElapsed = 0; lastAnnouncedKm = -1;
        createChannel();
        startForeground(NOTIF_ID, buildNotification("Speed Run", lastNotif));
        startVoiceLoop();
        listener = new LocationListener() {
            @Override public void onLocationChanged(Location loc) { deliver(loc); }
            @Override public void onStatusChanged(String p, int s, Bundle e) {}
            @Override public void onProviderEnabled(String p) {}
            @Override public void onProviderDisabled(String p) {}
        };
        try {
            locationManager.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000, 1f, listener, Looper.getMainLooper());
            locationManager.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, 1000, 1f, listener, Looper.getMainLooper());
        } catch (SecurityException e) {}
    }
    private void deliver(Location loc) {
        try {
            JSONObject p = new JSONObject();
            p.put("lat", loc.getLatitude()); p.put("lng", loc.getLongitude());
            p.put("acc", loc.hasAccuracy() ? loc.getAccuracy() : 999);
            p.put("alt", loc.hasAltitude() ? Math.round(loc.getAltitude()) : JSONObject.NULL);
            p.put("speed", loc.hasSpeed() ? loc.getSpeed() * 3.6 : JSONObject.NULL);
            p.put("t", System.currentTimeMillis());
            String js = "window.__nativeGps && window.__nativeGps(" + p.toString() + ")";
            callJs(js);
            updateNotification("Speed Run", lastNotif);
        } catch (Exception ignored) {}
    }
    private void stopGps() {
        running = false;
        try { if (locationManager != null && listener != null) locationManager.removeUpdates(listener); } catch (Exception ignored) {}
        try { stopForeground(true); } catch (Exception ignored) {}
        try { if (tts!=null) { tts.stop(); } } catch (Exception ignored) {}
    }
    @Override public void onDestroy() { stopGps(); super.onDestroy(); }
    @Override public IBinder onBind(Intent intent) { return null; }
    private void createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel ch = new NotificationChannel(CHANNEL_ID, "Speed Run GPS", NotificationManager.IMPORTANCE_LOW);
            NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            if (nm != null) nm.createNotificationChannel(ch);
        }
    }
    private PendingIntent svcIntent(String action){
        Intent i = new Intent(this, GpsForegroundService.class); i.setAction(action);
        return PendingIntent.getService(this, action.hashCode(), i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }
    private android.graphics.Bitmap getLargeIcon(){ try{ int id=getResources().getIdentifier("ic_notif_large","drawable",getPackageName()); if(id==0) id=getResources().getIdentifier("ic_notif_large","mipmap",getPackageName()); if(id!=0) return android.graphics.BitmapFactory.decodeResource(getResources(), id); }catch(Exception ignored){} return null; }
    private int getIconRes(){ try{ int id = getResources().getIdentifier("ic_stat_run","drawable",getPackageName()); if(id==0) id = getResources().getIdentifier("ic_stat_run","mipmap",getPackageName()); if(id!=0) return id; }catch(Exception ignored){} return android.R.drawable.ic_menu_mylocation; }
    private Notification buildNotification(String title, String text) {
        Intent open = new Intent(this, MainActivity.class);
        open.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent pi = PendingIntent.getActivity(this, 0, open, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        return new NotificationCompat.Builder(this, CHANNEL_ID).setContentTitle(title).setContentText(text).setSmallIcon(getIconRes()).setLargeIcon(getLargeIcon()).setOngoing(true).setContentIntent(pi).setOnlyAlertOnce(true)
            .addAction(android.R.drawable.ic_media_pause, "Pausar", svcIntent(ACTION_PAUSE))
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Finalizar", svcIntent(ACTION_FINISH))
            .addAction(android.R.drawable.ic_menu_view, "Abrir", svcIntent(ACTION_OPEN))
            .build();
    }
    private void updateNotification(String title, String text) {
        try {
            NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            if (nm != null) nm.notify(NOTIF_ID, buildNotification(title, text));
        } catch (Exception ignored) {}
    }
}
