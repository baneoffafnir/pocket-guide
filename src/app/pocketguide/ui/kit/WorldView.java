package app.pocketguide.ui.kit;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.ComposeShader;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.RectF;
import android.graphics.Shader;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.LruCache;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.View;
import android.widget.OverScroller;
import app.pocketguide.data.World;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * The world map: a soft overview of Kanto that turns into the detailed town map as you zoom in. World coordinates are
 * pixels of the detailed map (16 per block). Pinch, drag and fling; double tap zooms; {@link #flyTo} glides.
 */
public final class WorldView extends View {
    public interface Overlay { void draw(Canvas c, Matrix m, float scale); }

    public interface Tap { void at(float wx, float wy); }

    private final World world;
    private final Matrix m = new Matrix();
    private final Paint soft = new Paint(Paint.FILTER_BITMAP_FLAG), crisp = new Paint(), shimmer = new Paint(), fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final ScaleGestureDetector sg;
    private final GestureDetector gd;
    private final OverScroller fling;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final Set<World.Area> pending = new HashSet<World.Area>();
    private final LruCache<World.Area, Bitmap> detail = new LruCache<World.Area, Bitmap>(28 << 20) {
        @Override protected int sizeOf(World.Area k, Bitmap b) { return b.getByteCount(); }
    };
    private Bitmap overview, water;
    private BitmapShader waterShader;
    private static final int LAND = 0xFFEAF0E2;
    private float min = 0.1f, max = 4f;
    private int insetTop, insetBottom;
    private int lastFx, lastFy;
    private ValueAnimator flight;
    private Overlay overlay;
    private Tap tap;
    private boolean placed;

    public WorldView(Context c, World w) {
        super(c);
        world = w;
        fling = new OverScroller(c);
        crisp.setFilterBitmap(false);
        sg = new ScaleGestureDetector(c, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
            @Override public boolean onScale(ScaleGestureDetector d) { scaleAt(d.getScaleFactor(), d.getFocusX(), d.getFocusY()); return true; }
        });
        gd = new GestureDetector(c, new GestureDetector.SimpleOnGestureListener() {
            @Override public boolean onDown(MotionEvent e) {
                fling.forceFinished(true);
                if (flight != null) flight.cancel();
                return true;
            }
            @Override public boolean onScroll(MotionEvent e1, MotionEvent e2, float dx, float dy) { move(-dx, -dy); return true; }
            @Override public boolean onFling(MotionEvent e1, MotionEvent e2, float vx, float vy) {
                lastFx = 0;
                lastFy = 0;
                fling.fling(0, 0, (int) vx, (int) vy, -100000, 100000, -100000, 100000);
                postInvalidateOnAnimation();
                return true;
            }
            @Override public boolean onSingleTapConfirmed(MotionEvent e) {
                if (tap == null) return false;
                float[] p = toWorld(e.getX(), e.getY());
                tap.at(p[0], p[1]);
                return true;
            }
            @Override public boolean onDoubleTap(MotionEvent e) {
                float[] p = toWorld(e.getX(), e.getY());
                flyTo(p[0], p[1], scale() < 0.9f ? Math.max(scale() * 3f, 1f) : min, null);
                return true;
            }
        });
    }

    public void overview(Bitmap img, Bitmap mask) {
        overview = img;
        water = mask;
        waterShader = new BitmapShader(mask, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
        invalidate();
    }

    public void overlay(Overlay o) { overlay = o; }

    /** Room taken by bars over the map: the world is centered between them. */
    public void insets(int top, int bottom) { insetTop = top; insetBottom = bottom; }

    public void onTap(Tap t) { tap = t; }

    public float scale() { float[] v = new float[9]; m.getValues(v); return v[Matrix.MSCALE_X]; }

    public float minScale() { return min; }

    private float worldW() { return world.w * World.BLOCK; }

    private float worldH() { return world.h * World.BLOCK; }

    public float[] toWorld(float x, float y) {
        Matrix inv = new Matrix();
        m.invert(inv);
        float[] p = {x, y};
        inv.mapPoints(p);
        return p;
    }

    @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
        if (w == 0) return;
        int free = h - insetTop - insetBottom;
        min = Math.min(w / worldW(), free / worldH()) * 0.96f;
        if (!placed) {
            placed = true;
            m.reset();
            m.postScale(min, min);
            m.postTranslate((w - worldW() * min) / 2, insetTop + (free - worldH() * min) / 2);
        }
        clamp();
    }

    private void scaleAt(float f, float x, float y) {
        float s = scale();
        f = Math.max(min / s, Math.min(f, max / s));
        m.postScale(f, f, x, y);
        clamp();
        invalidate();
    }

    private void move(float dx, float dy) { m.postTranslate(dx, dy); clamp(); invalidate(); }

    private void clamp() {
        float[] v = new float[9];
        m.getValues(v);
        float s = v[Matrix.MSCALE_X], w = worldW() * s, h = worldH() * s, x = v[Matrix.MTRANS_X], y = v[Matrix.MTRANS_Y];
        float pad = getWidth() * 0.25f;
        int free = getHeight() - insetTop - insetBottom;
        float nx = w <= getWidth() ? (getWidth() - w) / 2 : Math.min(pad, Math.max(getWidth() - w - pad, x));
        float ny = h <= free ? insetTop + (free - h) / 2 : Math.min(insetTop + pad, Math.max(getHeight() - insetBottom - h - pad, y));
        m.postTranslate(nx - x, ny - y);
    }

    /** Glides to a world point at a scale (screen pixels per world pixel), zooming out a little on the way. */
    public void flyTo(final float wx, final float wy, float toScale, final Runnable done) {
        if (getWidth() == 0) return;
        if (flight != null) flight.cancel();
        fling.forceFinished(true);
        final float s0 = scale(), s1 = Math.max(min, Math.min(max, toScale));
        final float[] c0 = toWorld(getWidth() / 2f, getHeight() / 2f);
        final float dist = (float) Math.hypot(wx - c0[0], wy - c0[1]);
        flight = ValueAnimator.ofFloat(0, 1);
        flight.setDuration(Ui.ms(Math.min(900, 380 + (long) (dist * s0 * 0.25f))));
        flight.setInterpolator(Ui.EMPHASIZED);
        flight.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override public void onAnimationUpdate(ValueAnimator v) {
                float t = (float) v.getAnimatedValue();
                float s = (float) Math.exp(Math.log(s0) + (Math.log(s1) - Math.log(s0)) * t);
                float dip = 1f - 0.35f * (float) Math.sin(t * Math.PI) * Math.min(1f, dist * s0 / Math.max(1, getWidth()));
                s = Math.max(min, s * dip);
                float cx = c0[0] + (wx - c0[0]) * t, cy = c0[1] + (wy - c0[1]) * t;
                m.reset();
                m.postScale(s, s);
                m.postTranslate(getWidth() / 2f - cx * s, getHeight() / 2f - cy * s);
                clamp();
                invalidate();
            }
        });
        flight.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(android.animation.Animator a) { if (done != null) done.run(); }
        });
        flight.start();
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        sg.onTouchEvent(e);
        if (!sg.isInProgress()) gd.onTouchEvent(e);
        return true;
    }

    @Override protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        if (flight != null) flight.cancel();
        detail.evictAll();
    }

    // ------------------------------------------------------------------------------------------------- drawing

    /** 0 = overview only, 1 = detailed maps only. */
    private float detailAmount(float s) { return Math.max(0, Math.min(1, (s * World.BLOCK - 6f) / 6f)); }

    @Override protected void onDraw(Canvas c) {
        if (fling.computeScrollOffset()) {
            move(fling.getCurrX() - lastFx, fling.getCurrY() - lastFy);
            lastFx = fling.getCurrX();
            lastFy = fling.getCurrY();
        }
        long now = SystemClock.uptimeMillis();
        float s = scale();
        // the land between the maps, with the maps lifted off it by a soft shadow
        c.drawColor(LAND);
        if (overview == null) { postInvalidateOnAnimation(); return; }
        Matrix om = new Matrix(m);
        om.preScale(World.BLOCK, World.BLOCK);
        float d = detailAmount(s);
        RectF wr = new RectF(0, 0, worldW(), worldH());
        m.mapRect(wr);
        if (d < 1) {
            fill.setStyle(Paint.Style.FILL);
            fill.setColor(0x1A2B3A20);
            RectF ar = new RectF();
            float sh = Math.max(1.5f, Math.min(5f, s * 6));
            for (World.Area a : world.areas) {
                ar.set(a.x * World.BLOCK, a.y * World.BLOCK, (a.x + a.w) * World.BLOCK, (a.y + a.h) * World.BLOCK);
                m.mapRect(ar);
                ar.offset(0, sh);
                ar.inset(-sh, -sh * 0.5f);
                c.drawRoundRect(ar, sh * 2, sh * 2, fill);
            }
            soft.setAlpha(255);
            c.drawBitmap(overview, om, soft);
            // light drifting across the water
            Matrix gm = new Matrix();
            float phase = (now % 6000) / 6000f;
            gm.setTranslate(phase * 120, phase * 60);
            LinearGradient g = new LinearGradient(0, 0, 60, 30, new int[]{0x00FFFFFF, 0x55FFFFFF, 0x00FFFFFF}, null, Shader.TileMode.MIRROR);
            g.setLocalMatrix(gm);
            waterShader.setLocalMatrix(om);
            Matrix gm2 = new Matrix(om);
            gm2.preConcat(gm);
            g.setLocalMatrix(gm2);
            shimmer.setShader(new ComposeShader(waterShader, g, PorterDuff.Mode.SRC_IN));
            shimmer.setAlpha((int) (255 * (1 - d)));
            c.drawRect(wr, shimmer);
        }
        if (d > 0) drawDetail(c, s, d, now);
        if (overlay != null) overlay.draw(c, m, s);
        postInvalidateOnAnimation();
    }

    private void drawDetail(Canvas c, float s, float d, long now) {
        float[] tl = toWorld(0, 0), br = toWorld(getWidth(), getHeight());
        int tick = (int) ((now / 133) % World.STEPS);
        Paint p = s >= 1f ? crisp : soft;
        p.setAlpha((int) (255 * d));
        RectF r = new RectF();
        for (World.Area a : world.areas) {
            float ax = a.x * World.BLOCK, ay = a.y * World.BLOCK, aw = a.w * World.BLOCK, ah = a.h * World.BLOCK;
            if (ax > br[0] || ay > br[1] || ax + aw < tl[0] || ay + ah < tl[1]) continue;
            Bitmap b = detail.get(a);
            if (b == null) { request(a); continue; }
            Matrix am = new Matrix(m);
            am.preTranslate(ax, ay);
            c.drawBitmap(b, am, p);
            if (s * World.BLOCK < 10) continue;
            // the animated blocks that are on screen
            int[] an = world.animated(a);
            int x0 = (int) Math.floor((tl[0] - ax) / World.BLOCK) - 1, x1 = (int) Math.ceil((br[0] - ax) / World.BLOCK) + 1;
            int y0 = (int) Math.floor((tl[1] - ay) / World.BLOCK) - 1, y1 = (int) Math.ceil((br[1] - ay) / World.BLOCK) + 1;
            for (int i : an) {
                int bx = i % a.w, by = i / a.w;
                if (bx < x0 || bx > x1 || by < y0 || by > y1) continue;
                Bitmap ab = world.animBlock(a, world.blockAt(a, i), tick);
                if (ab == null) continue;
                r.set(ax + bx * World.BLOCK, ay + by * World.BLOCK, ax + (bx + 1) * World.BLOCK, ay + (by + 1) * World.BLOCK);
                m.mapRect(r);
                c.drawBitmap(ab, null, r, p);
            }
        }
    }

    private void request(final World.Area a) {
        if (!pending.add(a)) return;
        worker.execute(new Runnable() {
            @Override public void run() {
                Bitmap b = null;
                try { b = world.render(a); } catch (Exception ignored) { }
                final Bitmap fb = b;
                main.post(new Runnable() {
                    @Override public void run() {
                        pending.remove(a);
                        if (fb != null) detail.put(a, fb);
                        invalidate();
                    }
                });
            }
        });
    }
}
