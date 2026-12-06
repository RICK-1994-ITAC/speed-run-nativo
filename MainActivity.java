package com.speedrun.app;

import android.content.Intent;
import android.os.Bundle;
import com.getcapacitor.BridgeActivity;

public class MainActivity extends BridgeActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        GpsForegroundService.setBridge(getBridge());
    }
    public static void startGpsService(android.content.Context ctx) {
        Intent i = new Intent(ctx, GpsForegroundService.class);
        i.setAction(GpsForegroundService.ACTION_START);
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) ctx.startForegroundService(i);
        else ctx.startService(i);
    }
    public static void stopGpsService(android.content.Context ctx) {
        Intent i = new Intent(ctx, GpsForegroundService.class);
        i.setAction(GpsForegroundService.ACTION_STOP);
        ctx.startService(i);
    }
}
