package app.pocketguide.ui.screens;

import android.graphics.Bitmap;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import app.pocketguide.data.Data;
import app.pocketguide.data.L;
import app.pocketguide.data.MapArt;
import app.pocketguide.data.Prefs;
import app.pocketguide.data.Progress;
import app.pocketguide.data.Pret;
import app.pocketguide.data.Sound;
import app.pocketguide.data.Sprites;
import app.pocketguide.ui.MainActivity;
import app.pocketguide.ui.Screen;
import app.pocketguide.ui.kit.Flow;
import app.pocketguide.ui.kit.Glyph;
import app.pocketguide.ui.kit.GlyphView;
import app.pocketguide.ui.kit.Key;
import app.pocketguide.ui.kit.Ui;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.json.JSONArray;
import org.json.JSONObject;

/** One chapter of the walkthrough: text, important fights, and every map with its trainers, items and wild Pokémon. */
public final class ChapterScreen extends Screen {
    private final String game;
    private final int idx;
    private JSONObject ch;
    private int color;

    public ChapterScreen(String game, int idx) {
        this.game = game;
        this.idx = idx;
    }

    @Override protected String title() { return L.t("Kapitel ", "Chapter ") + (idx + 1); }

    @Override protected String game() { return game; }

    @Override protected Section section() { return Section.GUIDE; }

    @Override protected String music() {
        JSONObject c = Data.get().guide().optJSONObject(idx);
        if (!c.optString("music").isEmpty()) return c.optString("music");
        JSONArray maps = c.optJSONArray("maps");
        for (int i = 0; i < maps.length(); i++) {
            JSONObject m = Data.get().maps(game).optJSONObject(maps.optString(i));
            if (m != null && !m.optString("music").isEmpty()) return m.optString("music");
        }
        return null;
    }

    @Override protected boolean key(KeyEvent e) {
        if (e.getKeyCode() == KeyEvent.KEYCODE_BUTTON_R1) { go(idx + 1); return true; }
        if (e.getKeyCode() == KeyEvent.KEYCODE_BUTTON_L1) { go(idx - 1); return true; }
        return false;
    }

    private void go(int i) {
        JSONArray g = Data.get().guide();
        int step = i > idx ? 1 : -1;
        while (i >= 0 && i < g.length() && !g.optJSONObject(i).optString("games").contains(Data.side(game))) i += step;
        if (i < 0 || i >= g.length()) { Sound.get().sfx("SFX_Denied_1"); return; }
        a.back();
        final int target = i;
        a.main.postDelayed(new Runnable() { @Override public void run() { a.push(new ChapterScreen(game, target), MainActivity.Anim.SLIDE); } }, Ui.ms(220) + 30);
    }

    @Override protected View create() {
        ch = Data.get().guide().optJSONObject(idx);
        color = Data.get().gameColor(game);
        Page p = new Page(a, color);
        LinearLayout col = p.col;
        LinearLayout hero = Ui.col(a);
        hero.setBackground(Ui.panel(a, color));
        hero.setPadding(dp(16), dp(14), dp(16), dp(16));
        hero.addView(Ui.label(a, L.t("KAPITEL ", "CHAPTER ") + (idx + 1), 8, Ui.HI));
        hero.addView(Ui.heading(a, ch.optString("title"), 25), Ui.margins(Ui.lp(Ui.MATCH, Ui.WRAP), 0, dp(10), 0, 0));
        if (!ch.optString("badge").isEmpty()) {
            LinearLayout b = Ui.row(a);
            b.addView(GuideScreen.badge(a, GuideScreen.badgeNo(idx), true), Ui.lp(dp(24), dp(24)));
            b.addView(Ui.label(a, ch.optString("badge").toUpperCase(java.util.Locale.ROOT), 7, Ui.HI), Ui.margins(Ui.lp(Ui.WRAP, Ui.WRAP), dp(8), 0, 0, 0));
            hero.addView(b, Ui.margins(Ui.lp(Ui.WRAP, Ui.WRAP), 0, dp(12), 0, 0));
        }
        col.addView(hero);

        text(col, ch.optString("text"));
        JSONArray bosses = ch.optJSONObject("bosses") == null ? null : ch.optJSONObject("bosses").optJSONArray(Data.side(game));
        if (bosses != null && bosses.length() > 0) {
            col.addView(Page.section(a, L.t("Wichtige Kämpfe", "Key battles"), 0xFFFF7A1A));
            for (int i = 0; i < bosses.length(); i++) {
                JSONObject t = Data.get().trainers(game).optJSONObject(bosses.optString(i));
                if (t != null) col.addView(trainerCard(t, true));
            }
        }
        JSONArray maps = ch.optJSONArray("maps");
        for (int i = 0; i < maps.length(); i++) {
            JSONObject m = Data.get().maps(game).optJSONObject(maps.optString(i));
            if (m != null) col.addView(mapCard(maps.optString(i), m));
        }
        col.addView(footer());
        Ui.stagger(col, 80, 40);
        return p.scroll;
    }

