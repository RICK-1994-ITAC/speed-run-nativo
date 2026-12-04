package com.speedrun.app;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.os.Build;
import android.os.IBinder;
import android.os.Looper;
import androidx.annotation.Nullable;
import androidx.core.app.NotificationCompat;
import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationCallback;
import com.google.android.gms.location.LocationRequest;
import com.google.android.gms.location.LocationResult;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.Priority;

public class GpsForegroundService extends Service {
    public static final String CHANNEL_ID = "gps_channel";
    public static final String ACTION_LOCATION = "com.speedrun.LOCATION";
    private FusedLocationProviderClient fused;
    private LocationCallback callback;
    private NotificationManager nm;
    private double lastLat = 0, lastLng = 0;
    private float lastSpeed = 0;

    @Override
    public void onCreate() {
        super.onCreate();
        nm = getSystemService(NotificationManager.class);
        fused = LocationServices.getFusedLocationProviderClient(this);
        callback = new LocationCallback() {
            @Override
            public void onLocationResult(LocationResult result) {
                if (result == null || result.getLastLocation() == null) return;
                android.location.Location loc = result.getLastLocation();
                lastLat = loc.getLatitude(); lastLng = loc.getLongitude(); lastSpeed = loc.hasSpeed() ? loc.getSpeed() : 0;
                // 1. Envia broadcast para o MainActivity / WebView ler
                Intent b = new Intent(ACTION_LOCATION);
                b.putExtra("lat", lastLat); b.putExtra("lng", lastLng);
                b.putExtra("speed", (double) lastSpeed); b.putExtra("accuracy", (double) loc.getAccuracy());
                b.putExtra("time", loc.getTime());
                sendBroadcast(b);
                // 2. Atualiza a notificacao em cima com velocidade e coords - assim ela aparece SEMPRE
                atualizarNotificacao();
            }
        };
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        createChannel();
        startForeground(1, montarNotificacao("Speed Run - aguardando GPS..."));
        try {
            LocationRequest req = new LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 1000)
                .setMinUpdateIntervalMillis(1000)
                .setMaxUpdateDelayMillis(2000)
                .build();
            fused.requestLocationUpdates(req, callback, Looper.getMainLooper());
        } catch (SecurityException e) { e.printStackTrace(); }
        return START_STICKY;
    }

    private void createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel ch = new NotificationChannel(CHANNEL_ID, "Speed Run GPS", NotificationManager.IMPORTANCE_LOW);
            ch.setDescription("Mostra que a corrida esta gravando");
            if (nm != null) nm.createNotificationChannel(ch);
        }
    }

    private Notification montarNotificacao(String texto) {
        Intent open = new Intent(this, MainActivity.class);
        open.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent pi = PendingIntent.getActivity(this, 0, open, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        return new NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Speed Run - Gravando")
            .setContentText(texto)
            .setSmallIcon(android.R.drawable.ic_menu_mylocation)
            .setContentIntent(pi)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .build();
    }

    private void atualizarNotificacao() {
        if (nm == null) return;
        String t = "Lat " + String.format("%.5f", lastLat) + " - " + String.format("%.1f", lastSpeed * 3.6) + " km/h";
        nm.notify(1, montarNotificacao(t));
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        if (fused != null && callback != null) { try { fused.removeLocationUpdates(callback); } catch (Exception ignored) {} }
    }
    @Nullable @Override public IBinder onBind(Intent intent) { return null; }
}
