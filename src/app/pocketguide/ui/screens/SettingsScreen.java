package app.pocketguide.ui.screens;

import android.content.res.ColorStateList;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import app.pocketguide.data.Data;
import app.pocketguide.data.L;
import app.pocketguide.data.Pret;
import app.pocketguide.data.Sound;
import app.pocketguide.data.Sprites;
import app.pocketguide.data.Storage;
import app.pocketguide.ui.MainActivity;
import app.pocketguide.ui.Screen;
import app.pocketguide.ui.kit.Glyph;
import app.pocketguide.ui.kit.Key;
import app.pocketguide.ui.kit.Ui;

/** Language, sound, a jukebox with the original music, game data, updates and sources. */
public final class SettingsScreen extends Screen {
    /** The jukebox by edition: label, German, English. "Y:" plays from Yellow's own sound data. */
    private static final String[][] RED_BLUE = {
        {"Music_TitleScreen", "Titelbild", "Title screen"}, {"Music_PalletTown", "Alabastia", "Pallet Town"}, {"Music_MeetProfOak", "Professor Eich", "Professor Oak"},
        {"Music_OaksLab", "Eichs Labor", "Oak's Lab"}, {"Music_MeetRival", "Der Rivale", "The rival"}, {"Music_Routes1", "Route 1", "Route 1"},
        {"Music_Cities1", "Vertania City", "Viridian City"}, {"Music_Pokecenter", "Pokémon-Center", "Pokémon Center"},
        {"Music_Routes2", "Route 2", "Route 2"}, {"Music_Dungeon2", "Vertania-Wald", "Viridian Forest"}, {"Music_Routes3", "Route 3", "Route 3"},
        {"Music_Gym", "Arena", "Gym"}, {"Music_Dungeon3", "Mondberg", "Mt. Moon"}, {"Music_Cities2", "Azuria City", "Cerulean City"},
        {"Music_Routes4", "Route 24", "Route 24"}, {"Music_Vermilion", "Orania City", "Vermilion City"}, {"Music_SSAnne", "M.S. Anne", "S.S. Anne"},
        {"Music_Dungeon1", "Felstunnel", "Rock Tunnel"}, {"Music_Lavender", "Lavandia", "Lavender Town"}, {"Music_PokemonTower", "Pokémon-Turm", "Pokémon Tower"},
        {"Music_Celadon", "Prismania City", "Celadon City"}, {"Music_GameCorner", "Spielhalle", "Game Corner"}, {"Music_BikeRiding", "Fahrrad", "Bicycle"},
        {"Music_SafariZone", "Safari-Zone", "Safari Zone"}, {"Music_SilphCo", "Silph Co.", "Silph Co."}, {"Music_Surfing", "Surfen", "Surfing"},
        {"Music_Cinnabar", "Zinnoberinsel", "Cinnabar Island"}, {"Music_CinnabarMansion", "Pokémon-Haus", "Pokémon Mansion"},
        {"Music_MuseumGuy", "Museum", "Museum"}, {"Music_JigglypuffSong", "Pummeluffs Lied", "Jigglypuff's song"},
        {"Music_MeetMaleTrainer", "Trainer in Sicht", "A trainer spots you"}, {"Music_MeetEvilTrainer", "Team Rocket in Sicht", "Team Rocket spots you"},
        {"Music_WildBattle", "Kampf: Wild", "Wild battle"}, {"Music_TrainerBattle", "Kampf: Trainer", "Trainer battle"},
        {"Music_GymLeaderBattle", "Kampf: Arenaleiter", "Gym Leader battle"}, {"Music_DefeatedTrainer", "Sieg über Trainer", "Victory over a trainer"},
        {"Music_DefeatedGymLeader", "Sieg über Arenaleiter", "Victory over a Gym Leader"}, {"Music_IndigoPlateau", "Indigo Plateau", "Indigo Plateau"},
        {"Music_FinalBattle", "Kampf: Champ", "Champion battle"}, {"Music_HallOfFame", "Ruhmeshalle", "Hall of Fame"}, {"Music_Credits", "Abspann", "Credits"}};
    private static final String[][] YELLOW = {
        {"Y:Music_YellowIntro", "Intro mit Pikachu", "Intro with Pikachu"}, {"Y:Music_MeetJessieJames", "Jessie und James", "Jessie and James"},
        {"Y:Music_SurfingPikachu", "Surfendes Pikachu", "Surfing Pikachu"}, {"Y:Music_YellowUnusedSong", "Unbenutztes Stück", "Unused track"}};

