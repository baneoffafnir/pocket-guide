package app.pocketguide.ui.screens;

import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.drawable.GradientDrawable;
import android.os.SystemClock;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import app.pocketguide.data.Data;
import app.pocketguide.data.L;
import app.pocketguide.data.Prefs;
import app.pocketguide.data.Sound;
import app.pocketguide.data.World;
import app.pocketguide.ui.MainActivity;
import app.pocketguide.ui.Screen;
import app.pocketguide.ui.kit.Glyph;
import app.pocketguide.ui.kit.GlyphView;
import app.pocketguide.ui.kit.Key;
import app.pocketguide.ui.kit.Sheet;
import app.pocketguide.ui.kit.TypeTag;
import app.pocketguide.ui.kit.Ui;
import app.pocketguide.ui.kit.WorldView;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * The region map: Kanto of this edition (Red/Blue, Yellow, FireRed/LeafGreen with Sevii) or Johto and Kanto of Gold/Silver/Crystal as one world. Zoomed out it is a soft, modern overview
 * with town labels, gyms and dungeons; zooming in turns it into the game's own map in its Super Game Boy colours,
 * with animated water and flowers. Type a Pokémon to
 * see where it lives, tap a place for details, or a badge below to fly to its gym.
 */
public final class RegionScreen extends Screen {
    /** Zoom for a town: a step is about 22 screen pixels. */
    private static final float CITY = 1.4f;
    private final String game;
    private int mon;
    private World world;
    private WorldView view;
    private FrameLayout frame;
    private JSONArray places;
    private final Map<String, float[]> pos = new HashMap<String, float[]>(), tops = new HashMap<String, float[]>();
    private final Set<String> nests = new HashSet<String>();
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private TextView hint;
    private final List<RectF> taken = new ArrayList<RectF>();

    public RegionScreen(String game, Integer mon) {
        this.game = game;
        this.mon = mon == null ? 0 : mon;
    }

    @Override protected String title() {
        return Data.gen2(game) ? L.t("Johto und Kanto", "Johto and Kanto") : L.t("Karte ", "Map of ") + (Data.gba(game) ? L.t("Kanto und Sevii", "Kanto and Sevii") : "Kanto");
    }

    @Override protected String music() { return Data.gen2(game) ? "C:Music_Route29" : "Music_Routes4"; }

    /** The badge emblem of gym n: Gold/Silver/Crystal count Johto 1-8 and Kanto 9-16, the emblems are the other way round. */
    private int emblem(int n) { return !Data.gen2(game) ? n : n <= 8 ? n + 8 : n - 8; }

    @Override protected String game() { return game; }

    @Override protected Section section() { return Section.MAP; }

