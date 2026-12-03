package app.pocketguide.ui.kit;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.OvershootInterpolator;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import app.pocketguide.data.Sound;

/**
 * A physical key, like the buttons on a Pokédex: a colored cap on a darker base, a highlight on top and a dark rim.
 * Pressing pushes the cap down onto its base. Every key clicks, vibrates lightly and shows a gold ring when a
 * controller focuses it.
 */
public class Key extends FrameLayout {
    private final Paint base = new Paint(Paint.ANTI_ALIAS_FLAG), cap = new Paint(Paint.ANTI_ALIAS_FLAG), rim = new Paint(Paint.ANTI_ALIAS_FLAG),
        shine = new Paint(Paint.ANTI_ALIAS_FLAG), ring = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    private int color;
    private float radius, depth, press;
    private boolean circle, selected;
    private ValueAnimator anim;
    private Runnable action;
    private String sound = "SFX_Press_AB_1";

    public Key(Context c, int color) {
        super(c);
        setWillNotDraw(false);
        setClickable(true);
        setFocusable(true);
        radius = Ui.dp(c, 12);
        depth = Ui.dp(c, 5);
        rim.setStyle(Paint.Style.STROKE);
        rim.setStrokeWidth(Ui.dp(c, 2));
        ring.setStyle(Paint.Style.STROKE);
        ring.setStrokeWidth(Ui.dp(c, 3));
        ring.setColor(Ui.GOLD);
        setColor(color);
        setPadding(Ui.dp(c, 14), Ui.dp(c, 10), Ui.dp(c, 14), Ui.dp(c, 10) + (int) depth);
        setOnClickListener(new OnClickListener() {
            @Override public void onClick(View v) {
                if (!v.isInTouchMode()) {
                    int[] at = new int[2];
                    v.getLocationInWindow(at);
                    Ui.lastX = at[0] + v.getWidth() / 2;
                    Ui.lastY = at[1] + v.getHeight() / 2;
                }
                if (sound != null) Sound.get().sfx(sound);
                if (action != null) action.run();
            }
        });
    }

    public Key setColor(int c) {
        color = c;
        invalidate();
        return this;
    }

    public int color() { return color; }

    public Key circle() { circle = true; invalidate(); return this; }

    public Key radius(float dp) { radius = Ui.dp(getContext(), dp); invalidate(); return this; }

    public Key depth(float dp) {
        depth = Ui.dp(getContext(), dp);
        setPadding(getPaddingLeft(), getPaddingTop(), getPaddingRight(), getPaddingTop() + (int) depth);
        return this;
    }

    public Key sound(String label) { sound = label; return this; }

    public Key onTap(Runnable r) { action = r; return this; }

    /** A selected key stays half pressed and glows: for tabs and choices. */
    public Key selected(boolean s) {
        selected = s;
        to(s ? 0.55f : 0f, 160);
        return this;
    }

    public boolean isSelectedKey() { return selected; }

    /** A key with a centered label. */
    public static Key text(Context c, String s, int color, Runnable tap) {
        Key k = new Key(c, color);
        TextView t = Ui.text(c, s, 15, Ui.ink(color), Ui.BLACK);
        t.setGravity(Gravity.CENTER);
        t.setShadowLayer(Ui.dp(c, 1), 0, Ui.dp(c, 1), Ui.alpha(0xFF000000, Ui.ink(color) == Ui.INK ? 0f : 0.35f));
        k.addView(t, Ui.flp(Ui.WRAP, Ui.WRAP, Gravity.CENTER));
        k.onTap(tap);
        return k;
    }