    /** FireRed and LeafGreen: songs of the Game Boy Advance driver ("mus_..."). */
    private static final String[][] FRLG = {
        {"mus_title", "Titelbild", "Title screen"}, {"mus_new_game_intro", "Prof. Eichs Begrüßung", "Professor Oak's welcome"},
        {"mus_pallet", "Alabastia", "Pallet Town"}, {"mus_oak", "Professor Eich", "Professor Oak"}, {"mus_oak_lab", "Eichs Labor", "Oak's Lab"},
        {"mus_encounter_rival", "Der Rivale", "The rival"}, {"mus_route1", "Route 1", "Route 1"}, {"mus_poke_center", "Pokémon-Center", "Pokémon Center"},
        {"mus_viridian_forest", "Vertania-Wald", "Viridian Forest"}, {"mus_pewter", "Marmoria City", "Pewter City"}, {"mus_gym", "Arena", "Gym"},
        {"mus_route3", "Route 3", "Route 3"}, {"mus_mt_moon", "Mondberg", "Mt. Moon"}, {"mus_route24", "Route 24", "Route 24"},
        {"mus_vermillion", "Orania City", "Vermilion City"}, {"mus_ss_anne", "M.S. Anne", "S.S. Anne"}, {"mus_route11", "Route 11", "Route 11"},
        {"mus_lavender", "Lavandia", "Lavender Town"}, {"mus_poke_tower", "Pokémon-Turm", "Pokémon Tower"}, {"mus_celadon", "Prismania City", "Celadon City"},
        {"mus_game_corner", "Spielhalle", "Game Corner"}, {"mus_rocket_hideout", "Rocket-Versteck", "Rocket Hideout"}, {"mus_cycling", "Fahrrad", "Bicycle"},
        {"mus_fuchsia", "Fuchsania City", "Fuchsia City"}, {"mus_silph", "Silph Co.", "Silph Co."}, {"mus_surf", "Surfen", "Surfing"},
        {"mus_cinnabar", "Zinnoberinsel", "Cinnabar Island"}, {"mus_poke_mansion", "Pokémon-Villa", "Pokémon Mansion"},
        {"mus_victory_road", "Siegesstraße", "Victory Road"}, {"mus_sevii_123", "Eiland Eins bis Drei", "One to Three Island"},
        {"mus_sevii_45", "Eiland Vier und Fünf", "Four and Five Island"}, {"mus_sevii_67", "Eiland Sechs und Sieben", "Six and Seven Island"},
        {"mus_sevii_route", "Routen der Sevii Eilande", "Sevii Islands routes"}, {"mus_sevii_cave", "Höhlen der Sevii Eilande", "Sevii Islands caves"},
        {"mus_trainer_tower", "Trainerturm", "Trainer Tower"}, {"mus_net_center", "Netzwerk-Center", "Network Center"},
        {"mus_vs_wild", "Kampf: Wild", "Wild battle"}, {"mus_vs_trainer", "Kampf: Trainer", "Trainer battle"},
        {"mus_vs_gym_leader", "Kampf: Arenaleiter", "Gym Leader battle"}, {"mus_vs_legend", "Kampf: Legendäre", "Legendary battle"},
        {"mus_vs_mewtwo", "Kampf: Mewtu", "Mewtwo battle"}, {"mus_vs_champion", "Kampf: Champ", "Champion battle"},
        {"mus_victory_trainer", "Sieg über Trainer", "Victory over a trainer"}, {"mus_victory_gym_leader", "Sieg über Arenaleiter", "Victory over a Gym Leader"},
        {"mus_hall_of_fame", "Ruhmeshalle", "Hall of Fame"}, {"mus_credits", "Abspann", "Credits"}};

