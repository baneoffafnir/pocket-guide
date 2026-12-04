package app.pocketguide.ui.screens;

import android.animation.ValueAnimator;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.OvershootInterpolator;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import app.pocketguide.data.L;
import app.pocketguide.data.Sound;
import app.pocketguide.ui.MainActivity;
import app.pocketguide.ui.kit.Lens;
import app.pocketguide.ui.kit.Trainer;
import app.pocketguide.ui.kit.Ui;

/**
 * The start animation: a closed Pokédex. The lens charges up, the lights blink in turn, the name types itself onto
 * the lid, our trainer pops up on the lower half and winks, then the two halves of the lid open and reveal the
 * device. Tap to skip.
 */
public final class Splash extends FrameLayout {
    private final MainActivity a;
    private final FrameLayout top, bottom;
    private final Lens lens;
    private final Lens.Led[] leds;
    private final TextView name, tag;
    private final Trainer trainer;
    private boolean opened;
    private Runnable after, prepare;

    public Splash(MainActivity a) {
        super(a);
        this.a = a;
        setClickable(true);
        top = half(true);
        bottom = half(false);
        addView(bottom);
        addView(top);
        LinearLayout c = Ui.col(a);
        c.setGravity(Gravity.CENTER_HORIZONTAL);
        lens = new Lens(a);
        lens.power = 0f;
        c.addView(lens, Ui.lp(Ui.dp(a, 132), Ui.dp(a, 132)));
        LinearLayout ledRow = Ui.row(a);
        leds = new Lens.Led[]{new Lens.Led(a, 0xFFFF3B3B), new Lens.Led(a, 0xFFFFD43B), new Lens.Led(a, 0xFF4CE07A)};
        for (Lens.Led l : leds) {
            l.on = false;
            ledRow.addView(l, Ui.margins(Ui.lp(Ui.dp(a, 18), Ui.dp(a, 18)), Ui.dp(a, 5), 0, Ui.dp(a, 5), 0));
        }
        c.addView(ledRow, Ui.margins(Ui.lp(Ui.WRAP, Ui.WRAP), 0, Ui.dp(a, 18), 0, Ui.dp(a, 26)));
        name = Ui.label(a, "", 20, 0xFFFFFFFF);
        name.setShadowLayer(0, Ui.dp(a, 3), Ui.dp(a, 3), Ui.SHELL_DARK);
        c.addView(name);
        tag = Ui.text(a, L.t("Dein Begleiter durch alle Pokémon-Editionen", "Your companion through every Pokémon game"), 14, 0xE6FFFFFF, Ui.MEDIUM);
        tag.setAlpha(0f);
        c.addView(tag, Ui.margins(Ui.lp(Ui.WRAP, Ui.WRAP), 0, Ui.dp(a, 14), 0, 0));
        top.addView(c, Ui.flp(Ui.WRAP, Ui.WRAP, Gravity.CENTER_HORIZONTAL | Gravity.BOTTOM));
        ((FrameLayout.LayoutParams) c.getLayoutParams()).bottomMargin = Ui.dp(a, 30);
        // the trainer on the lower half, in a white disc like a photo badge
        FrameLayout badge = new FrameLayout(a);
        GradientDrawable disc = new GradientDrawable();
        disc.setShape(GradientDrawable.OVAL);
        disc.setColors(new int[]{0xFFFFFFFF, 0xFFE8F4F2});
        disc.setGradientType(GradientDrawable.RADIAL_GRADIENT);
        disc.setGradientRadius(Ui.dp(a, 110));
        disc.setStroke(Ui.dp(a, 5), Ui.SHELL_DARK);
        badge.setBackground(disc);
        badge.setClipToOutline(true);
        badge.setOutlineProvider(android.view.ViewOutlineProvider.BACKGROUND);
        badge.setElevation(Ui.dp(a, 6));
        trainer = new Trainer(a);
        FrameLayout.LayoutParams tl = Ui.flp(Ui.dp(a, 176), Ui.dp(a, 176), Gravity.CENTER_HORIZONTAL | Gravity.BOTTOM);
        tl.bottomMargin = -Ui.dp(a, 8);
        badge.addView(trainer, tl);
        FrameLayout.LayoutParams bl = Ui.flp(Ui.dp(a, 168), Ui.dp(a, 168), Gravity.CENTER_HORIZONTAL | Gravity.TOP);
        bl.topMargin = Ui.dp(a, 44);
        bottom.addView(badge, bl);
        badge.setScaleX(0f);
        badge.setScaleY(0f);
        play();
    }

