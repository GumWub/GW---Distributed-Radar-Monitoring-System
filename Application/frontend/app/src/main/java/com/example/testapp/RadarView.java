package com.example.testapp;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.View;

public class RadarView extends View {

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private RadarReading reading;
    private boolean sweepEnabled;

    public RadarView(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    public void setReading(RadarReading reading, boolean scanning) {
        this.reading = reading;
        setSweepEnabled(scanning);
    }

    public void setSweepEnabled(boolean enabled) {
        sweepEnabled = enabled;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);

        float cx = getWidth() / 2f;
        float cy = getHeight() / 2f;
        float radius = Math.min(getWidth() * 0.44f, getHeight() * 0.42f);

        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(dp(1));
        paint.setColor(getContext().getColor(R.color.radar_grid));

        for (int i = 1; i <= 4; i++) {
            float ringRadius = radius * i / 4f;
            canvas.drawCircle(cx, cy, ringRadius, paint);
        }

        for (int i = 0; i < 12; i++) {
            float angle = (float) Math.toRadians(180f - i * 30f);
            float ex = cx + (float) Math.cos(angle) * radius;
            float ey = cy - (float) Math.sin(angle) * radius;
            canvas.drawLine(cx, cy, ex, ey, paint);
        }

        paint.setStyle(Paint.Style.FILL);
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setTextSize(dp(9));
        paint.setColor(getContext().getColor(R.color.radar_label));
        canvas.drawText("180", cx - radius - dp(6), cy + dp(14), paint);
        canvas.drawText("90", cx, cy - radius - dp(8), paint);
        canvas.drawText("0", cx + radius + dp(6), cy + dp(14), paint);

        if (reading != null) {
            // Sur un écran, l'axe vertical descend : on soustrait donc le sinus.
            double angle = Math.toRadians(reading.getAngleDegrees());
            float dx = (float) Math.cos(angle);
            float dy = (float) Math.sin(angle);
            if (sweepEnabled) {
                paint.setColor(getContext().getColor(R.color.accent));
                paint.setStrokeWidth(dp(2));
                canvas.drawLine(cx, cy, cx + dx * radius, cy - dy * radius, paint);
            }
            float distance = radius * Math.max(0f, Math.min(1f, reading.getDistanceCm() / 120f));
            paint.setColor(getContext().getColor(R.color.radar_target));
            canvas.drawCircle(cx + dx * distance, cy - dy * distance, dp(5), paint);
        }

        paint.setColor(getContext().getColor(R.color.accent));
        canvas.drawCircle(cx, cy, dp(4), paint);
    }

    private float dp(float value) {
        return value * getResources().getDisplayMetrics().density;
    }
}