    /** Gold/Silver/Crystal songs ("C:" labels: the Gen 2 engine). */
    private static final String[][] GSC = {
        {"C:Music_TitleScreen", "Titelbild", "Title screen"}, {"C:Music_NewBarkTown", "Neuborkia", "New Bark Town"},
        {"C:Music_ElmsLab", "Lindes Labor", "Elm's Lab"}, {"C:Music_Route29", "Route 29", "Route 29"},
        {"C:Music_CherrygroveCity", "Rosalia City", "Cherrygrove City"}, {"C:Music_Route30", "Route 30", "Route 30"},
        {"C:Music_VioletCity", "Viola City", "Violet City"}, {"C:Music_SproutTower", "Knofensa-Turm", "Sprout Tower"},
        {"C:Music_UnionCave", "Einheitstunnel", "Union Cave"}, {"C:Music_AzaleaTown", "Azalea City", "Azalea Town"},
        {"C:Music_GoldenrodCity", "Dukatia City", "Goldenrod City"}, {"C:Music_NationalPark", "Nationalpark", "National Park"},
        {"C:Music_BugCatchingContest", "Käferturnier", "Bug-Catching Contest"}, {"C:Music_EcruteakCity", "Teak City", "Ecruteak City"},
        {"C:Music_BurnedTower", "Turmruine", "Burned Tower"}, {"C:Music_DancingHall", "Tanztheater", "Dance Theater"},
        {"C:Music_Lighthouse", "Leuchtturm", "Lighthouse"}, {"C:Music_LakeOfRage", "See des Zorns", "Lake of Rage"},
        {"C:Music_TinTower", "Glockenturm", "Tin Tower"}, {"C:Music_DarkCave", "Dunkelhöhle", "Dark Cave"},
        {"C:Music_DragonsDen", "Drachenhöhle", "Dragon's Den"}, {"C:Music_Route36", "Route 36", "Route 36"},
        {"C:Music_Route37", "Route 37", "Route 37"}, {"C:Music_SSAqua", "M.S. Aqua", "S.S. Aqua"},
        {"C:Music_PokemonCenter", "Pokémon-Center", "Pokémon Center"}, {"C:Music_Gym", "Arena", "Gym"},
        {"C:Music_Bicycle", "Fahrrad", "Bicycle"}, {"C:Music_Surf", "Surfen", "Surfing"},
        {"C:Music_IndigoPlateau", "Indigo-Plateau", "Indigo Plateau"}, {"C:Music_Route26", "Route 26", "Route 26"},
        {"C:Music_VermilionCity", "Orania City", "Vermilion City"}, {"C:Music_CeladonCity", "Prismania City", "Celadon City"},
        {"C:Music_JohtoWildBattle", "Kampf: Wild", "Wild battle"}, {"C:Music_JohtoWildBattleNight", "Kampf: Wild bei Nacht", "Wild battle at night"},
        {"C:Music_JohtoTrainerBattle", "Kampf: Trainer", "Trainer battle"}, {"C:Music_JohtoGymBattle", "Kampf: Arenaleiter", "Gym Leader battle"},
        {"C:Music_RivalBattle", "Kampf: Rivale", "Rival battle"}, {"C:Music_RocketBattle", "Kampf: Team Rocket", "Team Rocket battle"},
        {"C:Music_SuicuneBattle", "Kampf: Suicune", "Suicune battle"}, {"C:Music_ChampionBattle", "Kampf: Champ", "Champion battle"},
        {"C:Music_TrainerVictory", "Sieg über Trainer", "Victory over a trainer"}, {"C:Music_Evolution", "Entwicklung", "Evolution"},
        {"C:Music_HallOfFame", "Ruhmeshalle", "Hall of Fame"}, {"C:Music_Credits", "Abspann", "Credits"}};

    private TextView content;
    private String playing;

    @Override protected String title() { return L.t("Einstellungen", "Settings"); }

    @Override protected String music() { return playing != null ? playing : "Music_Pokecenter"; }

