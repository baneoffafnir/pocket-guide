package app.pocketguide.ui.kit;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PathMeasure;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.os.SystemClock;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import app.pocketguide.data.Data;
import app.pocketguide.data.Sound;
import org.json.JSONObject;

/**
 * The type mind map: every type of an era on a ring. Without a choice a faint web shows every "super effective" link.
 * Tapping a type draws its links as curved, animated arrows: green to the types it hits hard, red from the types that
 * hit it hard, grey dashes where it has no effect. Everything else fades back.
 */
public final class TypeWheel extends View {
    public interface Pick { void picked(String type); }

    public static final int STRONG = 0xFF22B35E, WEAK = 0xFFE5484D, NONE = 0xFF98A2B3;

    private final Paint node = new Paint(Paint.ANTI_ALIAS_FLAG), line = new Paint(Paint.ANTI_ALIAS_FLAG), text = new Paint(Paint.ANTI_ALIAS_FLAG),
        dot = new Paint(Paint.ANTI_ALIAS_FLAG), glow = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final PathMeasure measure = new PathMeasure();
    private final float[] pos = new float[2], tan = new float[2];
    private JSONObject era;
    private String[] types = new String[0];
    private float[] xs = new float[0], ys = new float[0];
    private String sel;
    private long shownAt, pickedAt;
    private float cx, cy, ring, ringY, nodeR;   // ring: horizontal radius, ringY: vertical (an oval, taller than wide)
    private Pick pick;

    public TypeWheel(Context c) {
        super(c);
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeCap(Paint.Cap.ROUND);
        text.setTypeface(Ui.BOLD);
        text.setTextAlign(Paint.Align.CENTER);
        setClickable(true);
        setFocusable(true);
    }

    public TypeWheel onPick(Pick p) { pick = p; return this; }

    public void era(JSONObject e) {
        era = e;
        types = Data.get().typeIds(e);
        if (sel != null && !java.util.Arrays.asList(types).contains(sel)) sel = null;
        shownAt = SystemClock.uptimeMillis();
        requestLayout();
        invalidate();
    }

    public String selected() { return sel; }

    public void select(String t) {
        sel = t;
        pickedAt = SystemClock.uptimeMillis();
        invalidate();
    }

    @Override protected void onMeasure(int ws, int hs) {
        int w = MeasureSpec.getSize(ws);
        // a given height (landscape: the wheel beside the matchups, as tall as the display) is kept, else a tall oval
        setMeasuredDimension(w, MeasureSpec.getMode(hs) == MeasureSpec.EXACTLY ? MeasureSpec.getSize(hs) : (int) (w * 1.22f));
    }

    @Override protected void onSizeChanged(int w, int h, int ow, int oh) { place(); }

    private void place() {
        float w = getWidth(), h = getHeight();
        cx = w / 2;
        cy = h / 2;
        nodeR = Math.min(Ui.dp(getContext(), 23), (float) (Math.PI * w / 2.3f / Math.max(1, types.length)) * 0.42f);
        // room for the longest name left and right of the ring
        text.setTextSize(Ui.dp(getContext(), 13f));
        float label = 0;
        for (String t : types) label = Math.max(label, text.measureText(Data.get().typeName(t)));
        ring = w / 2 - nodeR - Ui.dp(getContext(), 7 + 6) - label;
        ringY = h / 2 - nodeR - Ui.dp(getContext(), 26);
        xs = new float[types.length];
        ys = new float[types.length];
        for (int i = 0; i < types.length; i++) {
            double a = -Math.PI / 2 + i * 2 * Math.PI / types.length;
            xs[i] = cx + (float) Math.cos(a) * ring;
            ys[i] = cy + (float) Math.sin(a) * ringY;
        }
    }

    private int index(String t) {
        for (int i = 0; i < types.length; i++) if (types[i].equals(t)) return i;
        return -1;
    }

    /** A link bends toward the middle, so the ring stays readable. */
    private void curve(int from, int to, float trimEnd) {
        float mx = (xs[from] + xs[to]) / 2, my = (ys[from] + ys[to]) / 2;
        float qx = mx + (cx - mx) * 0.45f, qy = my + (cy - my) * 0.45f;
        path.reset();
        path.moveTo(xs[from], ys[from]);
        path.quadTo(qx, qy, xs[to], ys[to]);
        measure.setPath(path, false);
        float len = measure.getLength();
        Path cut = new Path();
        measure.getSegment(nodeR + Ui.dp(getContext(), 2), Math.max(0, len - nodeR - trimEnd), cut, true);
        path.set(cut);
    }

