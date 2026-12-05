package com.speedrun.app;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.Handler;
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
    private Handler handler = new Handler(Looper.getMainLooper());
    private Runnable ticker;
    private long startTime = 0;
    private double totalDistM = 0;
    private double lastLat = 0, lastLng = 0;
    private boolean hasLast = false;

    @Override public void onCreate() {
        super.onCreate();
        nm = getSystemService(NotificationManager.class);
        fused = LocationServices.getFusedLocationProviderClient(this);
        startTime = System.currentTimeMillis();
        callback = new LocationCallback() {
            @Override public void onLocationResult(LocationResult result) {
                if (result == null || result.getLastLocation() == null) return;
                android.location.Location loc = result.getLastLocation();
                double lat = loc.getLatitude(), lng = loc.getLongitude();
                if (hasLast) {
                    float[] r = new float[1];
                    android.location.Location.distanceBetween(lastLat, lastLng, lat, lng, r);
                    if (r[0] < 200 && loc.getAccuracy() < 50) totalDistM += r[0];
                }
                lastLat = lat; lastLng = lng; hasLast = true;
                Intent b = new Intent(ACTION_LOCATION);
                b.putExtra("lat", lat); b.putExtra("lng", lng);
                b.putExtra("speed", (double)(loc.hasSpeed()?loc.getSpeed():0));
                b.putExtra("accuracy", (double)loc.getAccuracy());
                b.putExtra("time", loc.getTime());
                b.putExtra("distance", totalDistM);
                sendBroadcast(b);
                atualizarNotificacao();
            }
        };
        // Atualiza tempo a cada 1s mesmo parado
        ticker = new Runnable(){ @Override public void run(){ atualizarNotificacao(); handler.postDelayed(this, 1000); } };
        handler.post(ticker);
    }

    private String tipo(){
        try{
            SharedPreferences sp = getSharedPreferences("speedrun", MODE_PRIVATE);
            String t = sp.getString("tipo_exercicio", "Corrida");
            if(t==null||t.isEmpty()) return "Corrida";
            return t;
        }catch(Exception e){ return "Corrida"; }
    }
    private String tempo(){
        long s = (System.currentTimeMillis()-startTime)/1000;
        long h=s/3600, m=(s%3600)/60, ss=s%60;
        if(h>0) return String.format("%02d:%02d:%02d",h,m,ss);
        return String.format("%02d:%02d",m,ss);
    }
    private String dist(){
        if(totalDistM>=1000) return String.format("%.2f km", totalDistM/1000.0);
        return String.format("%.0f m", totalDistM);
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        // Se veio ordem de parar (botao Fechar / Parar), some a notificacao e mata o servico
        if(intent!=null && intent.getBooleanExtra("stop", false)){
            if(handler!=null && ticker!=null) handler.removeCallbacks(ticker);
            try{ if(fused!=null && callback!=null) fused.removeLocationUpdates(callback); }catch(Exception ignored){}
            stopForeground(true);
            stopSelf();
            return START_NOT_STICKY;
        }
        createChannel();
        // Zera tempo e distancia a cada nova gravacao
        startTime = System.currentTimeMillis(); totalDistM = 0; hasLast = false;
        if(intent!=null && intent.hasExtra("tipo")){ getSharedPreferences("speedrun",MODE_PRIVATE).edit().putString("tipo_exercicio", intent.getStringExtra("tipo")).apply(); }
        if(intent!=null && intent.hasExtra("reset") && intent.getBooleanExtra("reset",false)){ startTime=System.currentTimeMillis(); totalDistM=0; hasLast=false; }
        startForeground(1, montarNotificacao(tipo()+" - aguardando GPS..."));
        try{
            LocationRequest req = new LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 1000).setMinUpdateIntervalMillis(1000).setMaxUpdateDelayMillis(2000).build();
            fused.requestLocationUpdates(req, callback, Looper.getMainLooper());
        }catch(SecurityException e){ e.printStackTrace(); }
        return START_STICKY;
    }
    private void createChannel(){
        if(Build.VERSION.SDK_INT>=Build.VERSION_CODES.O){
            NotificationChannel ch = new NotificationChannel(CHANNEL_ID,"Speed Run GPS",NotificationManager.IMPORTANCE_DEFAULT);
            ch.setDescription("Corrida em andamento");
            if(nm!=null) nm.createNotificationChannel(ch);
        }
    }
    private Notification montarNotificacao(String texto){
        Intent open = new Intent(this, MainActivity.class);
        open.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP|Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent pi = PendingIntent.getActivity(this,0,open,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        return new NotificationCompat.Builder(this,CHANNEL_ID)
            .setContentTitle("Speed Run - Gravando")
            .setContentText(texto)
            .setSmallIcon(android.R.drawable.ic_menu_mylocation)
            .setContentIntent(pi).setOngoing(true).setOnlyAlertOnce(true).build();
    }
    private String ritmo(){
        if(totalDistM < 50) return "--:-- /km";
        long s = (System.currentTimeMillis()-startTime)/1000;
        double km = totalDistM/1000.0;
        if(km<=0) return "--:-- /km";
        long pace = (long)(s / km);
        return String.format("%02d:%02d /km", pace/60, pace%60);
    }
    private void atualizarNotificacao(){
        if(nm==null) return;
        // Formato pedido: Tipo + tempo + distancia + ritmo - SEM latitude
        String t = tipo() + " - " + tempo() + " - " + dist() + " - " + ritmo();
        nm.notify(1, montarNotificacao(t));
    }
    @Override public void onDestroy(){
        super.onDestroy();
        if(handler!=null && ticker!=null) handler.removeCallbacks(ticker);
        if(fused!=null && callback!=null){ try{ fused.removeLocationUpdates(callback);}catch(Exception ignored){} }
    }
    @Nullable @Override public IBinder onBind(Intent intent){ return null; }
}