    @Override protected View create() {
        Page p = new Page(a, Ui.BLUE);
        LinearLayout col = p.col;
        final Sound s = Sound.get();

        LinearLayout lang = card(L.t("Sprache", "Language"));
        LinearLayout lr = Ui.row(a);
        lr.addView(langKey("de", "Deutsch"), Ui.margins(Ui.lp(0, dp(52), 1), 0, 0, dp(5), 0));
        lr.addView(langKey("en", "English"), Ui.margins(Ui.lp(0, dp(52), 1), dp(5), 0, 0, 0));
        lang.addView(lr);
        col.addView(lang);

        LinearLayout snd = card(L.t("Ton", "Sound"));
        snd.addView(toggle(L.t("Musik", "Music"), L.t("Die Original-Musik der Spiele", "The games' original music"), s.musicOn(), "music"));
        snd.addView(slider(s.musicVolume(), "musicVol"));
        snd.addView(toggle(L.t("Soundeffekte", "Sound effects"), L.t("Klicks, Menü- und Erfolgsgeräusche", "Clicks, menu and success sounds"), s.sfxOn(), "sfx"));
        snd.addView(slider(s.sfxVolume(), "sfxVol"));
        snd.addView(toggle(L.t("Pokémon-Rufe", "Pokémon cries"), L.t("Der Ruf beim Öffnen eines Pokédex-Eintrags", "The cry when opening a Pokédex entry"), s.criesOn(), "cries"));
        col.addView(snd);

        LinearLayout disp = card(L.t("Anzeige", "Display"));
        disp.addView(toggle(L.t("Hohe Bildrate", "High frame rate"), L.t("Bis zu 120 Hz für flüssiges Scrollen und Animationen; braucht etwas mehr Akku",
            "Up to 120 Hz for smooth scrolling and animations; uses a little more battery"), app.pocketguide.data.Prefs.highFps(a), "highFps"));
        TextView hz = Ui.label(a, L.t("BILDSCHIRM: ", "DISPLAY: ") + rates(), Ui.LABEL, Ui.FAINT);
        disp.addView(hz, Ui.margins(Ui.lp(Ui.WRAP, Ui.WRAP), 0, dp(6), 0, 0));
        col.addView(disp);

        LinearLayout box = card(L.t("Musikbox", "Jukebox"));
        box.addView(Ui.body(a, L.t("Alle Stücke laufen live über die nachgebauten Sound-Engines von Game Boy und Game Boy Advance.",
            "Every track plays live through the recreated Game Boy and Game Boy Advance sound engines.")), Ui.margins(Ui.lp(Ui.WRAP, Ui.WRAP), 0, 0, 0, dp(6)));
        tracks.clear();
        edition(box, L.t("Rot und Blau", "Red and Blue"), 0xFFE3350D, RED_BLUE);
        if (Sound.get().yellowReady()) edition(box, L.t("Gelb", "Yellow"), 0xFFFFCB05, YELLOW);
        if (Sound.get().gbaReady()) edition(box, L.t("Feuerrot und Blattgrün", "FireRed and LeafGreen"), 0xFFE8541C, FRLG);
        if (Sound.get().gen2Ready()) edition(box, L.t("Gold, Silber und Kristall", "Gold, Silver and Crystal"), 0xFFC9A227, GSC);
        col.addView(box);

        col.addView(progress());

        col.addView(storage());

        LinearLayout up = card("Updates");
        up.addView(Ui.text(a, "PockétGuide " + version(), 15, Ui.TEXT, Ui.BLACK));
        up.addView(Ui.body(a, L.t("Neue Versionen erscheinen als Release auf GitHub (pocket-guide). Mit Obtainium bekommst du sie automatisch: "
            + "in Obtainium „App hinzufügen“ und die Adresse des Repos einfügen.",
            "New versions are published as GitHub releases (pocket-guide). Obtainium installs them automatically: "
            + "in Obtainium, tap \"Add App\" and paste the repository address.")), Ui.margins(Ui.lp(Ui.MATCH, Ui.WRAP), 0, dp(8), 0, 0));
        up.addView(Key.glyph(a, Glyph.DOWNLOAD, L.t("Neueste Version auf GitHub", "Latest version on GitHub"), 0xFF24292F, false, new Runnable() {
            @Override public void run() { app.pocketguide.data.Links.open(a, app.pocketguide.data.Links.LATEST_RELEASE); }
        }), Ui.margins(Ui.lp(Ui.MATCH, dp(54)), 0, dp(12), 0, 0));
        up.addView(Key.glyph(a, Glyph.GUIDE, L.t("Projekt auf GitHub", "Project on GitHub"), Ui.KEY, false, new Runnable() {
            @Override public void run() { app.pocketguide.data.Links.open(a, app.pocketguide.data.Links.REPO); }
        }), Ui.margins(Ui.lp(Ui.MATCH, dp(54)), 0, dp(8), 0, 0));
        col.addView(up);

        LinearLayout src = card(L.t("Quellen", "Sources"));
        src.addView(Ui.body(a, L.t(
            "Spieldaten, Musik, Karten (auch die Regionskarten) und Original-Sprites: die Disassemblies pret/pokered, pret/pokeyellow, pret/pokefirered, pret/pokegold und pret/pokecrystal. Deutsche und englische Texte, "
            + "animierte Sprites, 3D-Bilder und Artworks: PokeAPI. Cover der Editionen: libretro-thumbnails. Bilder und Klänge der Spiele werden nicht mit der App verteilt, sondern beim ersten Start von GitHub geladen. "
            + "Pixelschrift: Press Start 2P (SIL Open Font License).\n\nPokémon und alle zugehörigen Namen sind Marken von Nintendo, Creatures und GAME FREAK. "
            + "PockétGuide ist ein privates Fanprojekt ohne Verbindung zu ihnen.",
            "Game data, music, maps (the region maps too) and original sprites: the pret/pokered, pret/pokeyellow, pret/pokefirered, pret/pokegold and pret/pokecrystal disassemblies. German and English texts, animated sprites, "
            + "3D renders and artwork: PokeAPI. Box art: libretro-thumbnails. The games' pictures and sounds are not shipped with the app but downloaded from GitHub on first start. "
            + "Pixel font: Press Start 2P (SIL Open Font License).\n\nPokémon and all related names are trademarks of Nintendo, Creatures and GAME FREAK. "
            + "PockétGuide is a private fan project not affiliated with them.")));
        col.addView(src);
        Ui.stagger(col, 60, 40);
        return p.scroll;
    }

