package app.pocketguide.ui.kit;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.StyleSpan;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.Interpolator;
import android.view.animation.OvershootInterpolator;
import android.view.animation.PathInterpolator;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import app.pocketguide.R;

/** The look of the app: Pokédex colors, type, shapes, and the small animations every screen shares. */
public final class Ui {
    // The device: red shell, white display with light cards and dark ink.
    public static final int SHELL = 0xFFDC0A2D, SHELL_DARK = 0xFF8E0718, SHELL_LIGHT = 0xFFFF4D5E;
    public static final int BEZEL = 0xFFE9EDF2, BEZEL_DARK = 0xFFB9C1CC;
    public static final int SCREEN = 0xFFF3F5F8, SCREEN2 = 0xFFFFFFFF, PANEL = 0xFFFFFFFF, PANEL2 = 0xFFF1F4F8, LINE = 0xFFDDE3EA;
    public static final int TEXT = 0xFF161B24, DIM = 0xFF4D5868, FAINT = 0xFF667080;
    public static final int GOLD = 0xFFFFCB05, CYAN = 0xFF5CE1E6, GREEN = 0xFF3DDC84, BLUE = 0xFF2A75FF, INK = 0xFF0A0F16;
    /** Readable on white: gold and teal for small labels, the light gray of neutral keys. */
    public static final int HI = 0xFFB4560A, TEAL = 0xFF0B7F8A, KEY = 0xFFF1F3F7;

    public static final Interpolator EMPHASIZED = new PathInterpolator(0.2f, 0f, 0f, 1f);
    public static final Interpolator DECEL = new PathInterpolator(0.05f, 0.7f, 0.1f, 1f);
    public static final Interpolator ACCEL = new PathInterpolator(0.3f, 0f, 0.8f, 0.15f);
    public static final Typeface BLACK = Typeface.create("sans-serif-black", Typeface.NORMAL);
    public static final Typeface BOLD = Typeface.create("sans-serif", Typeface.BOLD);
    public static final Typeface MEDIUM = Typeface.create("sans-serif-medium", Typeface.NORMAL);
    public static final Typeface REGULAR = Typeface.create("sans-serif", Typeface.NORMAL);
    public static final Typeface CONDENSED = Typeface.create("sans-serif-condensed", Typeface.BOLD);
    private static Typeface pixel;
    /** Shorter animations when the system asks for less motion (developer options or accessibility). */
    public static float motion = 1f;
    /** Where the last button was pressed (window pixels): transitions start there. */
    public static int lastX, lastY;

    public static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT, WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;

    private Ui() {}

    /** The pixel font (Press Start 2P, SIL OFL) for numbers and small labels, like on the Game Boy. */
    public static Typeface pixel(Context c) {
        if (pixel == null) pixel = c.getResources().getFont(R.font.press_start);
        return pixel;
    }

