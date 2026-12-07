package app.pocketguide.ui.screens;

import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import app.pocketguide.data.Data;
import app.pocketguide.data.L;
import app.pocketguide.data.Prefs;
import app.pocketguide.data.Sound;
import app.pocketguide.ui.MainActivity;
import app.pocketguide.ui.Screen;
import app.pocketguide.ui.kit.Glyph;
import app.pocketguide.ui.kit.GlyphView;
import app.pocketguide.ui.kit.Ui;
import org.json.JSONArray;
import org.json.JSONObject;

/** The chapters of the walkthrough with the eight badges on top. Remembers how far you are. */
public final class GuideScreen extends Screen {
    static final int[] BADGE_COLORS = {0xFF9AA0A8, 0xFF4FA8E8, 0xFFF2A93B, 0xFF6BD16B, 0xFFE878C8, 0xFFE8C84F, 0xFFE8603C, 0xFF6BC28E,
        0xFFB8C4D0, 0xFFE8503C, 0xFFF0A8C8, 0xFF9A7AD0, 0xFFC08A50, 0xFF9AB4C8, 0xFF7AD0F0, 0xFF5A7AB8};
    private final String game;
    private android.view.ViewGroup list, badgeRow;

    public GuideScreen(String game) { this.game = game; }

    @Override protected String title() { return L.t("Lösung ", "Guide ") + Data.get().game(game).optString("short"); }

    @Override protected String music() { return Data.gen2(game) ? "C:Music_Route30" : "Music_Routes3"; }

    @Override protected String game() { return game; }

    @Override protected Section section() { return Section.GUIDE; }

    @Override protected void shown() { if (list != null) paint(); }

    @Override protected View create() {
        int color = Data.get().gameColor(game);
        Page p = new Page(a, color);
        LinearLayout col = p.col;
        col.addView(Ui.label(a, L.t("KOMPLETTLÖSUNG", "WALKTHROUGH"), 9, Ui.HI));
        col.addView(Ui.heading(a, Data.gen2(game) ? L.t("Von Neuborkia bis zum Silberberg", "From New Bark Town to Mt. Silver")
            : L.t("Von Alabastia bis zum Champ", "From Pallet Town to Champion"), 22), Ui.margins(Ui.lp(Ui.WRAP, Ui.WRAP), 0, dp(8), 0, dp(14)));
        LinearLayout badges = Ui.col(a);
        badges.setBackground(Ui.panel(a, color));
        badges.setPadding(dp(14), dp(12), dp(14), dp(14));
        badges.addView(Ui.label(a, L.t("ORDEN", "BADGES"), 7, Ui.DIM));
        badgeRow = Ui.col(a);
        badges.addView(badgeRow, Ui.margins(Ui.lp(Ui.MATCH, Ui.WRAP), 0, dp(10), 0, 0));
        col.addView(badges, Ui.margins(Ui.lp(Ui.MATCH, Ui.WRAP), 0, 0, 0, dp(12)));
        list = new Page.Tiles(a, dp(320), dp(8), 1);   // one column, two side by side in landscape
        col.addView(list);
        JSONArray g = Data.get().guide();
        for (int i = 0; i < g.length(); i++) {
            JSONObject ch = g.optJSONObject(i);
            if (ch.optString("games").contains(Data.side(game))) list.addView(row(i, ch));
        }
        paint();
        Ui.stagger(list, 100, 30);
        return p.scroll;
    }

    /**
     * The emblem of the badge won in chapter idx: 1 to 8 for Kanto's gyms, 9 to 16 for Johto's. Gold/Silver/Crystal
     * chapters name their gym ("gym": Johto 1 to 8, Kanto 9 to 16); the Kanto games count badges along the walkthrough.
     */
    static int badgeNo(int idx) {
        JSONArray g = Data.get().guide();
        JSONObject ch = g.optJSONObject(idx);
        if (ch != null && ch.optInt("gym") > 0) { int gym = ch.optInt("gym"); return gym <= 8 ? gym + 8 : gym - 8; }
        int n = 0;
        for (int i = 0; i <= idx && i < g.length(); i++) if (!g.optJSONObject(i).optString("badge").isEmpty()) n++;
        return Math.max(1, n);
    }

    /** Badge n of the region as its own emblem, filled when earned, a faint outline while still to win. */
    static View badge(MainActivity a, int n, boolean have) {
        app.pocketguide.ui.kit.BadgeView v = new app.pocketguide.ui.kit.BadgeView(a, n, BADGE_COLORS[(n - 1) % 16], have);
        v.setContentDescription(String.valueOf(n));
        return v;
    }

