package com.car.fuel;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.view.View;

public class GaugeView extends View {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final RectF arcBox = new RectF();
    private final RectF carDst = new RectF();
    private final Bitmap cultusBmp;

    private int speed = 0;
    private boolean gpsLocked = false;
    private float wheelAngle = 0f;
    private float roadOffset = 0f;
    private long lastFrameTime = 0L;

    public GaugeView(Context c) {
        super(c);
        cultusBmp = BitmapFactory.decodeResource(c.getResources(), R.drawable.cultus_car);
    }

    public void setSpeed(int s, boolean hasGps) {
        this.speed = Math.max(0, s);
        this.gpsLocked = hasGps;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas c) {
        super.onDraw(c);
        float w = getWidth();
        float h = getHeight();
        if (w <= 0 || h <= 0) return;

        long now = System.currentTimeMillis();
        if (lastFrameTime == 0L) lastFrameTime = now;
        float dt = Math.min((now - lastFrameTime) / 1000f, 0.05f);
        lastFrameTime = now;

        float cx = w * 0.5f;
        float cy = h * 0.44f;
        float r = Math.min(w * 0.43f, h * 0.37f);

        // 1. Outer speedometer track
        arcBox.set(cx - r, cy - r, cx + r, cy + r);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeWidth(r * 0.11f);
        p.setColor(0xFF1B2638);
        c.drawArc(arcBox, 145, 250, false, p);

        // 2. Dial tick marks
        p.setStrokeWidth(2.2f);
        for (int i = 0; i <= 18; i++) {
            double deg = 145.0 + (250.0 * i / 18.0);
            double rad = Math.toRadians(deg);
            float inner = r * (i % 3 == 0 ? 0.82f : 0.86f);
            float outer = r * 0.91f;
            p.setColor(i % 3 == 0 ? 0xFF64748B : 0xFF334155);
            c.drawLine(
                    cx + (float) Math.cos(rad) * inner,
                    cy + (float) Math.sin(rad) * inner,
                    cx + (float) Math.cos(rad) * outer,
                    cy + (float) Math.sin(rad) * outer,
                    p
            );
        }

        // 3. Active animated progress arc
        float sweep = 250f * Math.min(speed, 180) / 180f;
        if (sweep > 1f) {
            int arcColor = speed >= 120 ? 0xFFEF4444 : (speed >= 80 ? 0xFFF59E0B : 0xFF00E5FF);
            p.setStrokeWidth(r * 0.11f);
            p.setColor(arcColor);
            c.drawArc(arcBox, 145, sweep, false, p);

            p.setStrokeWidth(r * 0.18f);
            p.setColor((arcColor & 0x00FFFFFF) | 0x26000000);
            c.drawArc(arcBox, 145, sweep, false, p);
        }

        // 4. Road line + moving lane dashes (moves left-to-right to match left-facing Cultus)
        float roadY = cy + r * 0.34f;
        float roadHalfW = r * 0.70f;
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(3f);
        p.setColor(0xFF334155);
        c.drawLine(cx - roadHalfW, roadY, cx + roadHalfW, roadY, p);

        if (speed > 0) {
            float pxPerSec = 45f + speed * 4.8f;
            roadOffset = (roadOffset + pxPerSec * dt) % 36f;
            wheelAngle = (wheelAngle - (95f + speed * 8.8f) * dt) % 360f;
        }
        p.setStrokeWidth(3.5f);
        p.setColor(0xFF38BDF8);
        float dashW = 16f;
        float gap = 20f;
        for (float x = cx - roadHalfW + roadOffset; x < cx + roadHalfW; x += (dashW + gap)) {
            float x1 = Math.max(cx - roadHalfW, x);
            float x2 = Math.min(cx + roadHalfW, x + dashW);
            if (x2 > x1) {
                c.drawLine(x1, roadY + 6f, x2, roadY + 6f, p);
            }
        }

        // 5. Real Suzuki Cultus Hatchback Graphic + Wheel Spin Overlay
        float bounce = speed > 0 ? (float) Math.sin(Math.toRadians(wheelAngle * 2f)) * 1.4f : 0f;
        float carW = r * 1.32f;
        float aspect = (cultusBmp != null && cultusBmp.getWidth() > 0)
                ? (float) cultusBmp.getHeight() / cultusBmp.getWidth()
                : 0.56f;
        float carH = carW * aspect;
        float left = cx - carW * 0.5f;
        float bottom = roadY + 2f + bounce;
        float top = bottom - carH;

        // Ground shadow
        p.setStyle(Paint.Style.FILL);
        p.setColor(0x77000000);
        c.drawOval(left + carW * 0.08f, roadY - 4f, left + carW * 0.92f, roadY + 5f, p);

        // Headlight beam on left when moving
        if (speed > 0) {
            p.setShader(new LinearGradient(left + carW * 0.06f, top + carH * 0.62f,
                    left - carW * 0.24f, top + carH * 0.70f,
                    0x6638BDF8, 0x0038BDF8, Shader.TileMode.CLAMP));
            Path beam = new Path();
            beam.moveTo(left + carW * 0.06f, top + carH * 0.58f);
            beam.lineTo(left - carW * 0.24f, top + carH * 0.52f);
            beam.lineTo(left - carW * 0.24f, top + carH * 0.86f);
            beam.lineTo(left + carW * 0.07f, top + carH * 0.68f);
            beam.close();
            c.drawPath(beam, p);
            p.setShader(null);
        }

        if (cultusBmp != null) {
            carDst.set(left, top, left + carW, bottom);
            c.drawBitmap(cultusBmp, null, carDst, p);
        }

        // Subtle rotating spoke sheen over front & rear alloy wheels when moving
        if (speed > 0) {
            drawWheelSpinEffect(c, left + carW * 0.455f, top + carH * 0.80f, carH * 0.125f, wheelAngle);
            drawWheelSpinEffect(c, left + carW * 0.915f, top + carH * 0.72f, carH * 0.105f, wheelAngle);
        }

        // 6. Digital Speed Readout & Clean English Status
        p.setStyle(Paint.Style.FILL);
        p.setTextAlign(Paint.Align.CENTER);
        p.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        p.setColor(0xFFF8FAFC);
        p.setTextSize(r * 0.46f);
        c.drawText(String.valueOf(speed), cx, cy + r * 0.82f, p);

        p.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.NORMAL));
        p.setTextSize(r * 0.145f);
        p.setColor(0xFF38BDF8);
        c.drawText("KM/H", cx, cy + r * 0.99f, p);

        p.setTextSize(r * 0.115f);
        p.setColor(gpsLocked ? 0xFF10B981 : 0xFF94A3B8);
        c.drawText(gpsLocked ? "GPS ACTIVE" : "STANDBY", cx, cy + r * 1.15f, p);

        if (speed > 0) {
            postInvalidateOnAnimation();
        }
    }

    private void drawWheelSpinEffect(Canvas c, float wx, float wy, float wr, float angle) {
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2.0f);
        p.setColor(0xAA38BDF8);
        for (int s = 0; s < 5; s++) {
            double rad = Math.toRadians(angle + s * 72.0);
            c.drawLine(wx, wy,
                    wx + (float) Math.cos(rad) * wr,
                    wy + (float) Math.sin(rad) * wr, p);
        }
    }
}