    @Override protected void onDraw(Canvas c) {
        if (era == null || xs.length != types.length) { place(); if (era == null) return; }
        Data d = Data.get();
        long now = SystemClock.uptimeMillis();
        float intro = Math.min(1f, (now - shownAt) / (float) Math.max(1, Ui.ms(600)));
        float pickT = sel == null ? 1f : Math.min(1f, (now - pickedAt) / (float) Math.max(1, Ui.ms(520)));
        float ease = 1f - (float) Math.pow(1 - pickT, 3);
        float time = now / 1000f;
        float stroke = Ui.dp(getContext(), 2);

        // the ring itself, softly
        glow.setShader(new RadialGradient(cx, cy, ring + nodeR * 2, new int[]{0x00FFFFFF, 0x10000000, 0x00000000}, new float[]{0.55f, 0.85f, 1f}, Shader.TileMode.CLAMP));
        c.save();
        c.scale(1f, ringY / ring, cx, cy);
        c.drawCircle(cx, cy, ring + nodeR * 2, glow);
        c.restore();
        line.setPathEffect(null);
        line.setStrokeWidth(Ui.dp(getContext(), 1));
        line.setColor(0x14000000);
        c.drawOval(cx - ring, cy - ringY, cx + ring, cy + ringY, line);

        int si = sel == null ? -1 : index(sel);
        if (si < 0) {   // the whole web, faint
            line.setStrokeWidth(Ui.dp(getContext(), 1.2f));
            for (int i = 0; i < types.length; i++) for (int j = 0; j < types.length; j++) {
                if (i == j || d.eff(era, types[i], types[j]) < 2) continue;
                curve(i, j, 0);
                line.setColor(Ui.alpha(d.typeColor(types[i]), 0.16f * intro));
                c.drawPath(path, line);
            }
        } else {
            for (int j = 0; j < types.length; j++) {
                double out = d.eff(era, sel, types[j]), in = d.eff(era, types[j], sel);
                if (out >= 2) link(c, si, j, STRONG, ease, time, false, stroke);
                else if (out == 0) link(c, si, j, NONE, ease, time, true, stroke);
                if (in >= 2) link(c, j, si, WEAK, ease, time, false, stroke);
            }
        }

        // the nodes
        text.setTextSize(Ui.dp(getContext(), 13f));
        for (int i = 0; i < types.length; i++) {
            String t = types[i];
            float p = Math.max(0, Math.min(1, (intro - i * 0.6f / types.length) / 0.4f));
            float pop = 1f - (float) Math.pow(1 - p, 3) + (float) Math.sin(p * Math.PI) * 0.15f;
            boolean related = si < 0 || i == si || d.eff(era, sel, t) >= 2 || d.eff(era, t, sel) >= 2 || d.eff(era, sel, t) == 0;
            float alpha = related ? 1f : 1f - 0.7f * ease;
            float r = nodeR * pop * (i == si ? 1f + 0.28f * ease : 1f);
            int col = d.typeColor(t);
            if (i == si) {   // a pulsing halo
                float pulse = 0.5f + 0.5f * (float) Math.sin(time * 3.2f);
                node.setColor(Ui.alpha(col, 0.18f + 0.12f * pulse));
                c.drawCircle(xs[i], ys[i], r * (1.45f + 0.12f * pulse), node);
            }
            node.setShadowLayer(Ui.dp(getContext(), 3), 0, Ui.dp(getContext(), 1.5f), Ui.alpha(Ui.darker(col, 0.5f), 0.35f * alpha));
            node.setColor(Ui.alpha(col, alpha));
            c.drawCircle(xs[i], ys[i], r, node);
            node.clearShadowLayer();
            node.setColor(Ui.alpha(0xFFFFFFFF, 0.35f * alpha));
            c.drawCircle(xs[i] - r * 0.25f, ys[i] - r * 0.3f, r * 0.42f, node);
            if (isFocused() && i == focusIndex) {
                line.setPathEffect(null);
                line.setStrokeWidth(Ui.dp(getContext(), 3));
                line.setColor(Ui.GOLD);
                c.drawCircle(xs[i], ys[i], r + Ui.dp(getContext(), 4), line);
            }
            // the name outside the ring
            double a = Math.atan2((ys[i] - cy) / ringY, (xs[i] - cx) / ring);
            float ca = (float) Math.cos(a), sa = (float) Math.sin(a);
            float gap = nodeR + Ui.dp(getContext(), Math.abs(ca) > 0.35f ? 7 : 14);
            float lx = xs[i] + ca * gap, ly = ys[i] + sa * gap + text.getTextSize() * 0.35f;
            text.setTextAlign(ca > 0.35f ? Paint.Align.LEFT : ca < -0.35f ? Paint.Align.RIGHT : Paint.Align.CENTER);
            text.setColor(Ui.alpha(i == si ? Ui.darker(col, 0.25f) : Ui.DIM, alpha * Math.min(1, pop)));
            c.drawText(d.typeName(t), lx, ly, text);
            text.setTextAlign(Paint.Align.CENTER);
        }

        // the middle: the chosen type, or a hint
        text.setTextSize(Ui.dp(getContext(), si < 0 ? 15 : 28));
        text.setTypeface(si < 0 ? Ui.MEDIUM : Ui.BLACK);
        text.setColor(si < 0 ? Ui.FAINT : Ui.alpha(Ui.darker(d.typeColor(sel), 0.2f), ease));
        String mid = si < 0 ? app.pocketguide.data.L.t("Tippe auf einen Typ", "Tap a type") : d.typeName(sel);
        c.drawText(mid, cx, cy + text.getTextSize() * 0.35f, text);
        text.setTypeface(Ui.BOLD);
        postInvalidateOnAnimation();
    }