    /** The hand-written text: paragraphs, "- " lists, "> " tip boxes, and [rb]/[y]/[fr]/[lg]/[gs]/[g]/[s]/[c] lines for one game only. */
    private void text(LinearLayout body, String raw) {
        String side = Data.side(game);
        for (String line : raw.split("\n")) {
            String l = line.trim();
            if (l.isEmpty()) continue;
            if (l.matches("^\\[(rb|y|fr|lg|gs|g|s|c)\\].*")) {
                String own = "firered".equals(game) ? "fr" : "leafgreen".equals(game) ? "lg" : "gold".equals(game) ? "g" : "silver".equals(game) ? "s" : side;
                if (!l.startsWith("[" + own + "]") && !l.startsWith("[" + side + "]")) continue;
                l = l.substring(l.indexOf(']') + 1).trim();
            }
            if (l.startsWith("> ")) {
                LinearLayout tip = Ui.row(a);
                tip.setGravity(Gravity.TOP);
                GradientDrawable g = Ui.gradient(Ui.alpha(Ui.GOLD, 0.16f), Ui.alpha(Ui.GOLD, 0.06f), GradientDrawable.Orientation.TOP_BOTTOM, dp(12));
                g.setStroke(dp(2), Ui.alpha(Ui.GOLD, 0.6f));
                tip.setBackground(g);
                tip.setPadding(dp(12), dp(12), dp(14), dp(12));
                tip.addView(new GlyphView(a, Glyph.STAR, Ui.HI), Ui.margins(Ui.lp(dp(20), dp(20)), 0, 0, dp(10), 0));
                String s = l.substring(2).replaceFirst("^(Tipp|Tip):\\s*", "");
                TextView t = Ui.text(a, Ui.rich(s), 15, Ui.TEXT, Ui.REGULAR);
                t.setLineSpacing(0, 1.28f);
                tip.addView(t, Ui.lp(0, Ui.WRAP, 1));
                body.addView(tip, Ui.margins(Ui.lp(Ui.MATCH, Ui.WRAP), 0, dp(14), 0, dp(2)));
            } else if (l.startsWith("- ")) {
                LinearLayout r = Ui.row(a);
                r.setGravity(Gravity.TOP);
                View dot = new View(a);
                dot.setBackground(Ui.round(color, dp(2)));
                r.addView(dot, Ui.margins(Ui.lp(dp(8), dp(8)), dp(4), dp(8), dp(12), 0));
                TextView t = Ui.text(a, Ui.rich(l.substring(2)), 16, Ui.DIM, Ui.REGULAR);
                t.setLineSpacing(0, 1.28f);
                r.addView(t, Ui.lp(0, Ui.WRAP, 1));
                body.addView(r, Ui.margins(Ui.lp(Ui.MATCH, Ui.WRAP), 0, dp(8), 0, 0));
            } else {
                TextView t = Ui.text(a, Ui.rich(l), 16, Ui.DIM, Ui.REGULAR);
                t.setLineSpacing(0, 1.3f);
                body.addView(t, Ui.margins(Ui.lp(Ui.MATCH, Ui.WRAP), 0, dp(14), 0, 0));
            }
        }
    }