    public static int dp(Context c, float v) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, c.getResources().getDisplayMetrics()));
    }

    /** The device is turned sideways: the shell sits left and right of a wide, low display. */
    public static boolean land(Context c) {
        return c.getResources().getConfiguration().orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE;
    }

    public static long ms(long v) { return Math.max(1, (long) (v * motion)); }

    public static TextView text(Context c, CharSequence s, float sp, int color, Typeface tf) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        t.setTypeface(tf);
        t.setIncludeFontPadding(false);
        return t;
    }

    /** Pixel font sizes: TAG for chips and small tags (the smallest the font is still readable at), LABEL for section labels. */
    public static final float TAG = 7, LABEL = 8;

    /** A small label in the pixel font, e.g. "NR.025" or "KP"; never smaller than TAG. */
    public static TextView label(Context c, CharSequence s, float sp, int color) {
        TextView t = text(c, s, Math.max(sp, TAG), color, pixel(c));
        t.setLineSpacing(0, 1.3f);
        return t;
    }

    public static TextView heading(Context c, CharSequence s, float sp) {
        TextView t = text(c, s, sp, TEXT, BLACK);
        t.setLetterSpacing(-0.01f);
        return t;
    }

    public static TextView body(Context c, CharSequence s) {
        TextView t = text(c, s, 15, DIM, REGULAR);
        t.setLineSpacing(0, 1.28f);
        return t;
    }

    public static GradientDrawable round(int color, float radiusPx) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(radiusPx);
        return g;
    }

    public static GradientDrawable outline(int fill, int stroke, int widthPx, float radiusPx) {
        GradientDrawable g = round(fill, radiusPx);
        g.setStroke(widthPx, stroke);
        return g;
    }

    public static GradientDrawable gradient(int a, int b, GradientDrawable.Orientation o, float radiusPx) {
        GradientDrawable g = new GradientDrawable(o, new int[]{a, b});
        g.setCornerRadius(radiusPx);
        return g;
    }

    /** A card on the display: white with a thin rim. */
    public static GradientDrawable panel(Context c) {
        GradientDrawable g = gradient(PANEL, SCREEN2, GradientDrawable.Orientation.TOP_BOTTOM, dp(c, 14));
        g.setStroke(dp(c, 1.5f), LINE);
        return g;
    }

    public static GradientDrawable panel(Context c, int tint) {
        if (tint == 0) return panel(c);
        GradientDrawable g = gradient(mix(PANEL, tint, 0.16f), mix(SCREEN2, tint, 0.05f), GradientDrawable.Orientation.TOP_BOTTOM, dp(c, 14));
        g.setStroke(dp(c, 1.5f), mix(LINE, tint, 0.45f));
        return g;
    }

    /** A search field's background: a white rounded surface with a hairline, lifted by a soft shadow. */
    public static GradientDrawable field(Context c) {
        GradientDrawable g = round(0xFFFFFFFF, dp(c, 16));
        g.setStroke(dp(c, 1), LINE);
        return g;
    }

    public static LinearLayout col(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    public static LinearLayout row(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    public static LinearLayout.LayoutParams lp(int w, int h) { return new LinearLayout.LayoutParams(w, h); }

    public static LinearLayout.LayoutParams lp(int w, int h, float weight) { return new LinearLayout.LayoutParams(w, h, weight); }

    public static LinearLayout.LayoutParams margins(LinearLayout.LayoutParams p, int l, int t, int r, int b) {
        p.setMargins(l, t, r, b);
        return p;
    }

    public static FrameLayout.LayoutParams flp(int w, int h, int gravity) { return new FrameLayout.LayoutParams(w, h, gravity); }

    public static int alpha(int color, float a) { return (color & 0x00FFFFFF) | (Math.round(Math.max(0, Math.min(1, a)) * 255) << 24); }

    public static int mix(int a, int b, float t) {
        int ar = (a >> 16) & 255, ag = (a >> 8) & 255, ab = a & 255, aa = a >>> 24;
        int br = (b >> 16) & 255, bg = (b >> 8) & 255, bb = b & 255, ba = b >>> 24;
        return (Math.round(aa + (ba - aa) * t) << 24) | (Math.round(ar + (br - ar) * t) << 16) | (Math.round(ag + (bg - ag) * t) << 8) | Math.round(ab + (bb - ab) * t);
    }

    public static int darker(int color, float f) { return mix(color, 0xFF000000, f); }

    public static int lighter(int color, float f) { return mix(color, 0xFFFFFFFF, f); }

    /** Black or white, whichever reads better on the color. */
    public static int ink(int color) {
        int r = (color >> 16) & 255, g = (color >> 8) & 255, b = color & 255;
        return (r * 299 + g * 587 + b * 114) / 1000 > 160 ? INK : 0xFFFFFFFF;
    }

    /** Fades and slides children in one after another. */
    public static void stagger(ViewGroup g, long delay, long step) {
        for (int i = 0; i < g.getChildCount(); i++) enter(g.getChildAt(i), delay + Math.min(i, 10) * step);
    }

    public static void enter(View v, long delay) {
        if (motion < 0.3f) return;
        v.setAlpha(0f);
        v.setTranslationY(dp(v.getContext(), 16));
        v.animate().alpha(1f).translationY(0).setStartDelay(ms(delay)).setDuration(ms(340)).setInterpolator(DECEL).start();
    }

    /** Pops a view in with a little overshoot. */
    public static void pop(View v, long delay) {
        if (motion < 0.3f) return;
        v.setScaleX(0.6f);
        v.setScaleY(0.6f);
        v.setAlpha(0f);
        v.animate().scaleX(1f).scaleY(1f).alpha(1f).setStartDelay(ms(delay)).setDuration(ms(420)).setInterpolator(new OvershootInterpolator(2.4f)).start();
    }

    /** Counts a number up from 0. */
    public static void countUp(final TextView t, final int to, long delay, final String suffix) {
        if (motion < 0.3f) { t.setText(to + suffix); return; }
        ValueAnimator a = ValueAnimator.ofInt(0, to);
        a.setDuration(ms(700));
        a.setStartDelay(ms(delay));
        a.setInterpolator(DECEL);
        a.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override public void onAnimationUpdate(ValueAnimator v) { t.setText(v.getAnimatedValue() + suffix); }
        });
        t.setText("0" + suffix);
        a.start();
    }

    /** A gentle up-and-down hover, forever. */
    public static void hover(View v, long period) {
        if (motion < 0.5f) return;
        android.animation.ObjectAnimator o = android.animation.ObjectAnimator.ofFloat(v, "translationY", -dp(v.getContext(), 4), dp(v.getContext(), 4));
        o.setDuration(period);
        o.setRepeatMode(ValueAnimator.REVERSE);
        o.setRepeatCount(ValueAnimator.INFINITE);
        o.setInterpolator(new android.view.animation.AccelerateDecelerateInterpolator());
        o.start();
        o.setCurrentFraction(0.5f);   // start in the middle (no offset): no jump when the picture has just landed
    }

    /** Light markup of the hand-written texts: **bold**. */
    /**
     * Text with paragraphs and bullet points: lines starting with "- " become bullets with a hanging indent, the
     * others are paragraphs (a little space between them); **bold** as in {@link #rich}.
     */
    public static CharSequence prose(Context c, String s, int bullet) {
        SpannableStringBuilder b = new SpannableStringBuilder();
        String[] lines = s.split("\n");
        for (int i = 0; i < lines.length; i++) {
            String l = lines[i].trim();
            if (l.isEmpty()) continue;
            boolean item = l.startsWith("- ");
            if (b.length() > 0) {
                b.append("\n");
                if (!item || !lines[i - 1].trim().startsWith("- ")) {   // space before a paragraph and around a list
                    int st = b.length();
                    b.append("\n");
                    b.setSpan(new android.text.style.RelativeSizeSpan(0.45f), st, b.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                }
            }
            int st = b.length();
            b.append(rich(item ? l.substring(2) : l));
            if (item) b.setSpan(new android.text.style.BulletSpan(dp(c, 10), bullet, dp(c, 2.5f)), st, b.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        return b;
    }

    public static CharSequence rich(String s) {
        SpannableStringBuilder b = new SpannableStringBuilder();
        int i = 0;
        while (i < s.length()) {
            int a = s.indexOf("**", i);
            if (a < 0) { b.append(s.substring(i)); break; }
            int e = s.indexOf("**", a + 2);
            if (e < 0) { b.append(s.substring(i)); break; }
            b.append(s, i, a);
            int st = b.length();
            b.append(s, a + 2, e);
            b.setSpan(new StyleSpan(Typeface.BOLD), st, b.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            b.setSpan(new android.text.style.ForegroundColorSpan(TEXT), st, b.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            i = e + 2;
        }
        return b;
    }

    public static String no(int n) { return String.format(java.util.Locale.ROOT, "%03d", n); }
}
