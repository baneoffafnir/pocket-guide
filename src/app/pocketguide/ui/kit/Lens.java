package app.pocketguide.ui.kit;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.os.SystemClock;
import android.view.View;

/** The big blue lens of the Pokédex. It breathes softly and flashes when something happens. */
public final class Lens extends View {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final long t0 = SystemClock.uptimeMillis();
    private long flashAt = -10000;
    /** 0..1: how far the lens is "switched on" (the start animation charges it). */
    public float power = 1f;

    public Lens(Context c) { super(c); }

    public void flash() {
        flashAt = SystemClock.uptimeMillis();
        invalidate();
    }

    @Override protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight(), cx = w / 2, cy = h / 2, r = Math.min(w, h) / 2 - 2;
        long now = SystemClock.uptimeMillis();
        float t = (now - t0) / 1000f;
        float flash = Math.max(0, 1 - (now - flashAt) / 450f);
        float breathe = Ui.motion < 0.5f ? 0.5f : 0.5f + 0.5f * (float) Math.sin(t * 2.2);
        p.setShader(null);
        p.setColor(0xFFF4F6F8);
        c.drawCircle(cx, cy, r, p);
        p.setColor(0xFF1B1E24);
        c.drawCircle(cx, cy, r * 0.84f, p);
        float glow = power * (0.55f + 0.25f * breathe + 0.6f * flash);
        int core = Ui.mix(0xFF0B3C8C, 0xFF7FD3FF, Math.min(1, glow));
        p.setShader(new RadialGradient(cx - r * 0.2f, cy - r * 0.2f, r * 0.8f, Ui.lighter(core, 0.35f * glow), Ui.darker(core, 0.45f), Shader.TileMode.CLAMP));
        c.drawCircle(cx, cy, r * 0.74f, p);
        p.setShader(null);
        p.setColor(Ui.alpha(0xFFFFFFFF, 0.75f * Math.max(0.3f, power)));
        c.drawOval(new RectF(cx - r * 0.45f, cy - r * 0.5f, cx - r * 0.05f, cy - r * 0.22f), p);
        p.setColor(Ui.alpha(0xFFFFFFFF, 0.3f * power));
        c.drawCircle(cx + r * 0.32f, cy + r * 0.3f, r * 0.08f, p);
        postInvalidateOnAnimation();
    }

    /** One of the three small lights next to the lens. */
    public static final class Led extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int color;
        private long blinkAt = -10000;
        public boolean on = true;

        public Led(Context c, int color) {
            super(c);
            this.color = color;
        }

        public void blink(long delay) {
            postDelayed(new Runnable() { @Override public void run() { blinkAt = SystemClock.uptimeMillis(); invalidate(); } }, delay);
        }

        @Override protected void onDraw(Canvas c) {
            float r = Math.min(getWidth(), getHeight()) / 2f - 1;
            float b = Math.max(0, 1 - (SystemClock.uptimeMillis() - blinkAt) / 300f);
            p.setColor(0xFF1B1E24);
            c.drawCircle(getWidth() / 2f, getHeight() / 2f, r, p);
            int col = on ? Ui.mix(Ui.darker(color, 0.25f), Ui.lighter(color, 0.6f), b) : Ui.darker(color, 0.6f);
            p.setColor(col);
            c.drawCircle(getWidth() / 2f, getHeight() / 2f, r * 0.78f, p);
            p.setColor(Ui.alpha(0xFFFFFFFF, 0.55f));
            c.drawCircle(getWidth() / 2f - r * 0.28f, getHeight() / 2f - r * 0.28f, r * 0.22f, p);
            if (b > 0) postInvalidateOnAnimation();
        }
    }
}