    private void paint() {
        int done = Prefs.chapter(a, game);
        JSONArray g = Data.get().guide();
        badgeRow.removeAllViews();
        // Gold/Silver/Crystal: Johto's eight in the first row, Kanto's in a second one
        LinearLayout row = Ui.row(a), row2 = null;
        badgeRow.addView(row, Ui.lp(Ui.MATCH, Ui.WRAP));
        for (int i = 0; i < g.length(); i++) {
            JSONObject ch = g.optJSONObject(i);
            if (ch.optString("badge").isEmpty() || !ch.optString("games").contains(Data.side(game))) continue;
            LinearLayout r = row;
            if (ch.optInt("gym") > 8) {
                if (row2 == null) { row2 = Ui.row(a); badgeRow.addView(row2, Ui.margins(Ui.lp(Ui.MATCH, Ui.WRAP), 0, dp(10), 0, 0)); }
                r = row2;
            }
            r.addView(badge(a, badgeNo(i), i <= done), Ui.margins(Ui.lp(0, dp(32), 1), dp(3), 0, dp(3), 0));
        }
        for (int i = 0; i < list.getChildCount(); i++) {
            View r = list.getChildAt(i);
            int idx = (Integer) r.getTag();
            TextView num = (TextView) r.findViewWithTag("num");
            boolean isDone = idx <= done, next = idx == done + 1;
            GradientDrawable bg = isDone ? Ui.round(Ui.GREEN, dp(8)) : next ? Ui.round(Ui.GOLD, dp(8)) : Ui.outline(0, 0x33000000, dp(1.5f), dp(8));
            if (isDone || next) bg.setStroke(dp(2), 0x66000000);
            num.setBackground(bg);
            num.setTextColor(isDone || next ? Ui.INK : Ui.DIM);
            num.setText(isDone ? "✓" : String.valueOf(idx + 1));
            r.setBackground(next ? Ui.panel(a, Ui.GOLD) : Ui.panel(a));
        }
    }

    private View row(final int idx, JSONObject ch) {
        LinearLayout r = Ui.row(a);
        r.setTag(idx);
        r.setPadding(dp(10), dp(10), dp(12), dp(10));
        TextView num = Ui.label(a, String.valueOf(idx + 1), 8, Ui.DIM);
        num.setTag("num");
        num.setGravity(Gravity.CENTER);
        r.addView(num, Ui.margins(Ui.lp(dp(38), dp(38)), 0, 0, dp(12), 0));
        LinearLayout c = Ui.col(a);
        c.addView(Ui.text(a, ch.optString("title"), 15, Ui.TEXT, Ui.BLACK));
        StringBuilder sub = new StringBuilder();
        JSONArray maps = ch.optJSONArray("maps");
        for (int i = 0; i < Math.min(3, maps.length()); i++) {
            String n = Data.get().mapName(maps.optString(i)).split(" · ")[0];
            if (sub.indexOf(n) >= 0) continue;
            if (sub.length() > 0) sub.append(", ");
            sub.append(n);
        }
        TextView s = Ui.text(a, sub, 12, Ui.FAINT, Ui.MEDIUM);
        s.setSingleLine(true);
        s.setEllipsize(android.text.TextUtils.TruncateAt.END);
        c.addView(s, Ui.margins(Ui.lp(Ui.MATCH, Ui.WRAP), 0, dp(4), 0, 0));
        r.addView(c, Ui.lp(0, Ui.WRAP, 1));
        if (!ch.optString("badge").isEmpty()) r.addView(badge(a, badgeNo(idx), true), Ui.margins(Ui.lp(dp(26), dp(26)), dp(8), 0, 0, 0));
        r.addView(new GlyphView(a, Glyph.NEXT, Ui.FAINT), Ui.margins(Ui.lp(dp(18), dp(18)), dp(6), 0, 0, 0));
        r.setLayoutParams(Ui.margins(Ui.lp(Ui.MATCH, Ui.WRAP), 0, 0, 0, dp(8)));
        r.setClickable(true);
        r.setFocusable(true);
        r.setForeground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x22000000), null, Ui.round(0xFFFFFFFF, dp(14))));
        r.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Sound.get().sfx("SFX_Press_AB_1");
                a.push(new ChapterScreen(game, idx), MainActivity.Anim.SLIDE);
            }
        });
        return r;
    }
}
