package app.pocketguide.ui.kit;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.View;

/** A picture to pan and zoom: pinch, drag, double tap. Crisp pixels, optional overlay and tap handling. */
public final class PanView extends View {
    private Bitmap bmp;
    private final Matrix m = new Matrix();
    private final Paint p = new Paint();
    private final ScaleGestureDetector sg;
    private final GestureDetector gd;
    private float min = 1;

    public PanView(Context c) {
        super(c);
        p.setFilterBitmap(false);
        sg = new ScaleGestureDetector(c, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
            @Override public boolean onScale(ScaleGestureDetector d) { scaleAt(d.getScaleFactor(), d.getFocusX(), d.getFocusY()); return true; }
        });
        gd = new GestureDetector(c, new GestureDetector.SimpleOnGestureListener() {
            @Override public boolean onScroll(MotionEvent e1, MotionEvent e2, float dx, float dy) { move(-dx, -dy); return true; }
            @Override public boolean onSingleTapConfirmed(MotionEvent e) {
                if (tap == null) return false;
                Matrix inv = new Matrix();
                m.invert(inv);
                float[] pt = {e.getX(), e.getY()};
                inv.mapPoints(pt);
                tap.at(pt[0], pt[1]);
                return true;
            }
            @Override public boolean onDoubleTap(MotionEvent e) { animateZoom(scale() > min * 1.8f ? min / scale() : 2.5f, e.getX(), e.getY()); return true; }
        });
    }

    public void set(Bitmap b) {
        if (b == null) return;
        bmp = b;
        fit();
        setAlpha(0f);
        animate().alpha(1f).setDuration(Ui.ms(350)).start();
        invalidate();
    }

    private void fit() {
        if (bmp == null || getWidth() == 0) return;
        min = Math.min(getWidth() / (float) bmp.getWidth(), getHeight() / (float) bmp.getHeight());
        m.reset();
        m.postScale(min, min);
        m.postTranslate((getWidth() - bmp.getWidth() * min) / 2, (getHeight() - bmp.getHeight() * min) / 2);
    }

    @Override protected void onSizeChanged(int w, int h, int ow, int oh) { fit(); }

    public float scale() { float[] v = new float[9]; m.getValues(v); return v[Matrix.MSCALE_X]; }

    void scaleAt(float f, float x, float y) {
        float s = scale();
        f = Math.max(min / s, Math.min(f, min * 12 / s));
        m.postScale(f, f, x, y);
        clamp();
        invalidate();
    }

    public void zoom(float f) { animateZoom(f, getWidth() / 2f, getHeight() / 2f); }

    void animateZoom(final float f, final float x, final float y) {
        android.animation.ValueAnimator va = android.animation.ValueAnimator.ofFloat(0, 1);
        final float[] last = {0};
        va.setDuration(Ui.ms(300));
        va.setInterpolator(Ui.DECEL);
        va.addUpdateListener(new android.animation.ValueAnimator.AnimatorUpdateListener() {
            @Override public void onAnimationUpdate(android.animation.ValueAnimator v) {
                float t = (float) v.getAnimatedValue();
                float prev = (float) Math.pow(f, last[0]), now = (float) Math.pow(f, t);
                last[0] = t;
                scaleAt(now / prev, x, y);
            }
        });
        va.start();
    }

    public void move(float dx, float dy) { m.postTranslate(dx, dy); clamp(); invalidate(); }

    private void clamp() {
        if (bmp == null) return;
        float[] v = new float[9];
        m.getValues(v);
        float s = v[Matrix.MSCALE_X], w = bmp.getWidth() * s, h = bmp.getHeight() * s;
        float x = v[Matrix.MTRANS_X], y = v[Matrix.MTRANS_Y];
        float nx = w <= getWidth() ? (getWidth() - w) / 2 : Math.min(0, Math.max(getWidth() - w, x));
        float ny = h <= getHeight() ? (getHeight() - h) / 2 : Math.min(0, Math.max(getHeight() - h, y));
        m.postTranslate(nx - x, ny - y);
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        sg.onTouchEvent(e);
        gd.onTouchEvent(e);
        return true;
    }

    @Override protected void onDraw(Canvas c) {
        if (bmp != null) c.drawBitmap(bmp, m, p);
        if (overlay != null) overlay.draw(c, m);
        if (overlay != null && overlay.animating()) postInvalidateOnAnimation();
    }

    /** Draws on top of the picture; m maps picture pixels to the view. */
    public interface Overlay {
        void draw(Canvas c, Matrix m);

        boolean animating();
    }

    /** Called with picture coordinates when the picture is tapped. */
    public interface Tap { void at(float x, float y); }

    private Overlay overlay;
    private Tap tap;

    public void overlay(Overlay o) { overlay = o; invalidate(); }

    public void onTap(Tap t) { tap = t; }

    /** Centers the picture on a point (picture pixels) at the given zoom factor relative to "fit". */
    public void focus(float x, float y, float zoom) {
        if (bmp == null) return;
        float s = min * zoom;
        m.reset();
        m.postScale(s, s);
        m.postTranslate(getWidth() / 2f - x * s, getHeight() / 2f - y * s);
        clamp();
        invalidate();
    }
}
