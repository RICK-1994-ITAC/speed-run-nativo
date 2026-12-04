package com.speedrun.app;

import android.content.Intent;
import android.os.Bundle;
import com.getcapacitor.BridgeActivity;

public class MainActivity extends BridgeActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // O serviço nativo de GPS sobe junto com o app e fica vivo em 1º plano.
        // Ele manda cada ponto para o app via window.__nativeGps(...)
        GpsForegroundService.setBridge(getBridge());
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        // NÃO para o serviço aqui: se a atividade estiver correndo, o GPS continua.
    }

    public static void startGpsService(android.content.Context ctx) {
        Intent i = new Intent(ctx, GpsForegroundService.class);
        i.setAction(GpsForegroundService.ACTION_START);
        androidx.core.content.ContextCompat.startForegroundService(ctx, i);
    }

    public static void stopGpsService(android.content.Context ctx) {
        Intent i = new Intent(ctx, GpsForegroundService.class);
        i.setAction(GpsForegroundService.ACTION_STOP);
        ctx.startService(i);
    }
}
