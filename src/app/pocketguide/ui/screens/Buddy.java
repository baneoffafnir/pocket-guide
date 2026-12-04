package app.pocketguide.ui.screens;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.Gravity;
import android.view.View;
import android.view.animation.OvershootInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import app.pocketguide.data.Sound;
import app.pocketguide.data.Sprites;
import app.pocketguide.ui.kit.Ui;

/**
 * A Pokémon that reacts: it hops in, cries and a few stars sparkle around it. The picture is the official render as
 * everywhere in the app; only the view moves, the picture itself is never changed.
 */
final class Buddy extends FrameLayout {
    private final ImageView img;
    private final Sparkle sparkle;
    private final View shadow;
    private int no;

    Buddy(Context c, int sizeDp) {
        super(c);
        setClipChildren(false);
        shadow = new View(c);
        android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable();
        g.setShape(android.graphics.drawable.GradientDrawable.OVAL);
        g.setColor(0x22000000);
        shadow.setBackground(g);
        LayoutParams sl = new LayoutParams(Ui.dp(c, sizeDp * 0.62f), Ui.dp(c, sizeDp * 0.1f), Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        addView(shadow, sl);
        img = new ImageView(c);
        img.setScaleType(ImageView.ScaleType.FIT_CENTER);
        LayoutParams il = new LayoutParams(Ui.dp(c, sizeDp), Ui.dp(c, sizeDp), Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        il.bottomMargin = Ui.dp(c, sizeDp * 0.04f);
        addView(img, il);
        sparkle = new Sparkle(c);
        addView(sparkle, new LayoutParams(Ui.dp(c, sizeDp * 1.5f), Ui.dp(c, sizeDp * 1.2f), Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL));
        img.setPivotY(Ui.dp(c, sizeDp));
        img.setPivotX(Ui.dp(c, sizeDp) / 2f);
    }

    int mon() { return no; }

    ImageView picture() { return img; }

    /** Shows a Pokémon: it drops in from above with a bounce, cries and sparkles. */
    void show(int n, boolean cry) {
        no = n;
        Sprites.into(img, n, Sprites.Kind.THUMB);
        if (Ui.motion < 0.3f) { if (cry) Sound.get().cry(n); return; }
        img.animate().cancel();
        img.setTranslationY(-Ui.dp(getContext(), 40));
        img.setAlpha(0f);
        img.animate().translationY(0).alpha(1f).setDuration(Ui.ms(420)).setInterpolator(new OvershootInterpolator(2.4f))
            .withEndAction(new Runnable() { @Override public void run() { squash(); } }).start();
        if (cry) postDelayed(new Runnable() { @Override public void run() { Sound.get().cry(no); } }, Ui.ms(260));
        sparkle.play(Ui.ms(200));
    }

    /** A happy hop on the spot, with its cry and sparkles. */
    void hop() {
        Sound.get().cry(no);
        sparkle.play(0);
        if (Ui.motion < 0.3f) return;
        final float h = Ui.dp(getContext(), 26);
        ValueAnimator v = ValueAnimator.ofFloat(0f, 1f).setDuration(Ui.ms(520));
        v.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override public void onAnimationUpdate(ValueAnimator an) {
                float t = (Float) an.getAnimatedValue();
                float y = (float) Math.sin(t * Math.PI);   // up and down
                img.setTranslationY(-h * y);
                float s = t < 0.12f ? 1f - 0.12f * (t / 0.12f) : t > 0.88f ? 1f - 0.12f * ((t - 0.88f) / 0.12f) : 1f + 0.04f * y;
                img.setScaleY(s);
                img.setScaleX(2f - s);
                shadow.setScaleX(1f - 0.35f * y);
                shadow.setAlpha(1f - 0.5f * y);
            }
        });
        v.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(android.animation.Animator a) { squash(); }
        });
        v.start();
    }

    /** Lands: a short squash and back. */
    private void squash() {
        img.setScaleX(1.08f);
        img.setScaleY(0.92f);
        img.animate().scaleX(1f).scaleY(1f).setDuration(Ui.ms(300)).setInterpolator(new OvershootInterpolator(3f)).start();
    }

    /** A few four-pointed stars that pop up around the Pokémon and fade. */
    private static final class Sparkle extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();
        private float t = 1f;
        private static final float[][] STARS = {{0.18f, 0.28f, 1f, 0f}, {0.84f, 0.2f, 0.8f, 0.12f}, {0.78f, 0.62f, 0.6f, 0.22f}, {0.12f, 0.66f, 0.5f, 0.3f}};

        Sparkle(Context c) { super(c); }

        void play(long delay) {
            ValueAnimator v = ValueAnimator.ofFloat(0f, 1f).setDuration(Ui.ms(900));
            v.setStartDelay(delay);
            v.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                @Override public void onAnimationUpdate(ValueAnimator an) { t = (Float) an.getAnimatedValue(); invalidate(); }
            });
            v.start();
        }

        @Override protected void onDraw(Canvas c) {
            if (t >= 1f) return;
            float w = getWidth(), h = getHeight(), base = Math.min(w, h) * 0.07f;
            for (float[] s : STARS) {
                float k = (t - s[3]) / 0.6f;
                if (k <= 0 || k >= 1) continue;
                float r = base * s[2] * (float) Math.sin(k * Math.PI);
                star(c, s[0] * w, s[1] * h - k * base, r, 0xFFFFD84D);
                star(c, s[0] * w, s[1] * h - k * base, r * 0.45f, 0xFFFFFFFF);
            }
        }

        private void star(Canvas c, float cx, float cy, float r, int color) {
            float q = r * 0.28f;
            path.reset();
            path.moveTo(cx, cy - r); path.quadTo(cx + q, cy - q, cx + r, cy); path.quadTo(cx + q, cy + q, cx, cy + r);
            path.quadTo(cx - q, cy + q, cx - r, cy); path.quadTo(cx - q, cy - q, cx, cy - r); path.close();
            p.setColor(color);
            c.drawPath(path, p);
        }
    }
}
