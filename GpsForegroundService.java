package com.speedrun.app;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.location.Location;
import android.os.Build;
import android.os.IBinder;
import android.os.Looper;
import androidx.core.app.NotificationCompat;
import com.getcapacitor.Bridge;
import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationCallback;
import com.google.android.gms.location.LocationRequest;
import com.google.android.gms.location.LocationResult;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.Priority;
import org.json.JSONObject;

/**
 * Serviço NATIVO em primeiro plano.
 * Diferente do PWA, o Android não congela este serviço: o GPS continua
 * lendo com precisão mesmo com a tela bloqueada e o celular no bolso.
 * Cada ponto vai para o app via window.__nativeGps({...}) no WebView.
 */
public class GpsForegroundService extends Service {

    public static final String ACTION_START = "com.speedrun.app.START_GPS";
    public static final String ACTION_STOP = "com.speedrun.app.STOP_GPS";
    private static final String CHANNEL_ID = "speedrun-gps";
    private static final int NOTIF_ID = 1001;

    private static Bridge bridge;
    private FusedLocationProviderClient fused;
    private LocationCallback callback;
    private boolean running = false;

    public static void setBridge(Bridge b) { bridge = b; }

    @Override
    public void onCreate() {
        super.onCreate();
        fused = LocationServices.getFusedLocationProviderClient(this);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && ACTION_STOP.equals(intent.getAction())) {
            stopGps();
            stopSelf();
            return START_NOT_STICKY;
        }
        startGps();
        return START_STICKY; // se o sistema matar, ele recria o serviço sozinho
    }

    private void startGps() {
        if (running) return;
        running = true;
        createChannel();
        startForeground(NOTIF_ID, buildNotification("Speed Run — GPS ativo", "Gravando sua atividade..."));

        LocationRequest req = new LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 1000)
                .setMinUpdateIntervalMillis(1000)
                .setMinUpdateDistanceMeters(1f)
                .build();

        callback = new LocationCallback() {
            @Override
            public void onLocationResult(LocationResult result) {
                for (Location loc : result.getLocations()) deliver(loc);
            }
        };
        try {
            fused.requestLocationUpdates(req, callback, Looper.getMainLooper());
        } catch (SecurityException e) {
            // permissão ainda não concedida: o app pede na tela de gravar
        }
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
            updateNotification("Speed Run — GPS ativo",
                    "Gravando... toque para abrir o app");
        } catch (Exception ignored) {}
    }

    private void stopGps() {
        running = false;
        try { if (fused != null && callback != null) fused.removeLocationUpdates(callback); } catch (Exception ignored) {}
        stopForeground(true);
    }

    private void createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel ch = new NotificationChannel(CHANNEL_ID, "Speed Run — GPS",
                    NotificationManager.IMPORTANCE_LOW);
            ch.setDescription("Mantém o GPS ativo durante a atividade");
            getSystemService(NotificationManager.class).createNotificationChannel(ch);
        }
    }

    private Notification buildNotification(String title, String text) {
        Intent open = new Intent(this, MainActivity.class);
        open.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent pi = PendingIntent.getActivity(this, 0, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        return new NotificationCompat.Builder(this, CHANNEL_ID)
                .setContentTitle(title)
                .setContentText(text)
                .setSmallIcon(android.R.drawable.ic_menu_mylocation)
                .setContentIntent(pi)
                .setOngoing(true)
                .setCategory(NotificationCompat.CATEGORY_SERVICE)
                .build();
    }

    private void updateNotification(String title, String text) {
        try {
            getSystemService(NotificationManager.class).notify(NOTIF_ID, buildNotification(title, text));
        } catch (Exception ignored) {}
    }

    @Override
    public IBinder onBind(Intent intent) { return null; }

    @Override
    public void onDestroy() {
        stopGps();
        super.onDestroy();
    }
}
