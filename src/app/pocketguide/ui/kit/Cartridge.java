package app.pocketguide.ui.kit;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.OvershootInterpolator;
import android.widget.FrameLayout;
import app.pocketguide.data.Sound;

/**
 * A Game Boy cartridge: gray shell with ridges and a cut corner, and a label in the game's color. Its children sit
 * on the label. Pressing pushes it in like into the slot.
 */
public final class Cartridge extends FrameLayout {
    private final Paint shell = new Paint(Paint.ANTI_ALIAS_FLAG), label = new Paint(Paint.ANTI_ALIAS_FLAG), line = new Paint(Paint.ANTI_ALIAS_FLAG),
        ring = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final RectF r = new RectF();
    private int color, dark;
    private boolean active = true, chosen;
    private float aspect;
    private Runnable tap;

    public Cartridge(Context c, int color, int dark) {
        super(c);
        this.color = color;
        this.dark = dark;
        setWillNotDraw(false);
        setClickable(true);
        setFocusable(true);
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeWidth(Ui.dp(c, 1.5f));
        ring.setStyle(Paint.Style.STROKE);
        ring.setStrokeWidth(Ui.dp(c, 3));
        ring.setColor(Ui.GOLD);
        int p = Ui.dp(c, 16);
        setPadding(p, Ui.dp(c, 30), p, Ui.dp(c, 20));
        setElevation(Ui.dp(c, 6));
        setOnClickListener(new OnClickListener() {
            @Override public void onClick(View v) {
                if (!v.isInTouchMode()) {
                    int[] at = new int[2];
                    v.getLocationInWindow(at);
                    Ui.lastX = at[0] + v.getWidth() / 2;
                    Ui.lastY = at[1] + v.getHeight() / 2;
                }
                Sound.get().sfx("SFX_Press_AB_1");
                if (tap != null) tap.run();
            }
        });
    }

    public Cartridge onTap(Runnable r) { tap = r; return this; }

    /** Height as a multiple of the width, so a cover on the label keeps its shape. */
    public Cartridge aspect(float a) { aspect = a; requestLayout(); return this; }

    @Override protected void onMeasure(int ws, int hs) {
        if (aspect > 0) hs = MeasureSpec.makeMeasureSpec(Math.round(MeasureSpec.getSize(ws) * aspect), MeasureSpec.EXACTLY);
        super.onMeasure(ws, hs);
    }

    /** The label area inside the shell, in pixels from the edges: left, top, right, bottom. */
    public static int[] labelInsets(Context c) { return new int[]{Ui.dp(c, 9), Ui.dp(c, 24), Ui.dp(c, 9), Ui.dp(c, 12)}; }

    /** Greyed out: a generation that is not there yet. */
    public Cartridge active(boolean a) { active = a; invalidate(); return this; }

    /** Lifted and outlined: the chosen one. */
    public Cartridge chosen(boolean c) {
        chosen = c;
        animate().translationY(c ? -Ui.dp(getContext(), 8) : 0).scaleX(c ? 1.04f : 1f).scaleY(c ? 1.04f : 1f)
            .setDuration(Ui.ms(260)).setInterpolator(new OvershootInterpolator(2f)).start();
        invalidate();
        return this;
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
            int[] at = new int[2];
            getLocationInWindow(at);
            Ui.lastX = at[0] + (int) e.getX();
            Ui.lastY = at[1] + (int) e.getY();
            animate().translationY(Ui.dp(getContext(), 4)).setDuration(Ui.ms(60)).start();
            performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
        } else if (e.getActionMasked() == MotionEvent.ACTION_UP || e.getActionMasked() == MotionEvent.ACTION_CANCEL) {
            animate().translationY(chosen ? -Ui.dp(getContext(), 8) : 0).setDuration(Ui.ms(260)).setInterpolator(new OvershootInterpolator(3f)).start();
        }
        return super.onTouchEvent(e);
    }

    @Override protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight(), rad = Ui.dp(getContext(), 8), cut = Ui.dp(getContext(), 18);
        path.reset();
        path.moveTo(rad, 0);
        path.lineTo(w - cut, 0);
        path.lineTo(w, cut);
        path.lineTo(w, h - rad * 2);
        path.quadTo(w, h, w - rad * 2, h);
        path.lineTo(rad, h);
        path.quadTo(0, h, 0, h - rad);
        path.lineTo(0, rad);
        path.quadTo(0, 0, rad, 0);
        int body = active ? 0xFFC9CDD5 : 0xFF6D727C;
        shell.setShader(new LinearGradient(0, 0, w, h, Ui.lighter(body, 0.25f), Ui.darker(body, 0.2f), Shader.TileMode.CLAMP));
        c.drawPath(path, shell);
        line.setColor(Ui.darker(body, 0.35f));
        c.drawPath(path, line);
        float rx = Ui.dp(getContext(), 14);
        for (int i = 0; i < 4; i++) {   // the ridges at the top
            float y = Ui.dp(getContext(), 6) + i * Ui.dp(getContext(), 4);
            c.drawLine(rx, y, w - cut - rx * 0.3f, y, line);
        }
        int[] in = labelInsets(getContext());
        r.set(in[0], in[1], w - in[2], h - in[3]);
        int lc = active ? color : Ui.mix(color, 0xFF3C4048, 0.65f), ld = active ? dark : Ui.mix(dark, 0xFF22252B, 0.65f);
        label.setShader(new LinearGradient(0, r.top, r.right, r.bottom, Ui.lighter(lc, 0.12f), ld, Shader.TileMode.CLAMP));
        c.drawRoundRect(r, Ui.dp(getContext(), 6), Ui.dp(getContext(), 6), label);
        line.setColor(Ui.alpha(0xFF000000, 0.35f));
        c.drawRoundRect(r, Ui.dp(getContext(), 6), Ui.dp(getContext(), 6), line);
        if (chosen || isFocused()) c.drawPath(path, ring);
    }

    @Override protected void onFocusChanged(boolean f, int dir, android.graphics.Rect prev) {
        super.onFocusChanged(f, dir, prev);
        invalidate();
    }
}
