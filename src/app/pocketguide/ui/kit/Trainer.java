package app.pocketguide.ui.kit;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;

/**
 * PockétGuide's own mascot for the start animation: a young trainer with a teal cap, a gold star on it and a yellow
 * scarf, drawn as vector shapes (our own design, no game artwork). {@link #wink()} closes the right eye with a grin
 * and a sparkle.
 */
public final class Trainer extends View {
    private static final int SKIN = 0xFFFFD9B8, SKIN_SHADE = 0xFFF2BE98, HAIR = 0xFF3A2517, CAP = 0xFF12A594, CAP_DARK = 0xFF0B7568,
        JACKET = 0xFF26406F, JACKET_DARK = 0xFF1B2E52, SCARF = 0xFFFFC53D, SCARF_DARK = 0xFFE0A21C, INK = 0xFF1E1A24, STAR = 0xFFFFD84D;
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path p = new Path();
    private final RectF r = new RectF();
    private float wink, sparkle;

    public Trainer(Context c) {
        super(c);
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeCap(Paint.Cap.ROUND);
        stroke.setStrokeJoin(Paint.Join.ROUND);
    }

    /** Closes the right eye for a moment, grins and lets a star sparkle next to it. */
    public void wink() {
        ValueAnimator v = ValueAnimator.ofFloat(0f, 1f).setDuration(Ui.ms(900));
        v.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override public void onAnimationUpdate(ValueAnimator an) {
                float t = (Float) an.getAnimatedValue();
                // closes fast, holds, opens again
                wink = t < 0.15f ? t / 0.15f : t < 0.7f ? 1f : Math.max(0f, 1f - (t - 0.7f) / 0.2f);
                sparkle = t < 0.1f ? 0f : Math.min(1f, (t - 0.1f) / 0.9f);
                invalidate();
            }
        });
        v.start();
    }

    @Override protected void onDraw(Canvas c) {
        float s = Math.min(getWidth(), getHeight()) / 100f;
        c.save();
        c.translate((getWidth() - 100 * s) / 2f, (getHeight() - 100 * s) / 2f);
        c.scale(s, s);

        // body: jacket with a collar, the scarf on top
        fill.setColor(JACKET);
        r.set(16, 78, 84, 130);
        c.drawRoundRect(r, 22, 22, fill);
        fill.setColor(JACKET_DARK);
        p.reset();
        p.moveTo(40, 80); p.lineTo(50, 98); p.lineTo(60, 80); p.close();
        c.drawPath(p, fill);
        fill.setColor(SKIN_SHADE);
        r.set(43, 66, 57, 82);
        c.drawRoundRect(r, 5, 5, fill);
        fill.setColor(SCARF);
        r.set(33, 74, 67, 86);
        c.drawRoundRect(r, 6, 6, fill);
        fill.setColor(SCARF_DARK);
        p.reset();
        p.moveTo(58, 82); p.lineTo(66, 100); p.lineTo(58, 99); p.lineTo(54, 84); p.close();
        c.drawPath(p, fill);

        // ears, head
        fill.setColor(SKIN);
        c.drawCircle(26, 52, 5.5f, fill);
        c.drawCircle(74, 52, 5.5f, fill);
        c.drawCircle(50, 50, 24, fill);

        // hair peeking out under the cap
        fill.setColor(HAIR);
        p.reset();
        p.moveTo(26, 44); p.quadTo(24, 56, 29, 60); p.lineTo(31, 48); p.close();
        p.moveTo(74, 44); p.quadTo(76, 56, 71, 60); p.lineTo(69, 48); p.close();
        p.moveTo(34, 38); p.lineTo(38, 47); p.lineTo(42, 39); p.lineTo(47, 46); p.lineTo(51, 38); p.lineTo(56, 45); p.lineTo(60, 38); p.lineTo(64, 46); p.lineTo(68, 38); p.close();
        c.drawPath(p, fill);

        // the cap: crown, brim, a gold star
        fill.setColor(CAP);
        p.reset();
        p.moveTo(24, 42);
        p.cubicTo(24, 14, 76, 14, 76, 42);
        p.close();
        c.drawPath(p, fill);
        fill.setColor(CAP_DARK);
        r.set(22, 38, 80, 45);
        c.drawRoundRect(r, 3.5f, 3.5f, fill);
        r.set(44, 39.5f, 88, 46.5f);
        c.drawRoundRect(r, 3.5f, 3.5f, fill);
        fill.setColor(0x33FFFFFF);
        p.reset();
        p.moveTo(32, 34); p.cubicTo(33, 22, 44, 19, 50, 19); p.cubicTo(42, 22, 37, 28, 36, 35); p.close();
        c.drawPath(p, fill);
        star(c, 50, 29, 6.5f, STAR);

        // eyebrows
        stroke.setColor(HAIR);
        stroke.setStrokeWidth(2.2f);
        c.drawLine(37, 47.5f, 44, 46.5f, stroke);
        c.drawLine(56, 46.5f - wink, 63, 47.5f + wink, stroke);

        // eyes: the left stays open, the right closes into a happy arc
        fill.setColor(INK);
        r.set(38.6f, 50.5f, 44.4f, 58.5f);
        c.drawOval(r, fill);
        fill.setColor(0xFFFFFFFF);
        c.drawCircle(42.4f, 52.6f, 1.3f, fill);
        float open = 1f - wink;
        if (open > 0.25f) {
            fill.setColor(INK);
            r.set(55.6f, 54.5f - 4f * open, 61.4f, 54.5f + 4f * open);
            c.drawOval(r, fill);
            fill.setColor(0xFFFFFFFF);
            c.drawCircle(59.4f, 54.5f - 1.9f * open, 1.3f * open, fill);
        } else {
            stroke.setColor(INK);
            stroke.setStrokeWidth(2.4f);
            p.reset();
            p.moveTo(55, 55.5f); p.quadTo(58.5f, 51.5f, 62, 55.5f);
            c.drawPath(p, stroke);
        }

        // cheeks and mouth: a smile that grows into a grin while winking
        fill.setColor(0x40FF7A7A);
        c.drawCircle(35.5f, 61, 3.6f, fill);
        c.drawCircle(64.5f, 61, 3.6f, fill);
        if (wink > 0.3f) {
            fill.setColor(0xFF7A2E2E);
            p.reset();
            p.moveTo(43, 62); p.quadTo(50, 63.5f, 57, 62); p.quadTo(55, 70, 50, 70); p.quadTo(45, 70, 43, 62); p.close();
            c.drawPath(p, fill);
            fill.setColor(0xFFFF8F8F);
            c.drawCircle(50.5f, 67.5f, 2.4f, fill);
        } else {
            stroke.setColor(INK);
            stroke.setStrokeWidth(2.2f);
            p.reset();
            p.moveTo(44, 63); p.quadTo(50, 67.5f, 56, 63);
            c.drawPath(p, stroke);
        }

        // the sparkle next to the winking eye
        if (sparkle > 0f && sparkle < 1f) {
            float k = (float) Math.sin(sparkle * Math.PI);
            star4(c, 78, 50, 6f * k, STAR);
            star4(c, 85, 58, 3f * k, 0xFFFFFFFF);
        }
        c.restore();
    }

    private void star(Canvas c, float cx, float cy, float rad, int color) {
        p.reset();
        for (int i = 0; i < 10; i++) {
            double a = -Math.PI / 2 + i * Math.PI / 5;
            float rr = i % 2 == 0 ? rad : rad * 0.45f;
            float x = cx + (float) Math.cos(a) * rr, y = cy + (float) Math.sin(a) * rr;
            if (i == 0) p.moveTo(x, y); else p.lineTo(x, y);
        }
        p.close();
        fill.setColor(color);
        c.drawPath(p, fill);
    }

    private void star4(Canvas c, float cx, float cy, float rad, int color) {
        float w = rad * 0.28f;
        p.reset();
        p.moveTo(cx, cy - rad); p.quadTo(cx + w, cy - w, cx + rad, cy); p.quadTo(cx + w, cy + w, cx, cy + rad);
        p.quadTo(cx - w, cy + w, cx - rad, cy); p.quadTo(cx - w, cy - w, cx, cy - rad); p.close();
        fill.setColor(color);
        c.drawPath(p, fill);
    }
}
