package com.car.fuel;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.SystemClock;
import android.text.InputType;
import android.view.Gravity;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TableLayout;
import android.widget.TableRow;
import android.widget.TextView;
import java.util.Locale;

/** Car and speed on the left, a small quiet log on the right. */
public class TripActivity extends Activity {
    private final Handler handler = new Handler();
    private GaugeView gauge;
    private TextView cost, details;
    private TableLayout table;

    private final Runnable update = new Runnable() {
        @Override
        public void run() {
            boolean fix = Trip.speedAt > 0
                    && SystemClock.elapsedRealtime() - Trip.speedAt < 5000;
            gauge.setSpeed(fix ? Trip.speed : 0, fix);
            cost.setText(Trip.rate > 0
                    ? String.format(Locale.US, "%.0f", Trip.litres * Trip.rate) : "Set rate");
            String avg = Trip.litres > 0
                    ? String.format(Locale.US, "%.1f", Trip.km / Trip.litres) : "--";
            details.setText(String.format(Locale.US, "%.1f km  |  %.2f L  |  %s km/l",
                    Trip.km, Trip.litres, avg));
            handler.postDelayed(this, 1000);
        }
    };

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        Trip.load(this);
        LinearLayout screen = new LinearLayout(this);
        screen.setBackgroundColor(0xFF0B1220);
        gauge = new GaugeView(this);
        screen.addView(gauge, new LinearLayout.LayoutParams(0, -1, 3));

        LinearLayout side = new LinearLayout(this);
        side.setOrientation(LinearLayout.VERTICAL);
        side.setGravity(Gravity.CENTER);
        side.setPadding(8, 8, 16, 8);
        cost = text(22, 0xFFB0BEC5);
        details = text(13, 0xFF78909C);
        side.addView(cost);
        side.addView(details);

        LinearLayout buttons = new LinearLayout(this);
        buttons.setGravity(Gravity.CENTER);
        buttons.addView(button("Rate", this::editRate));
        buttons.addView(button("Reset", () -> new AlertDialog.Builder(this)
                .setMessage("Save this trip and start a new one?")
                .setPositiveButton("Reset", (d, w) -> {
                    Trip.reset();
                    showHistory();
                })
                .setNegativeButton("Cancel", null)
                .show()));
        side.addView(buttons);

        table = new TableLayout(this);
        table.setStretchAllColumns(true);
        side.addView(table, new LinearLayout.LayoutParams(-1, -2));
        screen.addView(side, new LinearLayout.LayoutParams(0, -1, 2));
        setContentView(screen);
        showHistory();

        TripService.start(this);
        if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)
                != PackageManager.PERMISSION_GRANTED)
            requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION}, 1);
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] p, int[] r) {
        TripService.start(this);
    }

    private void showHistory() {
        table.removeAllViews();
        row("Reset", "km", "L", "Cost");
        for (int i = 0; i < 3; i++) {
            String[] v = Trip.history(i).split("\\|");
            if (v.length == 4) row(v[0], v[1], v[2], v[3]);
        }
    }

    private void row(String... values) {
        TableRow r = new TableRow(this);
        for (String v : values) {
            TextView t = text(12, 0xFF78909C);
            t.setText(v);
            t.setPadding(2, 6, 2, 6);
            r.addView(t);
        }
        table.addView(r);
    }

    private TextView text(int size, int color) {
        TextView t = new TextView(this);
        t.setTextSize(size);
        t.setTextColor(color);
        t.setGravity(Gravity.CENTER);
        return t;
    }

    private Button button(String name, Runnable action) {
        Button b = new Button(this);
        b.setText(name);
        b.setTextSize(12);
        b.setOnClickListener(v -> action.run());
        return b;
    }

    private void editRate() {
        final EditText box = new EditText(this);
        box.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        box.setHint("Price per litre");
        new AlertDialog.Builder(this)
                .setTitle("Rate")
                .setView(box)
                .setPositiveButton("Save", (d, w) -> {
                    try {
                        Trip.rate = Float.parseFloat(box.getText().toString());
                        Trip.save();
                    } catch (NumberFormatException ignored) { }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    @Override
    protected void onResume() {
        super.onResume();
        handler.post(update);
    }

    @Override
    protected void onPause() {
        super.onPause();
        handler.removeCallbacks(update);
        Trip.save();
    }
}