    /** One link: drawn in as the choice settles, with small dots flowing toward the target. */
    private void link(Canvas c, int from, int to, int color, float ease, float time, boolean dashed, float stroke) {
        if (from == to) return;
        curve(from, to, Ui.dp(getContext(), 4));
        measure.setPath(path, false);
        float len = measure.getLength();
        Path part = new Path();
        measure.getSegment(0, len * ease, part, true);
        line.setStrokeWidth(stroke);
        line.setColor(Ui.alpha(color, dashed ? 0.7f : 0.85f));
        line.setPathEffect(dashed ? new DashPathEffect(new float[]{stroke * 2.5f, stroke * 2.5f}, 0) : null);
        c.drawPath(part, line);
        line.setPathEffect(null);
        if (ease < 1 || dashed) return;
        // arrow head
        measure.getPosTan(len, pos, tan);
        float hx = pos[0], hy = pos[1], s = Ui.dp(getContext(), 7);
        Path head = new Path();
        head.moveTo(hx, hy);
        head.lineTo(hx - tan[0] * s - tan[1] * s * 0.55f, hy - tan[1] * s + tan[0] * s * 0.55f);
        head.lineTo(hx - tan[0] * s + tan[1] * s * 0.55f, hy - tan[1] * s - tan[0] * s * 0.55f);
        head.close();
        dot.setColor(color);
        c.drawPath(head, dot);
        // flowing dots
        for (int k = 0; k < 2; k++) {
            float f = ((time * 0.55f + k * 0.5f + from * 0.13f) % 1f);
            measure.getPosTan(len * f, pos, null);
            dot.setColor(Ui.alpha(color, (float) Math.sin(f * Math.PI)));
            c.drawCircle(pos[0], pos[1], stroke * 1.3f, dot);
        }
    }

    // ------------------------------------------------------------------------------------------------- input

    private int focusIndex;

    @Override public boolean onTouchEvent(MotionEvent e) {
        if (e.getActionMasked() == MotionEvent.ACTION_UP) {
            int best = -1;
            float bd = Float.MAX_VALUE;
            for (int i = 0; i < types.length; i++) {
                float dx = e.getX() - xs[i], dy = e.getY() - ys[i], dd = dx * dx + dy * dy;
                if (dd < bd) { bd = dd; best = i; }
            }
            float reach = nodeR * 2.2f;
            if (best >= 0 && bd < reach * reach) choose(types[best]);
            else if (Math.hypot(e.getX() - cx, e.getY() - cy) < ring * 0.6f && sel != null) choose(null);
        }
        super.onTouchEvent(e);
        return true;
    }

    private void choose(String t) {
        if (t != null && t.equals(sel)) t = null;
        performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
        Sound.get().sfx("SFX_Press_AB_1");
        select(t);
        if (pick != null) pick.picked(t);
    }

    /** Controller: left/right walk the ring, A picks. */
    @Override public boolean onKeyDown(int k, android.view.KeyEvent e) {
        if (types.length == 0) return super.onKeyDown(k, e);
        if (k == android.view.KeyEvent.KEYCODE_DPAD_RIGHT) { focusIndex = (focusIndex + 1) % types.length; invalidate(); return true; }
        if (k == android.view.KeyEvent.KEYCODE_DPAD_LEFT) { focusIndex = (focusIndex + types.length - 1) % types.length; invalidate(); return true; }
        return super.onKeyDown(k, e);
    }

    @Override public boolean performClick() {
        super.performClick();
        if (!isInTouchMode() && focusIndex < types.length) choose(types[focusIndex]);
        return true;
    }
}