    private final java.util.List<Key> tracks = new java.util.ArrayList<Key>();

    /**
     * One edition of the jukebox: a key with its name that folds its tracks in and out, and the tracks as a numbered
     * list, one key per row. Editions start folded so the page stays short.
     */
    private void edition(LinearLayout into, String name, int color, String[][] songs) {
        final Key head = new Key(a, Ui.KEY);
        head.radius(12).depth(3);
        LinearLayout h = Ui.row(a);
        View bar = new View(a);
        bar.setBackground(Ui.round(color, dp(2)));
        h.addView(bar, Ui.margins(Ui.lp(dp(5), dp(22)), 0, 0, dp(10), 0));
        TextView nm = Ui.text(a, name, 16, Ui.TEXT, Ui.BLACK);
        h.addView(nm, Ui.lp(0, Ui.WRAP, 1));
        h.addView(Ui.label(a, songs.length + L.t(" STÜCKE", " TRACKS"), Ui.LABEL, Ui.FAINT), Ui.margins(Ui.lp(Ui.WRAP, Ui.WRAP), 0, 0, dp(10), 0));
        final app.pocketguide.ui.kit.GlyphView chev = new app.pocketguide.ui.kit.GlyphView(a, Glyph.NEXT, Ui.DIM);
        h.addView(chev, Ui.lp(dp(20), dp(20)));
        head.addView(h, Ui.flp(Ui.MATCH, Ui.WRAP, Gravity.CENTER_VERTICAL));
        head.setPadding(dp(14), dp(8), dp(12), dp(8) + dp(3));
        into.addView(head, Ui.margins(Ui.lp(Ui.MATCH, dp(56)), 0, dp(10), 0, 0));
        final LinearLayout list = Ui.col(a);
        list.setPadding(0, dp(8), 0, 0);
        into.addView(list, Ui.lp(Ui.MATCH, Ui.WRAP));
        list.setVisibility(View.GONE);
        head.onTap(new Runnable() { @Override public void run() { Page.fold(list, chev); } });
        into = list;
        for (int i = 0; i < songs.length; i++) {
            final String[] song = songs[i];
            final String title = L.t(song[1], song[2]);
            final Key k = new Key(a, Ui.KEY);
            k.radius(10).depth(3);
            k.setTag(song[0]);
            LinearLayout r = Ui.row(a);
            TextView no = Ui.label(a, String.format(java.util.Locale.ROOT, "%02d", i + 1), 7, Ui.FAINT);
            r.addView(no, Ui.lp(dp(30), Ui.WRAP));
            TextView t = Ui.text(a, title, 15, Ui.TEXT, Ui.BOLD);
            t.setMaxLines(1);
            t.setEllipsize(android.text.TextUtils.TruncateAt.END);
            r.addView(t, Ui.lp(0, Ui.WRAP, 1));
            app.pocketguide.ui.kit.GlyphView g = new app.pocketguide.ui.kit.GlyphView(a, Glyph.MUSIC, Ui.FAINT);
            r.addView(g, Ui.lp(dp(18), dp(18)));
            k.addView(r, Ui.flp(Ui.MATCH, Ui.WRAP, Gravity.CENTER_VERTICAL));
            k.setPadding(dp(12), dp(8), dp(12), dp(8) + dp(3));
            k.sound(null);
            k.onTap(new Runnable() {
                @Override public void run() {
                    playing = song[0];
                    Sound.get().music(song[0]);
                    paintTracks();
                    a.toast(L.t("Jetzt läuft: ", "Now playing: ") + title);
                }
            });
            tracks.add(k);
            into.addView(k, Ui.margins(Ui.lp(Ui.MATCH, dp(50)), 0, 0, 0, dp(5)));
        }
        paintTracks();
    }

    /** Folds an edition's track list in or out: the height eases, the chevron turns. */