    private FrameLayout half(boolean upper) {
        FrameLayout f = new FrameLayout(a);
        f.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
            upper ? new int[]{Ui.SHELL_LIGHT, Ui.SHELL} : new int[]{Ui.SHELL, Ui.SHELL_DARK}));
        View hinge = new View(a);   // the dark seam between the halves
        hinge.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, upper ? new int[]{0, 0xFF5A0410} : new int[]{0xFF2A0207, 0}));
        f.addView(hinge, Ui.flp(Ui.MATCH, Ui.dp(a, 10), upper ? Gravity.BOTTOM : Gravity.TOP));
        f.setElevation(Ui.dp(a, upper ? 12 : 10));
        return f;
    }

    /** Each half of the lid is half as tall as the screen (set while measuring: new layout params during layout are ignored). */
    @Override protected void onMeasure(int ws, int hs) {
        int w = MeasureSpec.getSize(ws), h = MeasureSpec.getSize(hs);
        FrameLayout.LayoutParams t = (FrameLayout.LayoutParams) top.getLayoutParams(), b = (FrameLayout.LayoutParams) bottom.getLayoutParams();
        int th = h / 2 + Ui.dp(a, 2), bh = h - h / 2 + Ui.dp(a, 2);
        if (t == null || t.height != th || b == null || b.height != bh) {
            top.setLayoutParams(new FrameLayout.LayoutParams(w, th, Gravity.TOP));
            bottom.setLayoutParams(new FrameLayout.LayoutParams(w, bh, Gravity.BOTTOM));
        }
        super.onMeasure(ws, hs);
    }

    private void play() {
        float m = Math.max(0.15f, Ui.motion);
        ValueAnimator charge = ValueAnimator.ofFloat(0, 1);
        charge.setDuration((long) (650 * m));
        charge.setStartDelay((long) (150 * m));
        charge.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override public void onAnimationUpdate(ValueAnimator v) { lens.power = (float) v.getAnimatedValue(); }
        });
        charge.start();
        for (int i = 0; i < leds.length; i++) {
            final Lens.Led l = leds[i];
            postDelayed(new Runnable() { @Override public void run() { l.on = true; l.blink(0); Ui.pop(l, 0); } }, (long) ((450 + i * 110) * m));
        }
        final String word = "PockétGuide";
        ValueAnimator type = ValueAnimator.ofInt(0, word.length());
        type.setDuration((long) (520 * m));
        type.setStartDelay((long) (700 * m));
        type.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override public void onAnimationUpdate(ValueAnimator v) { name.setText(word.substring(0, (int) v.getAnimatedValue())); }
        });
        type.start();
        tag.animate().alpha(1f).setStartDelay((long) (1150 * m)).setDuration((long) (300 * m)).start();
        postDelayed(new Runnable() { @Override public void run() { lens.flash(); Sound.get().sfx("SFX_Turn_On_PC_1"); } }, (long) (1250 * m));
        final View badge = (View) trainer.getParent();
        badge.animate().scaleX(1f).scaleY(1f).setStartDelay((long) (900 * m)).setDuration((long) (420 * m))
            .setInterpolator(new OvershootInterpolator(2.2f)).start();
        trainer.setTranslationY(Ui.dp(a, 60));
        trainer.animate().translationY(0).setStartDelay((long) (1000 * m)).setDuration((long) (420 * m)).setInterpolator(Ui.DECEL).start();
        postDelayed(new Runnable() { @Override public void run() { trainer.wink(); Sound.get().sfx("SFX_Tink_1"); } }, (long) (1550 * m));
        postDelayed(new Runnable() { @Override public void run() { ready = true; if (after != null) split(); } }, (long) (2350 * m));
    }

    private boolean ready;

    /**
     * Opens the lid once the app is ready and the animation is done. prepare builds the first page under the lid
     * right before it opens: building it earlier would block the main thread in the middle of the wink.
     */
    public void open(Runnable prepare, Runnable after) {
        this.prepare = prepare;
        this.after = after;
        if (ready) split();
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        if (e.getAction() == MotionEvent.ACTION_UP && after != null) split();
        return true;
    }

    private void split() {
        if (opened) return;
        opened = true;
        if (prepare != null) {
            prepare.run();
            prepare = null;
            post(new Runnable() { @Override public void run() { opened = false; split(); } });   // one frame for the page
            return;
        }
        float h = getHeight() / 2f + Ui.dp(a, 20);
        long d = Ui.ms(560);
        top.animate().translationY(-h).setDuration(d).setInterpolator(Ui.EMPHASIZED).start();
        bottom.animate().translationY(h).setDuration(d).setInterpolator(Ui.EMPHASIZED).withEndAction(new Runnable() {
            @Override public void run() {
                ((FrameLayout) getParent()).removeView(Splash.this);
                if (after != null) after.run();
            }
        }).start();
        Sound.get().sfx("SFX_Go_Inside_1");
        View screen = a.stack;
        screen.setScaleX(0.96f);
        screen.setScaleY(0.96f);
        screen.animate().scaleX(1f).scaleY(1f).setDuration(Ui.ms(700)).setInterpolator(new OvershootInterpolator(1.5f)).start();
    }
}
