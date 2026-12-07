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
    public static final String ACTION_CLOSE = "com.speedrun.app.CLOSE_NOTIF";
    public static void closeNotifStatic(){ try{ if(instance!=null){ instance.notifHidden=true; try{ android.app.NotificationManager nm=(android.app.NotificationManager) instance.getSystemService(NOTIFICATION_SERVICE); if(nm!=null) nm.cancel(NOTIF_ID); }catch(Exception ignored){} instance.stopForeground(true); } }catch(Exception ignored){} }
    private static final String CHANNEL_ID = "speedrun-gps";
    private static final int NOTIF_ID = 1001;
    private static Bridge bridge;
    private static GpsForegroundService instance;
    private static String lastNotif = "Speed Run - GPS ativo";
    private static String voiceGender = "feminina";
    private static int voiceEverySec = 60;
    private static int voiceEveryKm = 0;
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
    private long svcStartMs = 0;
    private long svcPausedMs = 0;
    private boolean svcPaused = false;
    private double svcDistKm = 0;
    private Location svcLastLoc = null;
    private int svcLastAnnouncedKm = -1;
    private int svcLastAnnouncedMin = -1;
    private boolean notifHidden = false;
    private int lastAnnouncedKm = -1;
    private long nextVoiceAtMs = 0;
    private int lastSyncedElapsed = -1;
    private long lastSyncWallMs = 0;
    public static void setBridge(Bridge b) { bridge = b; }
    public static void updateNotifStatic(String txt){ lastNotif = txt; try{ if(instance!=null && instance.notifHidden) return; }catch(Exception ignored){} try{ if(instance!=null) instance.updateNotification("Speed Run", txt); }catch(Exception ignored){} }
    public static void setVoiceConfigStatic(String json){
        try{
            if(json==null) return;
            JSONObject o = new JSONObject(json);
            if(o.has("gender")) voiceGender = o.getString("gender");
            if(o.has("everySec")) voiceEverySec = o.optInt("everySec", 60);
            if(o.has("everyKm")) voiceEveryKm = o.optInt("everyKm", 0);
            if(o.has("every")){ String ev=o.optString("every",""); if(ev.startsWith("min")){ try{ voiceEverySec=Integer.parseInt(ev.substring(3))*60; voiceEveryKm=0; }catch(Exception ignored){} } else if(ev.startsWith("km")){ try{ voiceEveryKm=Integer.parseInt(ev.substring(2)); voiceEverySec=0; }catch(Exception ignored){} } }
            if(o.has("paused") && instance!=null){ boolean p=o.optBoolean("paused", false); if(p && !instance.svcPaused){ instance.svcPaused=true; instance.svcPausedMs=System.currentTimeMillis(); } else if(!p && instance.svcPaused){ instance.svcPaused=false; if(instance.svcPausedMs>0){ instance.svcStartMs += (System.currentTimeMillis()-instance.svcPausedMs); instance.svcPausedMs=0; } } }
            if(voiceEverySec<30) voiceEverySec=30;
            if(o.has("mode")) voiceMode = o.getString("mode");
            voiceRunning = o.optBoolean("running", false);
            if(o.has("dist")) voiceDist = o.optDouble("dist", 0);
            if(o.has("elapsed")){ voiceElapsed = o.optInt("elapsed", 0); try{ if(instance!=null && o.optBoolean("running", false) && !instance.svcPaused && voiceElapsed>=0){ if(voiceElapsed < instance.lastSyncedElapsed){ instance.lastSyncedElapsed = voiceElapsed; } else if(voiceElapsed > instance.lastSyncedElapsed){ long wantStart = System.currentTimeMillis() - (long)voiceElapsed*1000L; if(instance.lastSyncedElapsed < 0 || Math.abs(wantStart - instance.svcStartMs) > 2000L){ instance.svcStartMs = wantStart; if(instance.nextVoiceAtMs <= 0) instance.nextVoiceAtMs = instance.svcStartMs + (long)voiceEverySec*1000L; } instance.lastSyncedElapsed = voiceElapsed; } } }catch(Exception ignored){} }
            if(instance!=null){ instance.applyVoiceSettings(); try{ if(instance.voiceHandler==null) instance.startVoiceLoop(); }catch(Exception ignored){} }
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
            if("masculina".equals(voiceGender)){ tts.setPitch(0.60f); tts.setSpeechRate(0.95f); } else { tts.setPitch(1.0f); tts.setSpeechRate(1.0f); }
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
                    // Relógio próprio: não depende do JS (que pausa quando bloqueia)
                    if(running && !svcPaused && voiceRunning){
                        long now = System.currentTimeMillis();
                        int elapsedSec = (int)((now - svcStartMs)/1000);
                        // Converte voiceEvery: JS manda "every" em segundos ou "km1/min1" via setVoiceConfig? Usa everySec
                        int everySec = voiceEverySec;
                        // Se o JS mandou string tipo "min1" ou "km1", setVoiceConfig já converteu? Garante mínimo
                        if(everySec<30) everySec=30;
                        int curMin = elapsedSec/60;
                        int curKm = (int)Math.floor(svcDistKm);
boolean byTime = false;
                        if(voiceEveryKm<=0 && everySec>=30){
                            if(nextVoiceAtMs<=0) nextVoiceAtMs = svcStartMs + (long)everySec*1000L;
                            if(now >= nextVoiceAtMs) byTime = true;
                        }
                        boolean byKm = false; if(voiceEveryKm>0){ byKm = (curKm>0 && (curKm % voiceEveryKm)==0 && curKm!=svcLastAnnouncedKm); }
                        if(byTime || byKm){
                            if(byTime){ if(nextVoiceAtMs <= now) nextVoiceAtMs += (long)everySec*1000L; if(nextVoiceAtMs <= now) nextVoiceAtMs = now + (long)everySec*1000L; }
                            svcLastAnnouncedMin = curMin;
                            svcLastAnnouncedKm = curKm; lastAnnouncedElapsed = elapsedSec;
                            int min = elapsedSec/60;
                            int sec = elapsedSec%60;
                            String msg;
                            if("zoacao".equals(voiceMode)) msg = "E aí, tá andando ou tá passeando? Já são " + String.format(Locale.US, "%.1f", svcDistKm).replace(".",",") + " quilômetros em " + min + " minutos. Bora!";
                            else msg = "Você já percorreu " + String.format(Locale.US, "%.1f", svcDistKm).replace(".",",") + " quilômetros em " + min + " minutos e " + sec + " segundos. Continue assim, você consegue!";
                            speakSvc(msg);
                        }
                        if(svcLastAnnouncedKm<0) svcLastAnnouncedKm = curKm;
                        if(svcLastAnnouncedMin<0) svcLastAnnouncedMin = curMin;
                    }
                }catch(Exception ignored){}
                if(voiceHandler!=null) voiceHandler.postDelayed(this, 1000);
            }
        };
        voiceHandler.postDelayed(r, 1000);
    }
    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        if(intent!=null){
            String a=intent.getAction();
            if(ACTION_STOP.equals(a)){ stopGps(); stopSelf(); return START_NOT_STICKY; }
            if(ACTION_PAUSE.equals(a)){ svcPaused = !svcPaused; if(svcPaused) svcPausedMs = System.currentTimeMillis(); else if(svcPausedMs>0){ svcStartMs += (System.currentTimeMillis()-svcPausedMs); svcPausedMs=0; } callJs("__onNotifAction('pause')"); return START_STICKY; }
            if(ACTION_CLOSE.equals(a)){ notifHidden=true; try{ android.app.NotificationManager nm2=(android.app.NotificationManager) getSystemService(NOTIFICATION_SERVICE); if(nm2!=null) nm2.cancel(NOTIF_ID); }catch(Exception ignored){} try{ stopForeground(true); }catch(Exception ignored){} callJs("__onNotifAction('close')"); return START_STICKY; }
            if(ACTION_FINISH.equals(a)){ callJs("__onNotifAction('finish')"); return START_STICKY; }
            if(ACTION_OPEN.equals(a)){ try{ Intent open=new Intent(this, MainActivity.class); open.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_REORDER_TO_FRONT|Intent.FLAG_ACTIVITY_SINGLE_TOP|Intent.FLAG_ACTIVITY_CLEAR_TOP); startActivity(open); }catch(Exception ignored){} return START_STICKY; }
        }
        startGps();
        return START_STICKY;
    }
    private void callJs(String js){
        try{ if(bridge!=null && bridge.getWebView()!=null) bridge.getWebView().post(() -> bridge.getWebView().evaluateJavascript(js, null)); }catch(Exception ignored){}
    }
    private void startGps() {
        if(running) return;
        running = true; instance = this; notifHidden=false; lastAnnouncedElapsed=0; nextVoiceAtMs=0; lastSyncedElapsed=-1; svcStartMs = System.currentTimeMillis(); svcPaused=false; svcPausedMs=0; svcDistKm=0; svcLastLoc=null; svcLastAnnouncedKm=-1; svcLastAnnouncedMin=-1;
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
            // Distância própria do serviço (não depende do JS)
            if(svcLastLoc!=null && !svcPaused){
                float[] res = new float[1];
                Location.distanceBetween(svcLastLoc.getLatitude(), svcLastLoc.getLongitude(), loc.getLatitude(), loc.getLongitude(), res);
                double dKm = res[0]/1000.0;
                // Filtro: ignora salto impossível (>45 km/h para corrida, >90 para pedal)
                double dtH = Math.max(1, (System.currentTimeMillis()-svcLastLoc.getTime())/1000.0)/3600.0;
                double spd = dKm/Math.max(0.0001, dtH);
                if(spd<=90) svcDistKm += dKm;
            }
            svcLastLoc = loc;
            JSONObject p = new JSONObject();
            p.put("lat", loc.getLatitude()); p.put("lng", loc.getLongitude());
            p.put("acc", loc.hasAccuracy() ? loc.getAccuracy() : 999);
            p.put("alt", loc.hasAltitude() ? Math.round(loc.getAltitude()) : JSONObject.NULL);
            p.put("speed", loc.hasSpeed() ? loc.getSpeed() * 3.6 : JSONObject.NULL);
            p.put("t", System.currentTimeMillis());
            String js = "window.__nativeGps && window.__nativeGps(" + p.toString() + ")";
            callJs(js);
            if(!notifHidden) updateNotification("Speed Run", lastNotif);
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
        open.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT | Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent pi = PendingIntent.getActivity(this, 100, open, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Intent openAction = new Intent(this, MainActivity.class);
        openAction.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT | Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent openPi = PendingIntent.getActivity(this, 101, openAction, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        return new NotificationCompat.Builder(this, CHANNEL_ID).setContentTitle(title).setContentText(text).setSmallIcon(getIconRes()).setLargeIcon(getLargeIcon()).setOngoing(true).setContentIntent(pi).setOnlyAlertOnce(true)
            .addAction(android.R.drawable.ic_media_pause, "Pausar", svcIntent(ACTION_PAUSE))
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Fechar", svcIntent(ACTION_CLOSE))
            .addAction(android.R.drawable.ic_menu_view, "Abrir", openPi)
            .build();
    }
    private void updateNotification(String title, String text) {
        try {
            NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            if (nm != null) nm.notify(NOTIF_ID, buildNotification(title, text));
        } catch (Exception ignored) {}
    }
}
