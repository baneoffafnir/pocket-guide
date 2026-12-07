package app.pocketguide.ui.screens;

import android.view.View;
import app.pocketguide.data.Data;
import app.pocketguide.data.L;
import app.pocketguide.ui.Screen;
import app.pocketguide.ui.kit.Ui;

/** A section of a game that is still being built (Gold/Silver/Crystal walkthrough and map): says so, nothing more. */
public final class SoonScreen extends Screen {
    private final String game;
    private final Section section;

    public SoonScreen(String game, Section section) { this.game = game; this.section = section; }

    @Override protected String title() { return section == Section.MAP ? L.t("Karte", "Map") : L.t("Lösung", "Walkthrough"); }

    @Override protected String game() { return game; }

    @Override protected Section section() { return section; }

    @Override protected View create() {
        Page p = new Page(a, Data.get().gameColor(game));
        p.col.addView(Ui.label(a, L.t("BALD VERFÜGBAR", "COMING SOON"), 9, Ui.HI));
        p.col.addView(Ui.heading(a, section == Section.MAP ? L.t("Johto und Kanto als Karte", "Johto and Kanto as a map")
            : L.t("Die Komplettlösung", "The walkthrough"), 24), Ui.margins(Ui.lp(Ui.WRAP, Ui.WRAP), 0, dp(10), 0, dp(8)));
        p.col.addView(Ui.body(a, section == Section.MAP
            ? L.t("Die Regionskarte von Gold, Silber und Kristall entsteht gerade. Bis dahin zeigt der Pokédex bei jedem Pokémon, wo es lebt.",
                "The region map of Gold, Silver and Crystal is being built. Until then the Pokédex shows where each Pokémon lives.")
            : L.t("Die Lösung von Neuborkia bis zum Silberberg entsteht gerade. Pokédex, Items und Kampf-Helfer sind schon da.",
                "The walkthrough from New Bark Town to Mt. Silver is being written. Pokédex, items and battle helper are ready.")));
        Ui.stagger(p.col, 60, 60);
        return p.scroll;
    }
}