    private View trainerCard(JSONObject t, boolean big) {
        Data d = Data.get();
        String cls = t.optString("cls");
        JSONArray team = t.optJSONArray("team");
        int accent = d.primaryColor(team.optJSONArray(team.length() - 1).optInt(0));
        LinearLayout card = Ui.col(a);
        card.setBackground(Ui.panel(a, big ? accent : 0));
        card.setPadding(dp(12), dp(12), dp(12), dp(12));
        LinearLayout head = Ui.row(a);
        if (big) {
            ImageView pic = new ImageView(a);
            pic.setScaleType(ImageView.ScaleType.FIT_CENTER);
            GradientDrawable bg = Ui.gradient(0xFFE4EED8, 0xFFC9DBB8, GradientDrawable.Orientation.TOP_BOTTOM, dp(8));
            bg.setStroke(dp(2), 0xFF3A4A35);
            pic.setBackground(bg);
            pic.setPadding(dp(4), dp(4), dp(4), dp(4));
            if (t.has("pic")) Sprites.trainerGba(pic, t.optJSONArray("pic"));
            else if (!t.optString("gfx").isEmpty()) Sprites.trainerGbc(pic, Data.side(game), t.optString("gfx"));
            else Sprites.trainer(pic, Data.side(game), cls, accent);
            head.addView(pic, Ui.margins(Ui.lp(dp(66), dp(66)), 0, 0, dp(12), 0));
        }
        LinearLayout tc = Ui.col(a);
        String name = t.optString("name");
        if (cls.startsWith("RIVAL")) name += L.t(" (mit ", " (with ") + d.name(team.optJSONArray(team.length() - 1).optInt(0)) + ")";
        tc.addView(Ui.text(a, name, big ? 17 : 15, Ui.TEXT, Ui.BLACK));
        int max = 0;
        for (int i = 0; i < team.length(); i++) max = Math.max(max, team.optJSONArray(i).optInt(1));
        tc.addView(Ui.label(a, team.length() + " POKÉMON  LV" + max, 7, Ui.DIM), Ui.margins(Ui.lp(Ui.WRAP, Ui.WRAP), 0, dp(6), 0, 0));
        head.addView(tc, Ui.lp(0, Ui.WRAP, 1));
        card.addView(head);
        List<View> r = new ArrayList<View>();
        for (int i = 0; i < team.length(); i++) {
            JSONArray e = team.optJSONArray(i);
            r.add(Page.mon(a, e.optInt(0), game, big ? 72 : 62, "LV" + e.optInt(1)));
        }
        card.addView(Page.rows(a, r, big ? 72 : 62), Ui.margins(Ui.lp(Ui.MATCH, Ui.WRAP), 0, dp(10), 0, 0));
        card.setLayoutParams(Ui.margins(Ui.lp(Ui.MATCH, Ui.WRAP), 0, 0, 0, dp(10)));
        return card;
    }

