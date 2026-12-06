package app.pocketguide.ui.screens;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.view.GestureDetector;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import app.pocketguide.data.Data;
import app.pocketguide.data.L;
import app.pocketguide.data.MapArt;
import app.pocketguide.ui.Screen;
import app.pocketguide.ui.kit.PanView;
import app.pocketguide.ui.kit.Ui;

/** A map in full screen: pinch or double tap to zoom, drag (or the D-pad) to move. */
public final class MapScreen extends Screen {
    private final String game, map;
    private PanView pan;

    public MapScreen(String game, String map) {
        this.game = game;
        this.map = map;
    }

    @Override protected String title() { return Data.get().mapName(map); }

    @Override protected String game() { return game; }

    @Override protected Section section() { return Section.GUIDE; }

    @Override protected boolean key(KeyEvent e) {
        int step = dp(60);
        switch (e.getKeyCode()) {
            case KeyEvent.KEYCODE_DPAD_LEFT: pan.move(step, 0); return true;
            case KeyEvent.KEYCODE_DPAD_RIGHT: pan.move(-step, 0); return true;
            case KeyEvent.KEYCODE_DPAD_UP: pan.move(0, step); return true;
            case KeyEvent.KEYCODE_DPAD_DOWN: pan.move(0, -step); return true;
            case KeyEvent.KEYCODE_BUTTON_R1: pan.zoom(1.4f); return true;
            case KeyEvent.KEYCODE_BUTTON_L1: pan.zoom(1 / 1.4f); return true;
            default: return false;
        }
    }

    @Override protected View create() {
        FrameLayout f = new FrameLayout(a);
        f.setBackgroundColor(Ui.SCREEN);
        pan = new PanView(a);
        f.addView(pan);
        final LinearLayout legend = Ui.row(a);
        legend.setGravity(Gravity.CENTER);
        legend.addView(key(0xFFE3350D, L.t("Trainer", "Trainer")));
        legend.addView(key(0xFFF5C518, "Item"));
        legend.addView(key(0xFF3FA9F5, "Pokémon"));
        legend.addView(key(Ui.FAINT, L.t("versteckt", "hidden")));
        legend.setBackground(Ui.outline(0xF2FFFFFF, Ui.LINE, dp(1.5f), dp(10)));
        legend.setPadding(dp(12), dp(8), dp(12), dp(8));
        f.addView(legend, Ui.flp(Ui.WRAP, Ui.WRAP, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL));
        ((FrameLayout.LayoutParams) legend.getLayoutParams()).bottomMargin = dp(12);
        new Thread(new Runnable() {
            @Override public void run() {
                final Bitmap b = MapArt.render(a, game, map);
                a.main.post(new Runnable() { @Override public void run() { pan.set(b); } });
            }
        }).start();
        return f;
    }

    private View key(int color, String label) {
        LinearLayout r = Ui.row(a);
        View d = new View(a);
        d.setBackground(Ui.outline(Ui.alpha(color, 0.35f), color, dp(1.5f), dp(8)));
        r.addView(d, Ui.margins(Ui.lp(dp(12), dp(12)), 0, 0, dp(6), 0));
        r.addView(Ui.label(a, label.toUpperCase(java.util.Locale.ROOT), Ui.LABEL, Ui.TEXT));
        r.setPadding(dp(6), 0, dp(6), 0);
        return r;
    }
}
