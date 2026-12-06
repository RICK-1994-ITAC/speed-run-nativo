package com.speedrun.app;

import android.app.Notification;
import android.app.PendingIntent;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Intent;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Build;
import android.os.Bundle;
import android.os.IBinder;
import android.os.Looper;
import androidx.core.app.NotificationCompat;
import com.getcapacitor.Bridge;
import org.json.JSONObject;

public class GpsForegroundService extends Service {
    public static final String ACTION_START = "com.speedrun.app.START_GPS";
    public static final String ACTION_STOP = "com.speedrun.app.STOP_GPS";
    private static final String CHANNEL_ID = "speedrun-gps";
    private static final int NOTIF_ID = 1001;
    private static Bridge bridge;
    private LocationManager locationManager;
    private LocationListener listener;
    private boolean running = false;
    public static void setBridge(Bridge b) { bridge = b; }
    @Override public void onCreate() { super.onCreate(); locationManager = (LocationManager) getSystemService(LOCATION_SERVICE); }
    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && ACTION_STOP.equals(intent.getAction())) { stopGps(); stopSelf(); return START_NOT_STICKY; }
        startGps();
        return START_STICKY;
    }
    private void startGps() { instance = this;
        if (running) return;
        running = true;
        createChannel();
        startForeground(NOTIF_ID, buildNotification("Speed Run - GPS ativo", "Gravando sua atividade..."));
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
            p.put("lat", loc.getLatitude());
            p.put("lng", loc.getLongitude());
            p.put("acc", loc.hasAccuracy() ? loc.getAccuracy() : 999);
            p.put("alt", loc.hasAltitude() ? Math.round(loc.getAltitude()) : JSONObject.NULL);
            p.put("speed", loc.hasSpeed() ? loc.getSpeed() * 3.6 : JSONObject.NULL);
            p.put("t", System.currentTimeMillis());
            String js = "window.__nativeGps && window.__nativeGps(" + p.toString() + ")";
            if (bridge != null && bridge.getWebView() != null) {
                bridge.getWebView().post(() -> bridge.getWebView().evaluateJavascript(js, null));
            }
            updateNotification("Speed Run - GPS ativo", "Gravando... toque para abrir o app");
        } catch (Exception ignored) {}
    }
    private void stopGps() {
        running = false;
        try { if (locationManager != null && listener != null) locationManager.removeUpdates(listener); } catch (Exception ignored) {}
        try { stopForeground(true); } catch (Exception ignored) {}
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
    private Notification buildNotification(String title, String text) {
        Intent open = new Intent(this, MainActivity.class);
        open.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent pi = PendingIntent.getActivity(this, 0, open, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        return new NotificationCompat.Builder(this, CHANNEL_ID).setContentTitle(title).setContentText(text).setSmallIcon(getIconRes()).setOngoing(true).setLargeIcon(getLargeIcon()).setContentIntent(pi).setOnlyAlertOnce(true).build();
    }
    private static String lastNotif = "Speed Run - GPS ativo";
    public static void updateNotifStatic(String txt){ lastNotif = txt; try{ if(instance!=null) instance.updateNotification("Speed Run", txt); }catch(Exception ignored){} }
    private static GpsForegroundService instance;
    private android.graphics.Bitmap getLargeIcon(){ try{ int id=getResources().getIdentifier("ic_notif_large","drawable",getPackageName()); if(id==0) id=getResources().getIdentifier("ic_notif_large","mipmap",getPackageName()); if(id!=0) return android.graphics.BitmapFactory.decodeResource(getResources(), id); }catch(Exception ignored){} return null; }
    private int getIconRes(){ try{ int id = getResources().getIdentifier("ic_stat_run","drawable",getPackageName()); if(id==0) id = getResources().getIdentifier("ic_stat_run","mipmap",getPackageName()); if(id!=0) return id; }catch(Exception ignored){} return android.R.drawable.ic_menu_mylocation; }
    private void updateNotification(String title, String text) {
        try {
            NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            if (nm != null) nm.notify(NOTIF_ID, buildNotification(title, text));
        } catch (Exception ignored) {}
    }
}
