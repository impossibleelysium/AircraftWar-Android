package edu.hitsz;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.Shader;
import android.os.SystemClock;
import android.util.AttributeSet;

import androidx.appcompat.widget.AppCompatTextView;

/** Renders the menu title as raised ice-blue lettering. */
public class MenuTitleView extends AppCompatTextView {
    private static final int[] FACE_COLORS = {
            0xFFFFFFFF, 0xFFE3FAFF, 0xFF84CEFF, 0xFFEDF9FF, 0xFF7FC9FF
    };
    private static final float[] STOPS = {0f, 0.45f, 0.51f, 0.53f, 1f};

    // Horizontal position, vertical position, and size relative to the title's ink bounds.
    private static final float[][] PARTICLE_ANCHORS = {
            {0.526f, 0.65f, 1.00f}, // Left of the center of \u5927.
            {0.716f, 0.55f, 0.87f}, // Right of the center of \u5927.
            {0.954f, 0.12f, 0.72f},
            {0.084f, -0.17f, 0.84f},
            {0.268f, 0.97f, 0.86f},
            {-0.036f, 0.48f, 0.74f},
            {0.776f, 1.23f, 0.83f},
            {0.364f, -0.06f, 0.69f},
            {1.026f, 0.79f, 0.92f},
            {0.594f, -0.22f, 0.79f},
            {0.153f, 1.16f, 0.64f},
            {0.858f, 0.42f, 0.65f},
            {0.418f, 0.42f, 0.78f}
    };
    private static final long FRAME_INTERVAL_MS = 33;

    private final Paint lettering = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint starlight = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Rect ink = new Rect();
    private LinearGradient face;
    private float gradientTop;
    private float gradientBottom;

    public MenuTitleView(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        String label = getText().toString();
        lettering.set(getPaint());
        lettering.setStyle(Paint.Style.FILL);
        lettering.setTextAlign(Paint.Align.LEFT);
        float available = getWidth() - getPaddingLeft() - getPaddingRight();
        float measured = lettering.measureText(label);
        if (available <= 0 || measured <= 0) return;
        lettering.setTextSize(lettering.getTextSize() * Math.min(1f, available / measured));
        lettering.getTextBounds(label, 0, label.length(), ink);
        if (ink.isEmpty()) return;

        float em = lettering.getTextSize();
        float depth = em * 0.047f;
        float x = (getWidth() - ink.left - ink.right) / 2f;
        float baseline = (getHeight() - ink.top - ink.bottom - depth) / 2f;
        float top = baseline + ink.top;
        float bottom = baseline + ink.bottom;
        if (face == null || top != gradientTop || bottom != gradientBottom) {
            face = new LinearGradient(0, top, 0, bottom, FACE_COLORS, STOPS, Shader.TileMode.CLAMP);
            gradientTop = top;
            gradientBottom = bottom;
        }

        drawParticles(canvas, x + ink.left, ink.width(), top, bottom + depth);

        lettering.setStrokeJoin(Paint.Join.ROUND);
        lettering.setStyle(Paint.Style.FILL_AND_STROKE);
        lettering.setStrokeWidth(em * 0.039f);
        lettering.setColor(0xFF3947A3);
        canvas.drawText(label, x, baseline + depth, lettering);
        lettering.setStrokeWidth(em * 0.025f);
        lettering.setColor(0xFF092B5A);
        canvas.drawText(label, x, baseline + depth * 0.60f, lettering);
        lettering.setStrokeWidth(em * 0.012f);
        lettering.setColor(0xFF97F7FF);
        canvas.drawText(label, x, baseline, lettering);
        lettering.setStyle(Paint.Style.FILL);
        lettering.setColor(0xFFFFFFFF);
        lettering.setShader(face);
        canvas.drawText(label, x, baseline, lettering);
    }

    private void drawParticles(Canvas canvas, float left, float width, float top, float bottom) {
        boolean animate = ValueAnimator.areAnimatorsEnabled();
        double time = animate ? (SystemClock.uptimeMillis() % 12000L) / 12000.0 : 0;
        float unit = Math.min(width, getHeight()) / 100f;
        float height = bottom - top;

        for (int i = 0; i < PARTICLE_ANCHORS.length; i++) {
            float[] anchor = PARTICLE_ANCHORS[i];
            double phase = 2 * Math.PI * (time * (2 + i % 3) + i * 0.382);
            float x = left + width * anchor[0] + (float) Math.sin(phase) * 2.4f * unit;
            float y = top + height * anchor[1] + (float) Math.cos(phase) * 2.8f * unit;
            float brightness = 0.5f + 0.5f * (float) Math.sin(phase + 1.3);
            float radius = unit * anchor[2] * (0.70f + 0.55f * brightness);

            starlight.setColor(0xFF46B9FF);
            starlight.setAlpha((int) (18 + 42 * brightness));
            canvas.drawCircle(x, y, radius * 2.8f, starlight);
            starlight.setColor(0xFFD4F6FF);
            starlight.setAlpha((int) (70 + 150 * brightness));
            canvas.drawCircle(x, y, radius, starlight);
            if (i % 4 == 0) {
                float ray = radius * (1.3f + 2.4f * brightness);
                starlight.setStrokeWidth(0.65f * unit);
                canvas.drawLine(x - ray, y, x + ray, y, starlight);
                canvas.drawLine(x, y - ray, x, y + ray, starlight);
            }
        }

        if (animate && isShown() && getWindowVisibility() == VISIBLE) {
            postInvalidateDelayed(FRAME_INTERVAL_MS);
        }
    }
}