    /** The track that plays stands out in its edition's colour. */
    private void paintTracks() {
        String now = music();   // this screen's track: the one that plays once the page is open
        for (Key k : tracks) {
            boolean on = k.getTag().equals(now);
            int c = on ? (((String) k.getTag()).startsWith("Y:") ? 0xFFFFCB05 : 0xFFE3350D) : Ui.KEY;
            k.setColor(c);
            k.selected(on);
            LinearLayout r = (LinearLayout) k.getChildAt(0);
            ((TextView) r.getChildAt(0)).setTextColor(on ? Ui.ink(c) : Ui.FAINT);
            ((TextView) r.getChildAt(1)).setTextColor(Ui.ink(c));
            ((app.pocketguide.ui.kit.GlyphView) r.getChildAt(2)).set(Glyph.MUSIC, on ? Ui.ink(c) : Ui.FAINT);
        }
    }

    /** The refresh rates this display offers, e.g. "60 / 120 HZ". */
    private String rates() {
        android.view.Display d = a.getDisplay();
        if (d == null) return "?";
        java.util.TreeSet<Integer> r = new java.util.TreeSet<Integer>();
        for (android.view.Display.Mode m : d.getSupportedModes()) r.add(Math.round(m.getRefreshRate()));
        StringBuilder sb = new StringBuilder();
        for (int v : r) sb.append(sb.length() == 0 ? "" : " / ").append(v);
        return sb + " HZ";
    }

    private String version() {
        try { return a.getPackageManager().getPackageInfo(a.getPackageName(), 0).versionName; } catch (Exception e) { return "?"; }
    }

    /**
     * What has been done in each edition (chapters, caught Pokémon, picked-up items), and a key to start an edition
     * over. The key asks once more before it forgets anything.
     */
    private View progress() {
        LinearLayout c = card(L.t("Fortschritt", "Progress"));
        org.json.JSONArray gens = Data.get().generations;
        for (int i = 0; i < gens.length(); i++) {
            org.json.JSONArray gs = gens.optJSONObject(i).optJSONArray("games");
            for (int j = 0; gs != null && j < gs.length(); j++) {
                final String id = gs.optJSONObject(j).optString("id");
                if (id.isEmpty() || Data.get().game(id) == null) continue;
                LinearLayout r = Ui.row(a);
                r.setPadding(0, dp(8), 0, dp(8));
                LinearLayout t = Ui.col(a);
                t.addView(Ui.text(a, "Pokémon " + gs.optJSONObject(j).optString(L.lang()), 16, Ui.TEXT, Ui.BLACK));
                final TextView sub = Ui.body(a, "");
                t.addView(sub, Ui.margins(Ui.lp(Ui.WRAP, Ui.WRAP), 0, dp(3), 0, 0));
                r.addView(t, Ui.lp(0, Ui.WRAP, 1));
                final Runnable paint = new Runnable() {
                    @Override public void run() {
                        int[] got = app.pocketguide.data.Progress.items(a, id, Data.get().items(id));
                        sub.setText((app.pocketguide.data.Prefs.chapter(a, id) + 1) + "/" + Data.get().guide(id).length() + L.t(" Kapitel · ", " chapters · ")
                            + app.pocketguide.data.Progress.caught(a, id) + "/" + Data.get().count(id) + L.t(" gefangen · ", " caught · ") + got[0] + "/" + got[1] + L.t(" Item-Funde", " item pickups"));
                    }
                };
                paint.run();
                r.addView(confirmKey(L.t("Neu starten", "Start over"), new Runnable() {
                    @Override public void run() {
                        app.pocketguide.data.Progress.reset(a, id);
                        paint.run();
                        a.toast(L.t("Fortschritt gelöscht", "Progress cleared"));
                    }
                }), Ui.margins(Ui.lp(Ui.WRAP, dp(44)), dp(10), 0, 0, 0));
                c.addView(r);
            }
        }
        return c;
    }

    private View langKey(final String code, String name) {
        Key k = Key.glyph(a, Glyph.LANG, name, code.equals(L.lang()) ? Ui.BLUE : Ui.KEY, false, new Runnable() {
            @Override public void run() {
                if (code.equals(L.lang())) return;
                L.set(a, code);
                a.relaunch();
            }
        });
        k.selected(code.equals(L.lang()));
        return k;
    }

