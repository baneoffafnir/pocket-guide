package app.pocketguide.ui.screens;

import android.content.res.ColorStateList;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import app.pocketguide.data.Data;
import app.pocketguide.data.L;
import app.pocketguide.data.Pret;
import app.pocketguide.data.Sound;
import app.pocketguide.data.Sprites;
import app.pocketguide.ui.MainActivity;
import app.pocketguide.ui.Screen;
import app.pocketguide.ui.kit.Flow;
import app.pocketguide.ui.kit.Glyph;
import app.pocketguide.ui.kit.Key;
import app.pocketguide.ui.kit.Ui;

/** Language, sound, a jukebox with the original music, game data, updates and sources. */
public final class SettingsScreen extends Screen {
    private static final String[][] SONGS = {
        {"Music_TitleScreen", "Titelbild", "Title screen"}, {"Music_PalletTown", "Alabastia", "Pallet Town"}, {"Music_OaksLab", "Eichs Labor", "Oak's Lab"},
        {"Music_Routes1", "Route 1", "Route 1"}, {"Music_Routes3", "Route 3", "Route 3"}, {"Music_Cities1", "Vertania City", "Viridian City"},
        {"Music_Cities2", "Azuria City", "Cerulean City"}, {"Music_Vermilion", "Orania City", "Vermilion City"}, {"Music_Lavender", "Lavandia", "Lavender Town"},
        {"Music_Celadon", "Prismania City", "Celadon City"}, {"Music_Cinnabar", "Zinnoberinsel", "Cinnabar Island"}, {"Music_Pokecenter", "Pokémon-Center", "Pokémon Center"},
        {"Music_Gym", "Arena", "Gym"}, {"Music_SSAnne", "M.S. Anne", "S.S. Anne"}, {"Music_PokemonTower", "Pokémon-Turm", "Pokémon Tower"},
        {"Music_SilphCo", "Silph Co.", "Silph Co."}, {"Music_SafariZone", "Safari-Zone", "Safari Zone"}, {"Music_BikeRiding", "Fahrrad", "Bicycle"},
        {"Music_Surfing", "Surfen", "Surfing"}, {"Music_Dungeon2", "Höhle", "Cave"}, {"Music_GameCorner", "Spielhalle", "Game Corner"},
        {"Music_WildBattle", "Kampf: Wild", "Wild battle"}, {"Music_TrainerBattle", "Kampf: Trainer", "Trainer battle"},
        {"Music_GymLeaderBattle", "Kampf: Arenaleiter", "Gym Leader battle"}, {"Music_FinalBattle", "Kampf: Champ", "Champion battle"},
        {"Music_IndigoPlateau", "Indigo Plateau", "Indigo Plateau"}, {"Music_HallOfFame", "Ruhmeshalle", "Hall of Fame"}, {"Music_Credits", "Abspann", "Credits"},
        {"Music_MeetRival", "Der Rivale", "The rival"}, {"Music_JigglypuffSong", "Pummeluffs Lied", "Jigglypuff's song"}};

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
        snd.addView(toggle(L.t("Musik", "Music"), L.t("Die Original-Musik aus Rot und Blau", "The original music of Red and Blue"), s.musicOn(), "music"));
        snd.addView(slider(s.musicVolume(), "musicVol"));
        snd.addView(toggle(L.t("Soundeffekte", "Sound effects"), L.t("Klicks, Menü- und Erfolgsgeräusche", "Clicks, menu and success sounds"), s.sfxOn(), "sfx"));
        snd.addView(slider(s.sfxVolume(), "sfxVol"));
        snd.addView(toggle(L.t("Pokémon-Rufe", "Pokémon cries"), L.t("Der Ruf beim Öffnen eines Pokédex-Eintrags", "The cry when opening a Pokédex entry"), s.criesOn(), "cries"));
        col.addView(snd);

