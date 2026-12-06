package app.pocketguide.ui.kit;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;

/**
 * A TM or HM as a disc in the colour of its move's type: grooves, a light sheen, the hub and its label ("TM", "VM").
 * Drawn as vectors, so it is as sharp as the Pokémon renders at any size. HMs get a gold rim.
 */
public final class Disc extends Drawable {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int color;
    private final String label;
    private final boolean hm;

    public Disc(int color, String label, boolean hm) {
        this.color = color;
        this.label = label;
        this.hm = hm;
    }

    @Override public void draw(Canvas c) {
        Rect b = getBounds();
        float cx = b.exactCenterX(), cy = b.exactCenterY(), r = Math.min(b.width(), b.height()) * 0.44f;
        // soft shadow under the disc
        p.setShader(new RadialGradient(cx, cy + r * 0.1f, r * 1.12f, new int[]{0x40000000, 0}, new float[]{0.8f, 1f}, Shader.TileMode.CLAMP));
        c.drawCircle(cx, cy + r * 0.1f, r * 1.12f, p);
        // the disc: lighter in the middle, darker at the rim
        p.setShader(new RadialGradient(cx - r * 0.2f, cy - r * 0.25f, r * 1.3f,
            new int[]{Ui.lighter(color, 0.35f), color, Ui.darker(color, 0.25f)}, new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
        c.drawCircle(cx, cy, r, p);
        p.setShader(null);
        // grooves
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(Math.max(1f, r * 0.012f));
        p.setColor(Ui.alpha(Ui.darker(color, 0.4f), 0.28f));
        for (float k = 0.5f; k < 0.95f; k += 0.075f) c.drawCircle(cx, cy, r * k, p);
        // rim
        p.setStrokeWidth(r * (hm ? 0.07f : 0.04f));
        p.setColor(hm ? 0xFFE2B33C : Ui.darker(color, 0.35f));
        c.drawCircle(cx, cy, r - p.getStrokeWidth() / 2f, p);
        p.setStyle(Paint.Style.FILL);
        // sheen: a light band across the upper left
        c.save();
        android.graphics.Path clip = new android.graphics.Path();
        clip.addCircle(cx, cy, r * 0.97f, android.graphics.Path.Direction.CW);
        c.clipPath(clip);
        p.setShader(new LinearGradient(cx - r, cy - r, cx + r * 0.2f, cy + r * 0.2f,
            new int[]{0x00FFFFFF, 0x70FFFFFF, 0x00FFFFFF}, new float[]{0.25f, 0.45f, 0.62f}, Shader.TileMode.CLAMP));
        c.drawCircle(cx, cy, r, p);
        p.setShader(null);
        c.restore();
        // hub with its label
        float hub = r * 0.34f;
        p.setColor(0xFFF8F8F4);
        c.drawCircle(cx, cy, hub, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(r * 0.025f);
        p.setColor(Ui.alpha(Ui.darker(color, 0.3f), 0.6f));
        c.drawCircle(cx, cy, hub, p);
        p.setStyle(Paint.Style.FILL);
        p.setColor(Ui.darker(color, 0.45f));
        p.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        p.setTextAlign(Paint.Align.CENTER);
        p.setTextSize(hub * 0.72f);
        Paint.FontMetrics fm = p.getFontMetrics();
        c.drawText(label, cx, cy - (fm.ascent + fm.descent) / 2f, p);
        p.setColor(0x33000000);
        c.drawCircle(cx, cy + hub * 0.62f, hub * 0.08f, p);   // the spindle hole under the label
    }

    @Override public void setAlpha(int a) { p.setAlpha(a); }

    @Override public void setColorFilter(ColorFilter f) { p.setColorFilter(f); }

    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }

    @Override public int getIntrinsicWidth() { return 240; }

    @Override public int getIntrinsicHeight() { return 240; }
}