    /**
     * Storage: what the app keeps on the device, part by part with its size, and a key per part to delete it (asks
     * once more). The pret archives are loaded again at once (SetupScreen); pictures and maps come back when needed.
     */
    private View storage() {
        LinearLayout c = card(L.t("Speicher", "Storage"));
        content = Ui.body(a, "");
        c.addView(content, Ui.margins(Ui.lp(Ui.MATCH, Ui.WRAP), 0, 0, 0, dp(4)));
        sizes.clear();
        part(c, Storage.Part.PRET, L.t("Musik, Karten, Original-Sprites", "Music, maps, original sprites"),
            L.t("Aus den pret-Archiven. Neu laden holt sie sofort wieder.", "From the pret archives. Reloading fetches them again at once."), L.t("Neu laden", "Reload"));
        part(c, Storage.Part.SPRITES, L.t("Pokémon-Bilder", "Pokémon pictures"),
            L.t("Werden beim Ansehen wieder geladen.", "Downloaded again when you look at them."), null);
        part(c, Storage.Part.ITEMS, L.t("Item-Bilder", "Item pictures"), L.t("Werden beim Ansehen wieder geladen.", "Downloaded again when you look at them."), null);
        part(c, Storage.Part.COVERS, L.t("Cover", "Box art"), L.t("Werden beim Ansehen wieder geladen.", "Downloaded again when you look at them."), null);
        part(c, Storage.Part.MAPS, L.t("Gezeichnete Karten", "Rendered maps"),
            L.t("Werden aus den Archiven neu gezeichnet, das dauert beim ersten Öffnen etwas.", "Drawn again from the archives, which takes a moment the first time."), null);
        c.addView(Key.glyph(a, Glyph.BALL, L.t("Alle Pokémon-Bilder offline laden", "Download all Pokémon pictures"), Ui.KEY, false, new Runnable() {
            @Override public void run() {
                a.toast(L.t("Bilder werden im Hintergrund geladen …", "Downloading pictures in the background …"));
                Sprites.prefetchAll(Data.get().allNos(), new Runnable() { @Override public void run() { refresh(); a.toast(L.t("Alle Bilder sind offline verfügbar", "All pictures are available offline")); } });
            }
        }), Ui.margins(Ui.lp(Ui.MATCH, dp(52)), 0, dp(12), 0, 0));
        refresh();
        return c;
    }

    /** Size labels of the storage parts, filled by refresh(). */
    private final java.util.Map<Storage.Part, TextView> sizes = new java.util.EnumMap<Storage.Part, TextView>(Storage.Part.class);

    /** One storage part: name, size and note on the left, the delete (or reload) key on the right. */
    private void part(LinearLayout into, final Storage.Part p, String name, String note, String keyText) {
        LinearLayout r = Ui.row(a);
        r.setPadding(0, dp(8), 0, dp(8));
        LinearLayout t = Ui.col(a);
        t.addView(Ui.text(a, name, 16, Ui.TEXT, Ui.BLACK));
        TextView size = Ui.label(a, "…", Ui.LABEL, Ui.HI);
        t.addView(size, Ui.margins(Ui.lp(Ui.WRAP, Ui.WRAP), 0, dp(4), 0, 0));
        t.addView(Ui.text(a, note, 13, Ui.DIM, Ui.REGULAR), Ui.margins(Ui.lp(Ui.WRAP, Ui.WRAP), 0, dp(3), 0, 0));
        r.addView(t, Ui.lp(0, Ui.WRAP, 1));
        sizes.put(p, size);
        r.addView(confirmKey(keyText != null ? keyText : L.t("Löschen", "Delete"), new Runnable() {
            @Override public void run() {
                if (p == Storage.Part.PRET) {
                    for (String s : Pret.SIDES) Pret.deleteTree(Pret.dir(a, s));
                    Storage.clear(a, Storage.Part.MAPS);
                    a.push(new SetupScreen(), MainActivity.Anim.FADE);
                    return;
                }
                new Thread(new Runnable() {
                    @Override public void run() {
                        Storage.clear(a, p);
                        content.post(new Runnable() { @Override public void run() { refresh(); a.toast(L.t("Gelöscht", "Deleted")); } });
                    }
                }).start();
            }
        }), Ui.margins(Ui.lp(Ui.WRAP, dp(44)), dp(10), 0, 0, 0));
        into.addView(r);
    }

    /**
     * A key that asks once more: the first tap turns it red with "Sure?", the second runs the action. Used where a
     * tap forgets something (progress, storage).
     */
    private Key confirmKey(final String text, final Runnable action) {
        final Key k = Key.text(a, text, Ui.KEY, null);
        final TextView label = (TextView) k.getChildAt(0);
        label.setTextSize(13);
        k.setPadding(dp(12), 0, dp(12), dp(4));
        final boolean[] armed = {false};
        k.onTap(new Runnable() {
            @Override public void run() {
                armed[0] = !armed[0];
                k.setColor(armed[0] ? Ui.SHELL : Ui.KEY);
                label.setText(armed[0] ? L.t("Wirklich?", "Sure?") : text);
                label.setTextColor(Ui.ink(k.color()));
                if (!armed[0]) action.run();
            }
        });
        return k;
    }