        LinearLayout box = card(L.t("Musikbox", "Jukebox"));
        box.addView(Ui.body(a, L.t("Alle Stücke laufen live über die nachgebaute Sound-Engine des Game Boy.",
            "Every track plays live through the recreated Game Boy sound engine.")), Ui.margins(Ui.lp(Ui.WRAP, Ui.WRAP), 0, 0, 0, dp(10)));
        Flow fl = new Flow(a, dp(6));
        for (final String[] song : SONGS) {
            final String name = L.t(song[1], song[2]);
            Key k = Key.text(a, "♪ " + name, Ui.KEY, new Runnable() {
                @Override public void run() {
                    playing = song[0];
                    Sound.get().music(song[0]);
                    a.toast(L.t("Jetzt läuft: ", "Now playing: ") + name);
                }
            });
            k.setPadding(dp(11), dp(6), dp(11), dp(11));
            ((TextView) k.getChildAt(0)).setTextSize(12);
            fl.addView(k);
        }
        box.addView(fl);
        col.addView(box);

        LinearLayout data = card(L.t("Spieldaten", "Game data"));
        content = Ui.body(a, "");
        data.addView(content);
        refresh();
        data.addView(Key.glyph(a, Glyph.BALL, L.t("Alle Pokémon-Bilder offline laden", "Download all Pokémon pictures"), Ui.KEY, false, new Runnable() {
            @Override public void run() {
                a.toast(L.t("Bilder werden im Hintergrund geladen …", "Downloading pictures in the background …"));
                Sprites.prefetchAll(Data.get().count(), new Runnable() { @Override public void run() { refresh(); a.toast(L.t("Alle Bilder sind offline verfügbar", "All pictures are available offline")); } });
            }
        }), Ui.margins(Ui.lp(Ui.MATCH, dp(52)), 0, dp(12), 0, 0));
        data.addView(Key.glyph(a, Glyph.MUSIC, L.t("Musik und Karten neu laden", "Reload music and maps"), Ui.KEY, false, new Runnable() {
            @Override public void run() {
                Pret.deleteTree(Pret.dir(a, "rb"));
                Pret.deleteTree(Pret.dir(a, "y"));
                Pret.deleteTree(new java.io.File(a.getCacheDir(), "maps"));
                a.push(new SetupScreen(), MainActivity.Anim.FADE);
            }
        }), Ui.margins(Ui.lp(Ui.MATCH, dp(52)), 0, dp(8), 0, 0));
        col.addView(data);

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
            "Spieldaten, Musik, Karten und Original-Sprites: die Disassemblies pret/pokered und pret/pokeyellow. Deutsche und englische Texte, "
            + "animierte Sprites, 3D-Bilder und Artworks: PokeAPI. Cover der Editionen: libretro-thumbnails. Regionskarte: pret/pokefirered. Bilder und Klänge der Spiele werden nicht mit der App verteilt, sondern beim ersten Start von GitHub geladen. "
            + "Pixelschrift: Press Start 2P (SIL Open Font License).\n\nPokémon und alle zugehörigen Namen sind Marken von Nintendo, Creatures und GAME FREAK. "
            + "PockétGuide ist ein privates Fanprojekt ohne Verbindung zu ihnen.",
            "Game data, music, maps and original sprites: the pret/pokered and pret/pokeyellow disassemblies. German and English texts, animated sprites, "
            + "3D renders and artwork: PokeAPI. Box art: libretro-thumbnails. Region map: pret/pokefirered. The games' pictures and sounds are not shipped with the app but downloaded from GitHub on first start. "
            + "Pixel font: Press Start 2P (SIL Open Font License).\n\nPokémon and all related names are trademarks of Nintendo, Creatures and GAME FREAK. "
            + "PockétGuide is a private fan project not affiliated with them.")));
        col.addView(src);
        Ui.stagger(col, 60, 40);
        return p.scroll;
    }

    private String version() {
        try { return a.getPackageManager().getPackageInfo(a.getPackageName(), 0).versionName; } catch (Exception e) { return "?"; }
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

    private void refresh() {
        boolean rb = Pret.ready(a, "rb"), y = Pret.ready(a, "y");
        content.setText(L.t("Musik, Karten, Original-Sprites: ", "Music, maps, original sprites: ") + (rb && y ? L.t("geladen", "loaded") : L.t("fehlen noch", "missing")) + "\n"
            + L.t("Animierte Pokémon offline: ", "Animated Pokémon offline: ") + Sprites.cached(Data.get().count()) + " / " + Data.get().count());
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
                Sound.get().set(pref, state[0]);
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