    private View mapCard(final String mapId, JSONObject m) {
        LinearLayout box = Ui.col(a);
        box.setLayoutParams(Ui.margins(Ui.lp(Ui.MATCH, Ui.WRAP), 0, dp(10), 0, 0));
        box.addView(Page.section(a, m.optString("name"), 0xFF3DDC84));
        final FrameLayout frame = new FrameLayout(a);
        GradientDrawable fb = Ui.round(0xFF0A1018, dp(10));
        fb.setStroke(dp(3), Ui.BEZEL_DARK);
        frame.setBackground(fb);
        frame.setPadding(dp(3), dp(3), dp(3), dp(3));
        frame.setClipToOutline(true);
        final ImageView img = new ImageView(a);
        img.setAdjustViewBounds(true);
        img.setScaleType(ImageView.ScaleType.FIT_CENTER);
        frame.addView(img, Ui.flp(Ui.MATCH, Ui.WRAP, Gravity.CENTER));
        final TextView loading = Ui.label(a, Pret.ready(a, Data.side(game)) ? L.t("KARTE LÄDT ...", "LOADING MAP ...") : L.t("KARTEN NACH DEM LADEN DER SPIELDATEN", "MAPS APPEAR ONCE THE GAME DATA IS LOADED"), 7, Ui.FAINT);
        loading.setGravity(Gravity.CENTER);
        loading.setPadding(dp(16), dp(36), dp(16), dp(36));
        frame.addView(loading, Ui.flp(Ui.MATCH, Ui.WRAP, Gravity.CENTER));
        GlyphView zoom = new GlyphView(a, Glyph.ZOOM, 0xFFFFFFFF);
        zoom.setBackground(Ui.round(0xB3000000, dp(8)));
        zoom.setPadding(dp(6), dp(6), dp(6), dp(6));
        frame.addView(zoom, Ui.flp(dp(34), dp(34), Gravity.END | Gravity.BOTTOM));
        ((FrameLayout.LayoutParams) zoom.getLayoutParams()).setMargins(0, 0, dp(8), dp(8));
        box.addView(frame);
        frame.setClickable(true);
        frame.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { Sound.get().sfx("SFX_Press_AB_1"); a.push(new MapScreen(game, mapId), MainActivity.Anim.ZOOM); }
        });
        new Thread(new Runnable() {
            @Override public void run() {
                final Bitmap b = MapArt.render(a, game, mapId);
                a.main.post(new Runnable() {
                    @Override public void run() {
                        if (b == null) return;
                        BitmapDrawable d = new BitmapDrawable(a.getResources(), b);
                        d.setFilterBitmap(false);
                        img.setImageDrawable(d);
                        // landscape: a map is never taller than the display shows at once (tap opens it whole)
                        if (Ui.land(a)) img.setMaxHeight(Math.max(dp(200), a.stack.getHeight() - dp(70)));
                        else if (b.getHeight() > b.getWidth() * 1.4f) img.setMaxHeight(dp(420));
                        loading.setVisibility(View.GONE);
                        img.setAlpha(0f);
                        img.animate().alpha(1f).setDuration(Ui.ms(300)).start();
                    }
                });
            }
        }).start();

        List<JSONObject> wild = Data.get().at(game, mapId);
        Map<String, List<JSONObject>> by = new LinkedHashMap<String, List<JSONObject>>();
        for (JSONObject e : wild) {
            List<JSONObject> l = by.get(e.optString("how"));
            if (l == null) by.put(e.optString("how"), l = new ArrayList<JSONObject>());
            l.add(e);
        }
        for (Map.Entry<String, List<JSONObject>> en : by.entrySet()) {
            box.addView(sub(Data.method(en.getKey())));
            List<View> r = new ArrayList<View>();
            java.util.Collections.sort(en.getValue(), new java.util.Comparator<JSONObject>() {
                @Override public int compare(JSONObject x, JSONObject y) { return Double.compare(y.optDouble("p", 0), x.optDouble("p", 0)); }
            });
            for (JSONObject e : en.getValue()) {
                JSONArray lv = e.optJSONArray("lv");
                String s = lv == null ? "" : "LV" + lv.optInt(0) + (lv.optInt(1) != lv.optInt(0) ? "-" + lv.optInt(1) : "");
                if (e.has("p")) s += " " + Math.max(1, Math.round(e.optDouble("p") * 100)) + "%";
                r.add(Page.mon(a, e.optInt("no"), game, 66, s.trim()));
            }
            box.addView(Page.rows(a, r, 66));
        }
        JSONArray objs = m.optJSONArray("objs");
        List<String> items = new ArrayList<String>();
        List<JSONObject> trainers = new ArrayList<JSONObject>();
        for (int i = 0; objs != null && i < objs.length(); i++) {
            JSONObject o = objs.optJSONObject(i);
            if (o.has("item")) items.add(o.optString("item"));
            if (o.has("t")) {
                JSONArray t = o.optJSONArray("t");
                if (t.length() == 0) continue;
                // Red/Blue: [class, number]; FireRed/LeafGreen: [trainer id]
                JSONObject tr = Data.get().trainers(game).optJSONObject(t.length() == 1 ? t.optString(0) : t.optString(0) + ":" + t.optInt(1));
                if (tr != null && !tr.optBoolean("boss") && tr.optJSONArray("team") != null && tr.optJSONArray("team").length() > 0) trainers.add(tr);
            }
        }
        JSONArray hid = m.optJSONArray("hidden");
        // gifts: what people on this map hand over (Oak's Poké Balls, the Bicycle, HMs ...), from the item data
        List<String> gifts = new ArrayList<String>();
        for (JSONObject it : Data.get().items(game)) {
            JSONArray w = it.optJSONObject("where").optJSONArray(game);
            for (int i = 0; w != null && i < w.length(); i++)
                if (w.optJSONObject(i).optString("how").equals("gift") && w.optJSONObject(i).optString("map").equals(mapId)) gifts.add(it.optString("name"));
        }
        if (!items.isEmpty() || !gifts.isEmpty() || (hid != null && hid.length() > 0)) {
            box.addView(sub("Items"));
            Flow fl = new Flow(a, dp(6));
            java.util.Map<String, Integer> copies = new java.util.HashMap<String, Integer>();   // the same item twice on a map
            for (String it : items) fl.addView(itemChip(it, "ball", mapId, copy(copies, "b" + it)));
            for (int i = 0; hid != null && i < hid.length(); i++) fl.addView(itemChip(hid.optJSONArray(i).optString(2), "hidden", mapId, copy(copies, "h" + hid.optJSONArray(i).optString(2))));
            for (String it : gifts) fl.addView(itemChip(it, "gift", mapId, 0));
            box.addView(fl);
        }
        if (!trainers.isEmpty()) {
            box.addView(sub(L.t("Trainer", "Trainers") + " (" + trainers.size() + ")"));
            for (JSONObject t : trainers) box.addView(trainerCard(t, false));
        }
        return box;
    }

    private TextView sub(String s) {
        TextView t = Ui.label(a, s.toUpperCase(java.util.Locale.ROOT), 7, Ui.TEAL);
        t.setLayoutParams(Ui.margins(Ui.lp(Ui.WRAP, Ui.WRAP), 0, dp(14), 0, dp(8)));
        return t;
    }

    /** 0 for the first of an item on this map, 1 for the second ... */
    private static int copy(java.util.Map<String, Integer> seen, String k) {
        Integer n = seen.get(k);
        seen.put(k, n == null ? 1 : n + 1);
        return n == null ? 0 : n;
    }

    /** An item on the map (how: ball, hidden or gift); a tap ticks it off as picked up (or back), when the item data knows the place. */
    private View itemChip(String name, String how, String mapId, final int copy) {
        final boolean hidden = how.equals("hidden"), gift = how.equals("gift");
        final Glyph icon = hidden ? Glyph.STAR : gift ? Glyph.BAG : Glyph.BALL;
        final LinearLayout c = Ui.row(a);
        c.setPadding(dp(8), dp(6), dp(10), dp(6));
        final GlyphView g = new GlyphView(a, icon, Ui.HI);
        c.addView(g, Ui.margins(Ui.lp(dp(16), dp(16)), 0, 0, dp(6), 0));
        final TextView t = Ui.text(a, name + (hidden ? L.t(" (versteckt)", " (hidden)") : gift ? L.t(" (Geschenk)", " (gift)") : ""), 13, Ui.TEXT, Ui.MEDIUM);
        c.addView(t);
        JSONObject[] f = Progress.find(Data.get().items(game), game, name, how, mapId);
        // Yellow moved a few items between a ball and a hidden spot on the same map: either one is the place
        if (f == null && !gift) f = Progress.find(Data.get().items(game), game, name, hidden ? "ball" : "hidden", mapId);
        final JSONObject[] at = f;
        final Runnable paint = new Runnable() {
            @Override public void run() {
                boolean got = at != null && Progress.got(a, game, at[0], at[1], copy);
                c.setBackground(got ? Ui.outline(Ui.alpha(Ui.GREEN, 0.14f), Ui.alpha(Ui.GREEN, 0.7f), dp(1.5f), dp(8))
                    : hidden ? Ui.outline(0, Ui.alpha(Ui.GOLD, 0.6f), dp(1.5f), dp(8)) : Ui.outline(Ui.alpha(Ui.GOLD, 0.16f), Ui.alpha(Ui.GOLD, 0.5f), dp(1.5f), dp(8)));
                g.set(got ? Glyph.CHECK : icon, got ? 0xFF1E7A45 : Ui.HI);
                t.setTextColor(got ? Ui.DIM : Ui.TEXT);
            }
        };
        paint.run();
        if (at != null) {
            c.setClickable(true);
            c.setFocusable(true);
            c.setForeground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x22000000), null, Ui.round(0xFFFFFFFF, dp(8))));
            c.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    boolean on = !Progress.got(a, game, at[0], at[1], copy);
                    Progress.got(a, game, at[0], at[1], copy, on);
                    Sound.get().sfx(on ? "SFX_Get_Item1_1" : "SFX_Press_AB_1");
                    paint.run();
                }
            });
        }
        return c;
    }

    private View footer() {
        LinearLayout f = Ui.col(a);
        final boolean done = Prefs.chapter(a, game) >= idx;
        final Key mark = Key.glyph(a, done ? Glyph.CHECK : Glyph.BADGE, done ? L.t("Erledigt", "Done") : L.t("Kapitel abschließen", "Finish chapter"),
            done ? Ui.GREEN : Ui.GOLD, false, null);
        mark.sound(null);
        mark.onTap(new Runnable() {
            @Override public void run() {
                boolean nowDone = Prefs.chapter(a, game) < idx;
                Prefs.chapter(a, game, nowDone ? idx : idx - 1);
                if (nowDone) {
                    Sound.get().sfx(ch.optString("badge").isEmpty() ? "SFX_Get_Item1_1" : "SFX_Get_Key_Item_1");
                    a.toast(ch.optString("badge").isEmpty() ? L.t("Kapitel erledigt!", "Chapter done!") : ch.optString("badge") + L.t(" erhalten!", " obtained!"));
                    a.pulse();
                } else Sound.get().sfx("SFX_Press_AB_1");
                a.back();
            }
        });
        f.addView(mark, Ui.margins(Ui.lp(Ui.MATCH, dp(58)), 0, dp(28), 0, dp(12)));
        LinearLayout nav = Ui.row(a);
        nav.addView(Key.glyph(a, Glyph.PREV, L.t("Zurück", "Previous"), Ui.KEY, false, new Runnable() { @Override public void run() { go(idx - 1); } }), Ui.lp(0, dp(52), 1));
        nav.addView(new View(a), Ui.lp(dp(10), 1));
        nav.addView(Key.glyph(a, Glyph.NEXT, L.t("Weiter", "Next"), Ui.KEY, false, new Runnable() { @Override public void run() { go(idx + 1); } }), Ui.lp(0, dp(52), 1));
        f.addView(nav);
        return f;
    }
}