    /** A key with a glyph above or before a label. */
    public static Key glyph(Context c, Glyph g, String s, int color, boolean vertical, Runnable tap) {
        Key k = new Key(c, color);
        LinearLayout l = vertical ? Ui.col(c) : Ui.row(c);
        l.setGravity(Gravity.CENTER);
        GlyphView gv = new GlyphView(c, g, Ui.ink(color));
        int size = Ui.dp(c, vertical ? 30 : 20);
        l.addView(gv, Ui.lp(size, size));
        if (s != null && !s.isEmpty()) {
            TextView t = Ui.text(c, s, vertical ? 13 : 15, Ui.ink(color), Ui.BLACK);
            t.setGravity(Gravity.CENTER);
            l.addView(t, Ui.margins(Ui.lp(Ui.WRAP, Ui.WRAP), vertical ? 0 : Ui.dp(c, 8), vertical ? Ui.dp(c, 6) : 0, 0, 0));
        }
        k.addView(l, Ui.flp(Ui.WRAP, Ui.WRAP, Gravity.CENTER));
        k.onTap(tap);
        return k;
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                int[] at = new int[2];
                getLocationInWindow(at);
                Ui.lastX = at[0] + (int) e.getX();
                Ui.lastY = at[1] + (int) e.getY();
                to(1f, 50);
                performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                to(selected ? 0.55f : 0f, 280);
                break;
            default:
        }
        return super.onTouchEvent(e);
    }

    private void to(float target, long ms) {
        if (anim != null) anim.cancel();
        anim = ValueAnimator.ofFloat(press, target);
        anim.setDuration(Ui.ms(ms));
        if (target < press) anim.setInterpolator(new OvershootInterpolator(3f));
        anim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override public void onAnimationUpdate(ValueAnimator v) { press = (float) v.getAnimatedValue(); invalidate(); }
        });
        anim.start();
    }

    @Override protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight(), d = depth, push = d * Math.max(0, Math.min(1, press)) * 0.8f;
        float rad = circle ? Math.min(w, h - d) / 2 : radius;
        boolean on = isEnabled();
        int col = on ? color : Ui.mix(color, 0xFF3A3F47, 0.7f);
        // base (the dark side of the key)
        base.setColor(Ui.darker(col, 0.45f));
        r.set(0, d * 0.6f, w, h);
        c.drawRoundRect(r, rad, rad, base);
        // cap
        r.set(0, push, w, h - d + push);
        cap.setShader(new LinearGradient(0, r.top, 0, r.bottom, Ui.lighter(col, selected ? 0.22f : 0.12f), Ui.darker(col, 0.08f), Shader.TileMode.CLAMP));
        c.drawRoundRect(r, rad, rad, cap);
        // highlight on the upper half
        RectF top = new RectF(r.left + rad * 0.35f, r.top + Ui.dp(getContext(), 2), r.right - rad * 0.35f, r.top + (r.height()) * 0.42f);
        shine.setShader(new LinearGradient(0, top.top, 0, top.bottom, 0x55FFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP));
        c.drawRoundRect(top, rad * 0.7f, rad * 0.7f, shine);
        // rim
        rim.setColor(Ui.alpha(Ui.darker(col, 0.7f), 0.9f));
        r.set(rim.getStrokeWidth() / 2, rim.getStrokeWidth() / 2 + push, w - rim.getStrokeWidth() / 2, h - d + push);
        c.drawRoundRect(r, rad, rad, rim);
        if (isFocused()) {
            r.inset(-ring.getStrokeWidth(), -ring.getStrokeWidth());
            c.drawRoundRect(r, rad + ring.getStrokeWidth(), rad + ring.getStrokeWidth(), ring);
        }
    }

    @Override protected void dispatchDraw(Canvas c) {
        float push = depth * Math.max(0, Math.min(1, press)) * 0.8f;
        c.save();
        c.translate(0, push);
        super.dispatchDraw(c);
        c.restore();
    }

    @Override protected void onFocusChanged(boolean f, int dir, android.graphics.Rect prev) {
        super.onFocusChanged(f, dir, prev);
        invalidate();
    }

    @Override public void setEnabled(boolean e) {
        super.setEnabled(e);
        setAlpha(e ? 1f : 0.55f);
        invalidate();
    }
}