    /** Counts the storage parts on a background thread and shows the sizes and the total. */
    private void refresh() {
        final android.content.Context app = a.getApplicationContext();
        final boolean ready = Pret.allReady(a);
        final int got = Sprites.cached(Data.get().allNos()), all = Data.get().allNos().length;
        new Thread(new Runnable() {
            @Override public void run() {
                final long[] n = new long[Storage.Part.values().length];
                long sum = 0;
                for (Storage.Part p : Storage.Part.values()) sum += n[p.ordinal()] = Storage.size(app, p);
                final long total = sum;
                content.post(new Runnable() {
                    @Override public void run() {
                        content.setText(L.t("Insgesamt ", "In total ") + Storage.format(total) + L.t(" auf dem Gerät. ", " on this device. ")
                            + L.t("Musik und Karten: ", "Music and maps: ") + (ready ? L.t("geladen", "loaded") : L.t("fehlen noch", "missing")) + ". "
                            + L.t("Pokémon-Bilder offline: ", "Pokémon pictures offline: ") + got + " / " + all + ".");
                        for (Storage.Part p : Storage.Part.values()) {
                            TextView t = sizes.get(p);
                            if (t != null) t.setText(Storage.format(n[p.ordinal()]).toUpperCase(java.util.Locale.ROOT));
                        }
                    }
                });
            }
        }).start();
    }

    private LinearLayout card(String title) {
        LinearLayout c = Ui.col(a);
        c.setBackground(Ui.panel(a));
        c.setPadding(dp(14), dp(12), dp(14), dp(14));
        c.addView(Ui.label(a, title.toUpperCase(java.util.Locale.ROOT), 8, Ui.HI), Ui.margins(Ui.lp(Ui.WRAP, Ui.WRAP), 0, 0, 0, dp(12)));
        c.setLayoutParams(Ui.margins(Ui.lp(Ui.MATCH, Ui.WRAP), 0, 0, 0, dp(12)));
        return c;
    }

    /** A setting with an ON/OFF key. */
    private View toggle(String title, String sub, boolean on, final String pref) {
        LinearLayout r = Ui.row(a);
        r.setPadding(0, dp(6), 0, dp(6));
        LinearLayout c = Ui.col(a);
        c.addView(Ui.text(a, title, 16, Ui.TEXT, Ui.BLACK));
        c.addView(Ui.text(a, sub, 13, Ui.DIM, Ui.REGULAR), Ui.margins(Ui.lp(Ui.WRAP, Ui.WRAP), 0, dp(3), 0, 0));
        r.addView(c, Ui.lp(0, Ui.WRAP, 1));
        final boolean[] state = {on};
        final Key k = Key.text(a, on ? L.t("AN", "ON") : L.t("AUS", "OFF"), on ? Ui.GREEN : Ui.KEY, null);
        ((TextView) k.getChildAt(0)).setTypeface(Ui.pixel(a));
        ((TextView) k.getChildAt(0)).setTextSize(9);
        k.onTap(new Runnable() {
            @Override public void run() {
                state[0] = !state[0];
                if (pref.equals("highFps")) {
                    app.pocketguide.data.Prefs.highFps(a, state[0]);
                    a.frameRate();
                } else Sound.get().set(pref, state[0]);
                k.setColor(state[0] ? Ui.GREEN : Ui.KEY);
                TextView t = (TextView) k.getChildAt(0);
                t.setText(state[0] ? L.t("AN", "ON") : L.t("AUS", "OFF"));
                t.setTextColor(Ui.ink(k.color()));
            }
        });
        r.addView(k, Ui.lp(dp(76), dp(46)));
        return r;
    }

    private View slider(float v, final String pref) {
        SeekBar b = new SeekBar(a);
        b.setMax(100);
        b.setProgress(Math.round(v * 100));
        b.setProgressTintList(ColorStateList.valueOf(Ui.GOLD));
        b.setThumbTintList(ColorStateList.valueOf(Ui.GOLD));
        b.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar sb, int p, boolean user) { if (user) Sound.get().setVolume(pref, p / 100f); }
            @Override public void onStartTrackingTouch(SeekBar sb) {}
            @Override public void onStopTrackingTouch(SeekBar sb) { if (pref.equals("sfxVol")) Sound.get().sfx("SFX_Press_AB_1"); }
        });
        b.setLayoutParams(Ui.margins(Ui.lp(Ui.MATCH, Ui.WRAP), 0, 0, 0, dp(8)));
        return b;
    }

}
