package com.car.fuel;

import android.content.Context;
import android.content.SharedPreferences;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Current trip plus the last three finished ones. */
class Trip {
    // Real averages of this car: speed (km/h) -> km per litre
    private static final float[] SPEED = {0, 30, 60, 80, 90, 100, 115, 130};
    private static final float[] KMPL = {17.5f, 17.5f, 21f, 24f, 24f, 20f, 19f, 18f};

    private static SharedPreferences prefs;
    static float km, litres, rate;
    static int speed;
    static long speedAt;
    private static long savedAt;

    static void load(Context c) {
        if (prefs != null) return;
        prefs = c.getApplicationContext().getSharedPreferences("trip", Context.MODE_PRIVATE);
        km = prefs.getFloat("km", 0);
        litres = prefs.getFloat("litres", 0);
        rate = prefs.getFloat("rate", 0);
    }

    static float average(float kmh) {
        for (int i = 1; i < SPEED.length; i++) {
            if (kmh <= SPEED[i]) {
                float part = (kmh - SPEED[i - 1]) / (SPEED[i] - SPEED[i - 1]);
                return KMPL[i - 1] + part * (KMPL[i] - KMPL[i - 1]);
            }
        }
        return KMPL[KMPL.length - 1];
    }

    static void add(float kmh, float seconds) {
        float d = kmh * seconds / 3600f;
        km += d;
        litres += d / average(kmh);
        if (System.currentTimeMillis() - savedAt > 5000) save();
    }

    static void save() {
        savedAt = System.currentTimeMillis();
        prefs.edit().putFloat("km", km).putFloat("litres", litres)
                .putFloat("rate", rate).apply();
    }

    // Newest goes to h0, the fourth oldest drops out
    static void reset() {
        if (km >= 0.1f) {
            String row = new SimpleDateFormat("d MMM", Locale.US).format(new Date()) + "|"
                    + String.format(Locale.US, "%.1f|%.2f|%.0f", km, litres, litres * rate);
            prefs.edit().putString("h2", prefs.getString("h1", ""))
                    .putString("h1", prefs.getString("h0", ""))
                    .putString("h0", row).apply();
        }
        km = 0;
        litres = 0;
        save();
    }

    static String history(int i) {
        return prefs.getString("h" + i, "");
    }
}