    @Override protected View create() {
        places = Data.get().region(game);
        world = World.get(a, game);
        final FrameLayout f = new FrameLayout(a);
        frame = f;
        f.setBackgroundColor(0xFFEAF0E2);
        LinearLayout top = Ui.col(a);
        top.setPadding(dp(10), dp(10), dp(10), 0);
        LinearLayout search = Ui.row(a);
        search.setBackground(Ui.field(a));
        search.setPadding(dp(12), 0, dp(12), 0);
        search.setElevation(dp(4));
        search.addView(new GlyphView(a, Glyph.SEARCH, Ui.FAINT), Ui.lp(dp(18), dp(18)));
        final EditText field = new EditText(a);
        field.setHint(L.t("Wo lebt …?", "Where does … live?"));
        field.setHintTextColor(Ui.FAINT);
        field.setTextColor(Ui.TEXT);
        field.setTypeface(Ui.BOLD);
        field.setTextSize(15);
        field.setSingleLine(true);
        field.setImeOptions(android.view.inputmethod.EditorInfo.IME_FLAG_NO_EXTRACT_UI | android.view.inputmethod.EditorInfo.IME_FLAG_NO_FULLSCREEN);
        field.setBackground(null);
        field.setPadding(dp(10), dp(10), dp(4), dp(10));
        if (mon > 0) field.setText(Data.get().name(mon));
        field.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int st, int c, int af) {}
            @Override public void onTextChanged(CharSequence s, int st, int b, int c) {}
            @Override public void afterTextChanged(Editable e) { find(e.toString()); }
        });
        search.addView(field, Ui.lp(0, Ui.WRAP, 1));
        top.addView(search);
        hint = Ui.label(a, "", 7, Ui.TEXT);
        hint.setPadding(dp(10), dp(7), dp(10), dp(7));
        hint.setBackground(Ui.outline(0xF2FFFFFF, Ui.LINE, dp(1.5f), dp(6)));
        hint.setVisibility(View.GONE);
        top.addView(hint, Ui.margins(Ui.lp(Ui.WRAP, Ui.WRAP), 0, dp(6), 0, 0));
        TextView legend = Ui.label(a, "", 7, Ui.DIM);   // what the dots on the map are
        android.text.SpannableStringBuilder lg = new android.text.SpannableStringBuilder();
        lg.append("● ").append(L.t("ORT (HÖHLE, GEBÄUDE)", "PLACE (CAVE, BUILDING)")).append("   ● ").append(L.t("ROUTE", "ROUTE")).append("   ● ").append(L.t("STADT", "TOWN"));
        lg.setSpan(new android.text.style.ForegroundColorSpan(0xFF7A5BD6), 0, 1, 0);
        int r0 = lg.toString().indexOf("● ROUTE"), t0 = lg.toString().indexOf("● ", r0 + 1);
        lg.setSpan(new android.text.style.ForegroundColorSpan(0xFF3E4A5B), r0, r0 + 1, 0);
        lg.setSpan(new android.text.style.ForegroundColorSpan(Ui.HI), t0, t0 + 1, 0);
        legend.setText(lg);
        legend.setPadding(dp(10), dp(6), dp(10), dp(6));
        legend.setBackground(Ui.outline(0xF2FFFFFF, Ui.LINE, dp(1.5f), dp(6)));
        legend.setSingleLine(true);
        top.addView(legend, Ui.margins(Ui.lp(Ui.WRAP, Ui.WRAP), 0, dp(6), 0, 0));
        f.addView(top, Ui.flp(Ui.MATCH, Ui.WRAP, Gravity.TOP));
        top.setElevation(dp(6));

        LinearLayout gyms = Ui.col(a);   // eight badges per row (Gold/Silver/Crystal: Johto, then Kanto): nothing scrolls sideways
        gyms.setPadding(dp(10), dp(6), dp(10), dp(10));
        JSONArray gs = Data.get().gyms();
        int done = Prefs.chapter(a, game);
        LinearLayout row = null;
        final int per = Ui.land(a) ? 16 : 8;   // landscape: all sixteen in one row
        for (int i = 0; i < gs.length(); i++) {
            if (i % per == 0) {
                row = Ui.row(a);
                gyms.addView(row, Ui.margins(Ui.lp(Ui.MATCH, Ui.WRAP), 0, i == 0 ? 0 : dp(4), 0, 0));
            }
            final JSONObject g = gs.optJSONObject(i);
            final int n = emblem(g.optInt("n"));
            boolean have = badgeChapter(g.optString("badge")) <= done && badgeChapter(g.optString("badge")) >= 0;
            Key k = new Key(a, have ? Ui.mix(Ui.KEY, GuideScreen.BADGE_COLORS[n - 1], 0.22f) : Ui.KEY);
            View b = GuideScreen.badge(a, n, have);
            k.addView(b, Ui.flp(dp(28), dp(28), Gravity.CENTER));
            k.setPadding(dp(2), dp(6), dp(2), dp(11));
            k.setContentDescription(g.optString("badge"));
            k.onTap(new Runnable() { @Override public void run() { openPlace(placeOfMap(g.optString("city")), true); } });
            row.addView(k, Ui.margins(Ui.lp(0, dp(46), 1), i % per == 0 ? 0 : dp(2), 0, i % per == per - 1 ? 0 : dp(2), 0));
        }
        f.addView(gyms, Ui.flp(Ui.MATCH, Ui.WRAP, Gravity.BOTTOM));
        gyms.setElevation(dp(6));

        load();
        return f;
    }

    /** Downloads the graphics the first time, draws the overview, then shows the map with a short zoom-in. */
    private void load() {
        final LinearLayout wait = Ui.col(a);
        wait.setGravity(Gravity.CENTER);
        wait.setPadding(dp(20), dp(18), dp(20), dp(18));
        wait.setBackground(Ui.panel(a));
        wait.setElevation(dp(4));
        final TextView label = Ui.text(a, L.t("Karte wird geladen …", "Loading the map …"), 15, Ui.TEXT, Ui.BOLD);
        wait.addView(label);
        final ProgressBar bar = new ProgressBar(a, null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(100);
        bar.setProgressTintList(android.content.res.ColorStateList.valueOf(Ui.SHELL));
        wait.addView(bar, Ui.margins(Ui.lp(dp(200), dp(8)), 0, dp(12), 0, 0));
        frame.addView(wait, 0, Ui.flp(Ui.WRAP, Ui.WRAP, Gravity.CENTER));
        new Thread(new Runnable() {
            @Override public void run() {
                if (!world.ready()) {   // the pret archive comes with the first start; "Reload music and maps" fetches it again
                    a.main.post(new Runnable() { @Override public void run() { label.setText(L.t("Die Karten sind noch nicht geladen: Einstellungen › Musik und Karten neu laden.", "The maps are not loaded yet: Settings › Reload music and maps.")); bar.setVisibility(View.GONE); } });
                    return;
                }
                a.main.post(new Runnable() { @Override public void run() { label.setText(L.t("Karte wird gezeichnet …", "Drawing the map …")); bar.setIndeterminate(true); } });
                final android.graphics.Bitmap[] ov;
                try { ov = world.overview(); } catch (Exception e) { return; }
                a.main.post(new Runnable() { @Override public void run() { show(ov, wait); } });
            }
        }).start();
    }

    private void show(android.graphics.Bitmap[] ov, View wait) {
        places();
        view = new WorldView(a, world);
        if (Data.gba(game)) {   // FireRed/LeafGreen: start on Kanto, the Sevii Islands lie to the right
            RectF k = null;
            for (World.Area ar : world.areas) {
                if (ar.id.matches("(ONE|TWO|THREE|FOUR|FIVE|SIX|SEVEN|BIRTH|NAVEL)_.*")) continue;
                RectF r = new RectF(ar.x * World.BLOCK, ar.y * World.BLOCK, (ar.x + ar.w) * World.BLOCK, (ar.y + ar.h) * World.BLOCK);
                if (k == null) k = r; else k.union(r);
            }
            view.start(k);
        } else if (Data.gen2(game)) {   // Gold/Silver/Crystal: start on Johto, Kanto lies to the right
            Set<String> johto = new HashSet<String>();
            for (int i = 0; i < places.length(); i++)
                if ("johto".equals(places.optJSONObject(i).optString("region"))) {
                    JSONArray ms = places.optJSONObject(i).optJSONArray("maps");
                    for (int j = 0; j < ms.length(); j++) johto.add(ms.optString(j));
                }
            RectF k = null;
            for (World.Area ar : world.areas) {
                if (!johto.contains(ar.id) || ar.id.equals("ROUTE_28") || ar.id.equals("SILVER_CAVE_OUTSIDE")) continue;
                RectF r = new RectF(ar.x * World.BLOCK, ar.y * World.BLOCK, (ar.x + ar.w) * World.BLOCK, (ar.y + ar.h) * World.BLOCK);
                if (k == null) k = r; else k.union(r);
            }
            if (k != null) view.start(k);
        }
        view.overview(ov[0], ov[1]);
        view.insets(dp(76), dp(Data.gen2(game) && !Ui.land(a) ? 120 : 70));
        view.overlay(new WorldView.Overlay() { @Override public void draw(Canvas c, Matrix m, float s) { markers(c, m, s); } });
        view.onTap(new WorldView.Tap() { @Override public void at(float x, float y) { tapped(x, y); } });
        frame.addView(view, 0, Ui.flp(Ui.MATCH, Ui.MATCH, Gravity.TOP));
        frame.removeView(wait);
        if (Ui.motion >= 0.3f) {
            view.setAlpha(0f);
            view.setScaleX(1.12f);
            view.setScaleY(1.12f);
            view.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(Ui.ms(520)).setInterpolator(Ui.DECEL).start();
        }
        if (mon > 0) find(Data.get().name(mon));   // also flies to its places
    }

    // ------------------------------------------------------------------------------------------------- places

    private World.Area area(String id) {
        for (World.Area ar : world.areas) if (ar.id.equals(id)) return ar;
        return null;
    }

    /**
     * Where each place sits in the world: outdoor places on their maps, the rest fitted from the Town Map (one fit per
     * Town Map: Gold/Silver/Crystal have one for Johto and one for Kanto).
     */
    private void places() {
        Map<String, List<float[]>> pairs = new HashMap<String, List<float[]>>();
        for (int i = 0; i < places.length(); i++) {
            JSONObject pl = places.optJSONObject(i);
            List<float[]> l = pairs.get(pl.optString("region"));
            if (l == null) pairs.put(pl.optString("region"), l = new ArrayList<float[]>());
            float[] c = center(pl);
            if (c != null) { pos.put(pl.optString("id"), c); l.add(new float[]{pl.optInt("x"), pl.optInt("y"), c[0], c[1]}); }
        }
        for (int i = 0; i < places.length(); i++) {
            JSONObject pl = places.optJSONObject(i);
            if (pos.containsKey(pl.optString("id"))) continue;
            List<float[]> l = pairs.get(pl.optString("region"));
            float[] fx = fit(l, 0), fy = fit(l, 1);
            pos.put(pl.optString("id"), new float[]{fx[0] * pl.optInt("x") + fx[1], fy[0] * pl.optInt("y") + fy[1]});
        }
    }

    private float[] center(JSONObject pl) {
        JSONArray ms = pl.optJSONArray("maps");
        for (int j = 0; j < ms.length(); j++) {
            float x0 = Float.MAX_VALUE, y0 = Float.MAX_VALUE, x1 = -Float.MAX_VALUE, y1 = -Float.MAX_VALUE;
            boolean any = false;
            for (World.Area ar : world.areas) {
                if (!ar.id.equals(ms.optString(j))) continue;
                any = true;
                x0 = Math.min(x0, ar.x); y0 = Math.min(y0, ar.y); x1 = Math.max(x1, ar.x + ar.w); y1 = Math.max(y1, ar.y + ar.h);
            }
            if (any) {
                tops.put(pl.optString("id"), new float[]{(x0 + x1) / 2 * World.BLOCK, y0 * World.BLOCK});
                return new float[]{(x0 + x1) / 2 * World.BLOCK, (y0 + y1) / 2 * World.BLOCK};
            }
        }
        return null;
    }

    /** Least squares: world = a * townMap + b for one axis. */
    private static float[] fit(List<float[]> pairs, int axis) {
        double n = pairs.size(), sx = 0, sy = 0, sxx = 0, sxy = 0;
        for (float[] q : pairs) { double x = q[axis], y = q[2 + axis]; sx += x; sy += y; sxx += x * x; sxy += x * y; }
        double d = n * sxx - sx * sx;
        double k = d == 0 ? 1 : (n * sxy - sx * sy) / d, b = n == 0 ? 0 : (sy - k * sx) / n;
        return new float[]{(float) k, (float) b};
    }

    private float[] where(JSONObject pl) { float[] w = pos.get(pl.optString("id")); return w == null ? new float[]{0, 0} : w; }

    /** The chapter index where a badge is earned. */
    private int badgeChapter(String badge) {
        JSONArray g = Data.get().guide();
        for (int i = 0; i < g.length(); i++) if (badge.equals(g.optJSONObject(i).optString("badge"))) return i;
        return -1;
    }

    private JSONObject placeOfMap(String map) {
        for (int i = 0; i < places.length(); i++) {
            JSONArray ms = places.optJSONObject(i).optJSONArray("maps");
            for (int j = 0; j < ms.length(); j++) if (ms.optString(j).equals(map)) return places.optJSONObject(i);
        }
        return null;
    }

    private JSONObject gymIn(JSONObject place) {
        JSONArray gs = Data.get().gyms();
        JSONArray ms = place.optJSONArray("maps");
        for (int i = 0; i < gs.length(); i++)
            for (int j = 0; j < ms.length(); j++) if (ms.optString(j).equals(gs.optJSONObject(i).optString("city"))) return gs.optJSONObject(i);
        return null;
    }

    /** Lights up the places where a Pokémon is found. */
    private void find(String q) {
        q = q.trim().toLowerCase(Locale.ROOT);
        nests.clear();
        mon = 0;
        Data d = Data.get();
        if (q.length() >= 2) {
            for (int n : d.nos()) {
                String name = d.name(n).toLowerCase(Locale.ROOT), en = d.mon(n).optString("en").toLowerCase(Locale.ROOT);
                if (name.equals(q) || en.equals(q) || (mon == 0 && (name.startsWith(q) || en.startsWith(q)))) mon = n;
                if (name.equals(q) || en.equals(q)) break;
            }
        }
        if (mon > 0) {
            JSONArray loc = d.mon(mon).optJSONObject("loc") == null ? null : d.mon(mon).optJSONObject("loc").optJSONArray(game);
            for (int i = 0; loc != null && i < loc.length(); i++) {
                JSONObject pl = placeOfMap(loc.optJSONObject(i).optString("map"));
                if (pl != null) nests.add(pl.optString("id"));
            }
            hint.setVisibility(View.VISIBLE);
            hint.setText(nests.isEmpty() ? (d.name(mon) + L.t(": NICHT IN DIESER EDITION", ": NOT IN THIS EDITION")).toUpperCase(Locale.ROOT)
                : (d.name(mon) + ": " + nests.size() + (nests.size() == 1 ? L.t(" ORT", " PLACE") : L.t(" ORTE", " PLACES"))).toUpperCase(Locale.ROOT));
        } else hint.setVisibility(View.GONE);
        if (view != null) { view.invalidate(); frameNests(); }
    }

    /** Flies to the places where the Pokémon lives: one place close up, several as far out as they all fit. */
    private void frameNests() {
        if (nests.isEmpty() || view == null) return;
        float x0 = Float.MAX_VALUE, y0 = Float.MAX_VALUE, x1 = -Float.MAX_VALUE, y1 = -Float.MAX_VALUE;
        for (int i = 0; i < places.length(); i++) {
            JSONObject pl = places.optJSONObject(i);
            if (!nests.contains(pl.optString("id"))) continue;
            float[] w = where(pl);
            x0 = Math.min(x0, w[0]); x1 = Math.max(x1, w[0]);
            y0 = Math.min(y0, w[1]); y1 = Math.max(y1, w[1]);
            if (drawn(pl)) continue;
            // a place the map does not draw (Birth Island): take the nearest drawn map into the frame, so it is not empty sea
            World.Area near = null;
            float best = Float.MAX_VALUE;
            for (World.Area ar : world.areas) {
                float dx = (ar.x + ar.w / 2f) * World.BLOCK - w[0], dy = (ar.y + ar.h / 2f) * World.BLOCK - w[1];
                if (dx * dx + dy * dy < best) { best = dx * dx + dy * dy; near = ar; }
            }
            if (near != null) {
                x0 = Math.min(x0, near.x * World.BLOCK); x1 = Math.max(x1, (near.x + near.w) * World.BLOCK);
                y0 = Math.min(y0, near.y * World.BLOCK); y1 = Math.max(y1, (near.y + near.h) * World.BLOCK);
            }
        }
        if (x0 > x1) return;
        final float cx = (x0 + x1) / 2, cy = (y0 + y1) / 2;
        final float bw = Math.max(1, x1 - x0) + World.BLOCK * 8, bh = Math.max(1, y1 - y0) + World.BLOCK * 8;
        view.post(new Runnable() {
            @Override public void run() {
                if (view == null || view.getWidth() == 0) return;
                float fit = Math.min(view.getWidth() / bw, (view.getHeight() - dp(150)) / bh);
                view.flyTo(cx, cy, Math.min(CITY, Math.max(view.minScale(), fit)), null);
            }
        });
    }

    /** Whether one of the place's maps is drawn on the region map. */
    private boolean drawn(JSONObject pl) {
        JSONArray ms = pl.optJSONArray("maps");
        for (World.Area ar : world.areas)
            for (int j = 0; ms != null && j < ms.length(); j++) if (ms.optString(j).equals(ar.id)) return true;
        return false;
    }

    private void markers(Canvas c, Matrix m, float s) {
        float dens = a.getResources().getDisplayMetrics().density;
        float block = s * World.BLOCK;
        float t = (SystemClock.uptimeMillis() % 1600) / 1600f;
        float[] pt = new float[2];
        RectF r = new RectF();
        // where the Pokémon lives: its maps glow
        if (!nests.isEmpty()) {
            for (World.Area ar : world.areas) {
                JSONObject pl = placeOfMap(ar.id);
                if (pl == null || !nests.contains(pl.optString("id"))) continue;
                r.set(ar.x * World.BLOCK, ar.y * World.BLOCK, (ar.x + ar.w) * World.BLOCK, (ar.y + ar.h) * World.BLOCK);
                m.mapRect(r);
                p.setStyle(Paint.Style.FILL);
                p.setColor(Ui.alpha(0xFFFF3B5C, 0.16f + 0.12f * (float) Math.sin(t * Math.PI * 2)));
                c.drawRoundRect(r, 8 * dens, 8 * dens, p);
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(2.5f * dens);
                p.setColor(0xFFFF3B5C);
                c.drawRoundRect(r, 8 * dens, 8 * dens, p);
            }
        }
        float labels = Math.max(0, Math.min(1, 1.6f - block / 14f));   // town names fade out once the town map is readable
        taken.clear();
        int pills = 0;   // the town labels come first (they claim their space), then the dots and routes around them
        for (int phase = 0; phase < 2; phase++) {
        if (phase == 1) pills = taken.size();
        for (int i = 0; i < places.length(); i++) {
            JSONObject pl = places.optJSONObject(i);
            if ("city".equals(pl.optString("kind")) != (phase == 0)) continue;
            float[] w = where(pl);
            pt[0] = w[0];
            pt[1] = w[1];
            m.mapPoints(pt);
            if (pt[0] < -200 || pt[1] < -200 || pt[0] > c.getWidth() + 200 || pt[1] > c.getHeight() + 200) continue;
            String kind = pl.optString("kind");
            boolean nest = nests.contains(pl.optString("id"));
            JSONObject gym = gymIn(pl);
            if (nest && !"route".equals(kind)) {   // a ripple
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(3 * dens);
                p.setColor(Ui.alpha(0xFFFF3B5C, 1 - t));
                c.drawCircle(pt[0], pt[1], (14 + 26 * t) * dens, p);
            }
            if ("city".equals(kind)) {
                String name = pl.optString("name");
                float[] top = tops.get(pl.optString("id"));
                float near = Math.max(0, Math.min(1, (block - 8f) / 6f));   // close up the name moves to the town's edge
                if (top != null && near > 0) {
                    float[] q = {top[0], top[1]};
                    m.mapPoints(q);
                    pt[0] = pt[0] + (q[0] - pt[0]) * near;
                    pt[1] = pt[1] + (q[1] + 22 * dens - pt[1]) * near;
                }
                if (block < 6) name = name.replaceAll(" (City|Town)$", "").replaceAll("^(Indigo Plateau)$", "Indigo");
                pill(c, name, pt[0], pt[1], gym == null ? 0 : GuideScreen.BADGE_COLORS[emblem(gym.optInt("n")) - 1], gym == null ? 0 : gym.optInt("n"), 1, dens);
            } else if ("route".equals(kind)) {
                float al = Math.max(0, Math.min(1, (block - 2.2f) / 2f)) * Math.max(labels, 0.0f);
                if (nest) al = 1;
                if (al <= 0.02f) continue;
                String n = pl.optString("name").replaceAll("[^0-9]", "");
                if (!nest && underPill(pt[0], pt[1], 11 * dens, pills)) continue;
                p.setStyle(Paint.Style.FILL);
                p.setColor(Ui.alpha(nest ? 0xFFFF3B5C : 0xFFFFFFFF, al * 0.95f));
                c.drawCircle(pt[0], pt[1], 11 * dens, p);
                p.setColor(Ui.alpha(nest ? 0xFFFFFFFF : 0xFF3E4A5B, al));
                p.setTextAlign(Paint.Align.CENTER);
                p.setTypeface(Ui.BLACK);
                p.setTextSize(10.5f * dens);
                c.drawText(n, pt[0], pt[1] + 3.8f * dens, p);
            } else {
                float al = Math.max(nest ? 1 : 0, Math.min(1, (block - 1.6f) / 2f)) * Math.max(labels, nest ? 1 : 0.6f);
                if (al <= 0.02f) continue;
                float mr = (block > 3.5f || nest ? 8 : 5.5f) * dens;
                if (!nest && underPill(pt[0], pt[1], mr + dens, pills)) continue;   // a dot never sits on a town's name
                p.setStyle(Paint.Style.FILL);
                p.setColor(Ui.alpha(0x33000000, al));
                c.drawCircle(pt[0], pt[1] + 1.5f * dens, mr + 0.5f * dens, p);
                p.setColor(Ui.alpha(nest ? 0xFFFF3B5C : 0xFF7A5BD6, al));
                c.drawCircle(pt[0], pt[1], mr, p);
                p.setColor(Ui.alpha(0xFFFFFFFF, al));
                c.drawCircle(pt[0], pt[1], mr * 0.38f, p);
                if (block > 3.5f || nest) {
                    p.setTypeface(Ui.BOLD);
                    p.setTextSize(11 * dens);
                    p.setTextAlign(Paint.Align.CENTER);
                    p.setColor(Ui.alpha(0xCCFFFFFF, al));
                    float tw = p.measureText(pl.optString("name"));
                    r.set(pt[0] - tw / 2 - 6 * dens, pt[1] + 11 * dens, pt[0] + tw / 2 + 6 * dens, pt[1] + 27 * dens);
                    boolean hit = false;   // two places on one spot (Silph Co. and the Rocket hideout): only the first gets its name
                    for (RectF o : taken) if (RectF.intersects(o, r)) { hit = true; break; }
                    if (hit && !nest) continue;
                    taken.add(new RectF(r));
                    c.drawRoundRect(r, 8 * dens, 8 * dens, p);
                    p.setColor(Ui.alpha(0xFF2B3340, al));
                    c.drawText(pl.optString("name"), pt[0], pt[1] + 23 * dens, p);
                }
            }
        }
        }
    }

    /** Whether a dot of this radius at (x, y) would sit on one of the first n labels (the town names). */
    private boolean underPill(float x, float y, float rad, int n) {
        for (int i = 0; i < n; i++) {
            RectF o = taken.get(i);
            if (x + rad > o.left && x - rad < o.right && y + rad > o.top && y - rad < o.bottom) return true;
        }
        return false;
    }

    /** A town label: a white pill with the name, and the gym's badge color and number when it has one. */
    private void pill(Canvas c, String name, float x, float y, int badge, int n, float al, float dens) {
        if (al <= 0.02f) return;
        p.setTypeface(Ui.BLACK);
        p.setTextSize(11.5f * dens);
        p.setTextAlign(Paint.Align.LEFT);
        float tw = p.measureText(name), dot = badge != 0 ? 18 * dens : 0;
        float w = tw + 16 * dens + dot, h = 24 * dens;
        float edge = 6 * dens;
        x = Math.max(w / 2 + edge, Math.min(c.getWidth() - w / 2 - edge, x));
        RectF r = new RectF(x - w / 2, y - h / 2, x + w / 2, y + h / 2);
        for (int k = 0; k < 4; k++) {   // step aside when another label is already there
            boolean hit = false;
            for (RectF o : taken) if (RectF.intersects(o, r)) { hit = true; break; }
            if (!hit) break;
            r.offset(0, h + 3 * dens);
            y += h + 3 * dens;
        }
        taken.add(new RectF(r));
        p.setStyle(Paint.Style.FILL);
        p.setColor(Ui.alpha(0x26000000, al));
        c.drawRoundRect(new RectF(r.left, r.top + 2 * dens, r.right, r.bottom + 2 * dens), h / 2, h / 2, p);
        p.setColor(Ui.alpha(0xFFFFFFFF, al));
        c.drawRoundRect(r, h / 2, h / 2, p);
        float tx = r.left + 8 * dens;
        if (badge != 0) {
            p.setColor(Ui.alpha(badge, al));
            c.drawCircle(tx + 7 * dens, y, 7.5f * dens, p);
            p.setColor(Ui.alpha(Ui.ink(badge), al));
            p.setTextSize(9 * dens);
            p.setTextAlign(Paint.Align.CENTER);
            c.drawText(String.valueOf(n), tx + 7 * dens, y + 3.2f * dens, p);
            p.setTextAlign(Paint.Align.LEFT);
            p.setTextSize(11.5f * dens);
            tx += dot;
        }
        p.setColor(Ui.alpha(0xFF1D2430, al));
        c.drawText(name, tx, y + 4.1f * dens, p);
    }

    private void tapped(float x, float y) {
        float s = view.scale();
        JSONObject best = null;
        double bd = Double.MAX_VALUE;
        for (int i = 0; i < places.length(); i++) {
            JSONObject pl = places.optJSONObject(i);
            float[] w = where(pl);
            double d = Math.hypot(w[0] - x, w[1] - y) * s;
            if (d < bd) { bd = d; best = pl; }
        }
        float dens = a.getResources().getDisplayMetrics().density;
        if (best != null && bd < 34 * dens) {
            if (s < CITY * 0.7f && !"route".equals(best.optString("kind"))) {   // far out: fly in first, details on the next tap
                float[] w = where(best);
                Sound.get().sfx("SFX_Press_AB_1");
                view.flyTo(w[0], w[1], CITY, null);
            } else openPlace(best, false);
            return;
        }
        for (World.Area ar : world.areas) {
            if (x >= ar.x * World.BLOCK && y >= ar.y * World.BLOCK && x < (ar.x + ar.w) * World.BLOCK && y < (ar.y + ar.h) * World.BLOCK) {
                openPlace(placeOfMap(ar.id), false);
                return;
            }
        }
    }

    /** Details of a place: gym and badge, wild Pokémon, link to the walkthrough. */
    private void openPlace(final JSONObject pl, boolean focus) {
        if (pl == null) return;
        Sound.get().sfx("SFX_Press_AB_1");
        if (focus) { float[] w = where(pl); view.flyTo(w[0], w[1], CITY, null); }
        Data d = Data.get();
        LinearLayout c = Ui.col(a);
        c.addView(Ui.label(a, ("city".equals(pl.optString("kind")) ? L.t("STADT", "TOWN") : "route".equals(pl.optString("kind")) ? "ROUTE" : L.t("ORT", "PLACE")), 7, Ui.HI));
        c.addView(Ui.heading(a, pl.optString("name"), 24), Ui.margins(Ui.lp(Ui.WRAP, Ui.WRAP), 0, dp(8), 0, dp(4)));
        JSONObject gym = gymIn(pl);
        if (gym != null) {
            JSONObject leader = d.trainers(game).optJSONObject(gym.optString("leader"));
            LinearLayout g = Ui.row(a);
            g.setBackground(Ui.panel(a, GuideScreen.BADGE_COLORS[emblem(gym.optInt("n")) - 1]));
            g.setPadding(dp(12), dp(10), dp(12), dp(10));
            g.addView(GuideScreen.badge(a, emblem(gym.optInt("n")), true), Ui.lp(dp(36), dp(36)));
            LinearLayout gt = Ui.col(a);
            gt.addView(Ui.text(a, L.t("Arena ", "Gym ") + gym.optInt("n") + ": " + (leader == null ? "" : leader.optString("name")), 15, Ui.TEXT, Ui.BLACK));
            gt.addView(Ui.text(a, gym.optString("badge"), 13, Ui.DIM, Ui.MEDIUM), Ui.margins(Ui.lp(Ui.WRAP, Ui.WRAP), 0, dp(3), 0, 0));
            g.addView(gt, Ui.margins(Ui.lp(0, Ui.WRAP, 1), dp(12), 0, dp(8), 0));
            g.addView(TypeTag.of(a, gym.optString("type"), true));
            c.addView(g, Ui.margins(Ui.lp(Ui.MATCH, Ui.WRAP), 0, dp(10), 0, 0));
        }
        final List<World.Area> floors = DungeonScreen.floorsOf(world, pl.optJSONArray("maps"));
        if (!floors.isEmpty() && !"city".equals(pl.optString("kind")) && !"route".equals(pl.optString("kind"))) {
            String n = floors.size() == 1 ? L.t("Karte ansehen", "View the map") : L.t("Karten der ", "Maps of the ") + floors.size() + L.t(" Etagen", " floors");
            c.addView(Key.glyph(a, Glyph.MAP, n, 0xFF3DDC84, false, new Runnable() {
                @Override public void run() {
                    if (a.sheetClose != null) a.sheetClose.run();
                    a.push(new DungeonScreen(game, pl.optString("name"), floors), MainActivity.Anim.ZOOM);
                }
            }), Ui.margins(Ui.lp(Ui.MATCH, dp(54)), 0, dp(12), 0, 0));
        }
        Map<String, List<JSONObject>> by = new LinkedHashMap<String, List<JSONObject>>();
        Set<String> seen = new HashSet<String>();
        JSONArray ms = pl.optJSONArray("maps");
        for (int i = 0; i < ms.length(); i++) {
            for (JSONObject e : d.at(game, ms.optString(i))) {
                String k = e.optString("how") + ":" + e.optInt("no");
                if (!seen.add(k)) continue;
                List<JSONObject> l = by.get(e.optString("how"));
                if (l == null) by.put(e.optString("how"), l = new ArrayList<JSONObject>());
                l.add(e);
            }
        }
        if (by.isEmpty()) c.addView(Ui.body(a, L.t("Hier gibt es keine wilden Pokémon.", "No wild Pokémon here.")), Ui.margins(Ui.lp(Ui.WRAP, Ui.WRAP), 0, dp(12), 0, 0));
        for (Map.Entry<String, List<JSONObject>> en : by.entrySet()) {
            c.addView(Ui.label(a, Data.method(en.getKey()).toUpperCase(Locale.ROOT), 7, Ui.TEAL), Ui.margins(Ui.lp(Ui.WRAP, Ui.WRAP), 0, dp(14), 0, dp(8)));
            List<Integer> nos = new ArrayList<Integer>();
            for (JSONObject e : en.getValue()) nos.add(e.optInt("no"));
            c.addView(Page.strip(a, nos, game, 70));
        }
        int chapter = d.chapterOf(game, ms);   // the chapter about most of the place's maps
        if (chapter >= 0) {
            final int ch = chapter;
            c.addView(Key.glyph(a, Glyph.GUIDE, L.t("Kapitel ", "Chapter ") + (ch + 1) + ": " + d.guide().optJSONObject(ch).optString("title"), Ui.GOLD, false, new Runnable() {
                @Override public void run() {
                    if (a.sheetClose != null) a.sheetClose.run();
                    a.push(new ChapterScreen(game, ch), MainActivity.Anim.SLIDE);
                }
            }), Ui.margins(Ui.lp(Ui.MATCH, dp(54)), 0, dp(18), 0, 0));
        }
        Sheet.show(a, c);
    }

}
