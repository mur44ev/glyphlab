package dev.mur4ev.glyphmatrix;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.view.View;

/**
 * High-contrast Nothing Phone (3) 25x25 circular 489-LED matrix simulator view.
 */
public final class MatrixPreviewView extends View {
    private final float[] pixels = new float[MatrixCanvas.COUNT];
    private float masterBrightness = 0.85f;

    private final Paint bezelFill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bezelStroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ledOffPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ledGlowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ledOnPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    public MatrixPreviewView(Context context) {
        super(context);
        bezelFill.setColor(0xFF0A0A0D);
        bezelFill.setStyle(Paint.Style.FILL);

        bezelStroke.setColor(0xFF2B2B32);
        bezelStroke.setStyle(Paint.Style.STROKE);

        ledOffPaint.setColor(0xFF1A1A20);
        ledOffPaint.setStyle(Paint.Style.FILL);

        ledGlowPaint.setStyle(Paint.Style.FILL);
        ledOnPaint.setStyle(Paint.Style.FILL);
    }

    public void setFrame(float[] src, float brightness) {
        System.arraycopy(src, 0, pixels, 0, MatrixCanvas.COUNT);
        this.masterBrightness = brightness;
        invalidate();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int w = MeasureSpec.getSize(widthMeasureSpec);
        int maxPx = Math.round(getResources().getDisplayMetrics().density * 244f);
        int side = Math.min(w > 0 ? w : maxPx, maxPx);
        setMeasuredDimension(side, side);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int size = Math.min(getWidth(), getHeight());
        if (size <= 0) return;

        float cx = getWidth() * 0.5f;
        float cy = getHeight() * 0.5f;
        float radius = size * 0.485f;
        float dp = getResources().getDisplayMetrics().density;

        bezelStroke.setStrokeWidth(1.5f * dp);
        canvas.drawCircle(cx, cy, radius, bezelFill);
        canvas.drawCircle(cx, cy, radius, bezelStroke);

        float gridSpan = radius * 1.78f;
        float step = gridSpan / MatrixCanvas.SIZE;
        float startX = cx - gridSpan * 0.5f + step * 0.5f;
        float startY = cy - gridSpan * 0.5f + step * 0.5f;
        float dotR = step * 0.34f;
        float glowR = step * 0.72f;

        for (int y = 0; y < MatrixCanvas.SIZE; y++) {
            float py = startY + y * step;
            int rowOff = y * MatrixCanvas.SIZE;
            for (int x = 0; x < MatrixCanvas.SIZE; x++) {
                int idx = rowOff + x;
                if (!MatrixCanvas.MASK[idx]) continue;
                float px = startX + x * step;
                float v = pixels[idx];

                if (v <= 0.01f) {
                    canvas.drawCircle(px, py, dotR * 0.85f, ledOffPaint);
                } else {
                    float eff = MatrixCanvas.clamp01((float) Math.pow(Math.min(1f, v), 1.15) * (0.35f + 0.65f * masterBrightness));
                    if (eff > 0.18f) {
                        int glowAlpha = Math.min(95, Math.round(eff * 90f));
                        ledGlowPaint.setColor(Color.argb(glowAlpha, 255, 255, 255));
                        canvas.drawCircle(px, py, glowR, ledGlowPaint);
                    }
                    int lum = Math.min(255, Math.max(36, Math.round(32 + eff * 223)));
                    ledOnPaint.setColor(Color.rgb(lum, lum, Math.min(255, lum + 4)));
                    canvas.drawCircle(px, py, dotR * (0.92f + eff * 0.15f), ledOnPaint);
                }
            }
        }
    }
}
