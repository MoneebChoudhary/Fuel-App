package com.car.fuel;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Build;
import android.os.Bundle;
import android.os.IBinder;
import android.os.SystemClock;

/** Counts distance and fuel in the background. */
public class TripService extends Service implements LocationListener {
    private LocationManager gps;
    private boolean listening;
    private long lastFix;

    @Override
    public IBinder onBind(Intent i) { return null; }

    @Override
    public void onCreate() {
        super.onCreate();
        Trip.load(this);
        gps = (LocationManager) getSystemService(LOCATION_SERVICE);
        Notification.Builder b;
        if (Build.VERSION.SDK_INT >= 26) {
            getSystemService(NotificationManager.class).createNotificationChannel(
                    new NotificationChannel("trip", "Trip",
                            NotificationManager.IMPORTANCE_LOW));
            b = new Notification.Builder(this, "trip");
        } else {
            b = new Notification.Builder(this);
        }
        startForeground(1, b.setSmallIcon(android.R.drawable.ic_menu_mylocation)
                .setContentTitle("Trip Log is on")
                .setPriority(Notification.PRIORITY_MIN).build());
    }

    // called again when the app is opened, so a late permission is picked up
    @Override
    public int onStartCommand(Intent i, int flags, int id) {
        if (!listening && checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED) {
            try {
                gps.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000, 0, this);
                listening = true;
            } catch (Exception ignored) { }
        }
        return START_STICKY;
    }

    static void start(android.content.Context c) {
        Intent s = new Intent(c, TripService.class);
        if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(s);
        else c.startService(s);
    }

    @Override
    public void onLocationChanged(Location l) {
        if (!l.hasSpeed()) return;
        long now = SystemClock.elapsedRealtime();
        float gap = (now - lastFix) / 1000f;
        lastFix = now;
        float kmh = l.getSpeed() * 3.6f;
        Trip.speed = kmh < 3 ? 0 : Math.round(kmh);
        Trip.speedAt = now;
        // ignore GPS drift when standing and long signal gaps
        if (kmh >= 3 && gap > 0 && gap <= 3) Trip.add(kmh, gap);
    }

    @Override public void onStatusChanged(String p, int s, Bundle b) { }
    @Override public void onProviderEnabled(String p) { }
    @Override public void onProviderDisabled(String p) { }

    @Override
    public void onDestroy() {
        gps.removeUpdates(this);
        Trip.save();
        super.onDestroy();
    }
}
