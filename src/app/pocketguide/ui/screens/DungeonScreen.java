package app.pocketguide.ui.screens;

import android.graphics.Bitmap;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import app.pocketguide.data.Data;
import app.pocketguide.data.L;
import app.pocketguide.data.World;
import app.pocketguide.ui.Screen;
import app.pocketguide.ui.kit.Flow;
import app.pocketguide.ui.kit.Key;
import app.pocketguide.ui.kit.PanView;
import app.pocketguide.ui.kit.Ui;
import java.util.ArrayList;
import java.util.List;

/**
 * The floors of a dungeon as they are in this edition, one at a time: keys for the floors on top, the floor below to
 * pinch and drag, in the game's Super Game Boy colours.
 */
public final class DungeonScreen extends Screen {
    private final String game, name;
    private final List<World.Area> floors = new ArrayList<World.Area>();
    private final List<Key> keys = new ArrayList<Key>();
    private PanView pan;
    private TextView status;
    private int current = -1;

    public DungeonScreen(String game, String name, List<World.Area> floors) {
        this.game = game;
        this.name = name;
        this.floors.addAll(floors);
    }

    /** The floors of a place that have a dungeon map, in the order the place lists them. */
    static List<World.Area> floorsOf(World w, org.json.JSONArray maps) {
        List<World.Area> out = new ArrayList<World.Area>();
        for (int i = 0; i < maps.length(); i++) {
            World.Area a = w.dungeon(maps.optString(i));
            if (a != null) out.add(a);
        }
        return out;
    }

    @Override protected String title() { return name; }

    @Override protected String music() { return "Music_Dungeon2"; }

    @Override protected String game() { return game; }

    @Override protected Section section() { return Section.MAP; }

    @Override protected boolean key(KeyEvent e) {
        if (e.getKeyCode() == KeyEvent.KEYCODE_BUTTON_R1) { show(Math.min(floors.size() - 1, current + 1)); return true; }
        if (e.getKeyCode() == KeyEvent.KEYCODE_BUTTON_L1) { show(Math.max(0, current - 1)); return true; }
        return false;
    }

    @Override protected View create() {
        FrameLayout f = new FrameLayout(a);
        f.setBackgroundColor(0xFF1E2230);
        pan = new PanView(a);
        f.addView(pan, Ui.flp(Ui.MATCH, Ui.MATCH, Gravity.TOP));
        LinearLayout top = Ui.col(a);
        top.setPadding(dp(10), dp(10), dp(10), dp(8));
        top.setBackground(Ui.gradient(0xF2FFFFFF, 0xE6FFFFFF, android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM, 0));
        top.setElevation(dp(6));
        Flow fl = new Flow(a, dp(6));
        for (int i = 0; i < floors.size(); i++) {
            final int k = i;
            Key key = Key.text(a, floorName(floors.get(i)), Ui.KEY, new Runnable() { @Override public void run() { show(k); } });
            key.setPadding(dp(12), dp(6), dp(12), dp(11));
            ((TextView) key.getChildAt(0)).setTextSize(13);
            keys.add(key);
            fl.addView(key);
        }
        top.addView(fl);
        f.addView(top, Ui.flp(Ui.MATCH, Ui.WRAP, Gravity.TOP));
        status = Ui.text(a, "", 14, 0xFFFFFFFF, Ui.BOLD);
        status.setGravity(Gravity.CENTER);
        f.addView(status, Ui.flp(Ui.WRAP, Ui.WRAP, Gravity.CENTER));
        show(0);
        return f;
    }

    /** A floor's short name: "1F", "B2F", or the room's name when it has no floor number. */
    private String floorName(World.Area ar) {
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("_(B?\\d+F)$").matcher(ar.id);
        if (m.find()) return m.group(1);
        String n = Data.get().mapName(ar.id);
        return n.equals(ar.id) ? ar.id.replace('_', ' ') : n;
    }

    private void show(final int k) {
        if (k == current || k < 0 || k >= floors.size()) return;
        current = k;
        for (int i = 0; i < keys.size(); i++) {
            keys.get(i).setColor(i == k ? 0xFF3DDC84 : Ui.KEY);
            keys.get(i).selected(i == k);
            ((TextView) keys.get(i).getChildAt(0)).setTextColor(Ui.ink(keys.get(i).color()));
        }
        status.setText(L.t("Etage wird geladen …", "Loading the floor …"));
        status.setVisibility(View.VISIBLE);
        final World w = World.get(a, game);
        final World.Area ar = floors.get(k);
        new Thread(new Runnable() {
            @Override public void run() {
                Bitmap b = null;
                if (w.ready()) {
                    try { b = w.render(ar); } catch (Exception ignored) { }
                }
                final Bitmap fb = b;
                a.main.post(new Runnable() {
                    @Override public void run() {
                        if (current != k || pan == null) return;
                        if (fb == null) { status.setText(L.t("Die Karten sind noch nicht geladen: Einstellungen › Musik und Karten neu laden.", "The maps are not loaded yet: Settings › Reload music and maps.")); return; }
                        status.setVisibility(View.GONE);
                        pan.set(fb);
                        if (Ui.motion >= 0.3f) {
                            pan.setAlpha(0f);
                            pan.setScaleX(0.94f);
                            pan.setScaleY(0.94f);
                            pan.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(Ui.ms(320)).setInterpolator(Ui.DECEL).start();
                        }
                    }
                });
            }
        }).start();
    }
}
