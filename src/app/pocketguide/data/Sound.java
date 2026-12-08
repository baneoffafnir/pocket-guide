package app.pocketguide.data;

import android.content.Context;
import android.content.SharedPreferences;
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioTrack;
import app.pocketguide.core.audio.GbAsm;
import app.pocketguide.core.audio.GbEngine;
import app.pocketguide.core.audio.GbcEngine;
import app.pocketguide.core.audio.Mp2k;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Music, sound effects and cries, played by the original Red/Blue sound engine (see core/GbEngine) from the audio
 * sources in the pret archive. Music fades between tracks; music and effects can be switched off separately.
 * Unlike on the Game Boy, music and effects run on two engines with their own sound chips, mixed at the end: a key
 * click never takes a channel away from the music. FireRed/LeafGreen play on the Game Boy Advance driver (Mp2k)
 * from the pokefirered archive: songs named "mus_..." go there, and while a page of those games is in front
 * ({@link #gba(boolean)}) the Red/Blue labels the pages use are swapped for their FireRed counterparts.
 * Gold/Silver/Crystal play on their own engine (GbcEngine) from the pokecrystal archive: "C:..." songs, the pages'
 * Red/Blue labels swapped for Johto songs while such a page is in front ({@link #gen2(boolean)}), and their cries.
 */
public final class Sound {
    private static final Sound INSTANCE = new Sound();
    private final Object lock = new Object();
    private Context app;
    /** Set by the activity: sound only plays while the app is in front. */
    public static volatile boolean visible;
    private SharedPreferences prefs;
    private GbEngine engine, yellow, effects;   // music of Red/Blue, music of Yellow ("Y:" labels), sound effects and cries
    private GbEngine current;   // the music engine that plays right now
    private Mp2k.Bank bank;   // FireRed/LeafGreen: instruments and samples
    private Mp2k gbaMusic, gbaFx;
    private boolean musicGba;   // the music that plays now is on gbaMusic
    private volatile boolean style;   // a FireRed/LeafGreen page is in front
    private GbcEngine gbc, gbcFx;   // Gold/Silver/Crystal: music ("C:" labels) and cries
    private boolean musicGbc;   // the music that plays now is on gbc
    private volatile boolean style2;   // a Gold/Silver/Crystal page is in front
    private final java.util.Map<String, byte[]> cries = new java.util.HashMap<String, byte[]>();
    private AudioTrack track;
    private Thread thread;
    private volatile boolean running;
    private String wanted, playing;   // music label asked for / actually playing
    private float gain = 1f;
    private final List<Runnable> queue = new ArrayList<Runnable>();

    public static Sound get() { return INSTANCE; }

    public void init(Context c) {
        app = c.getApplicationContext();
        prefs = Prefs.of(app);
    }

    public boolean musicOn() { return prefs != null && prefs.getBoolean("music", true); }

    public boolean sfxOn() { return prefs != null && prefs.getBoolean("sfx", true); }

    public boolean criesOn() { return prefs != null && prefs.getBoolean("cries", true); }

    public float musicVolume() { return prefs == null ? 0.7f : prefs.getFloat("musicVol", 0.7f); }

    public float sfxVolume() { return prefs == null ? 0.9f : prefs.getFloat("sfxVol", 0.9f); }

    public void set(String key, boolean v) { prefs.edit().putBoolean(key, v).apply(); applyGains(); if ("music".equals(key) && v) { String w = wanted; wanted = null; music(w); } }

    public void setVolume(String key, float v) { prefs.edit().putFloat(key, v).apply(); applyGains(); }

    private void applyGains() {
        GbEngine e = engine, f = effects, y = yellow;
        if (e == null || f == null) return;
        e.apu.musicGain = musicOn() ? musicVolume() * gain * duck : 0f;
        if (y != null) y.apu.musicGain = e.apu.musicGain;
        f.apu.sfxGain = sfxOn() ? sfxVolume() : 0f;
        if (gbaMusic != null) gbaMusic.gain = e.apu.musicGain * 1.5f;   // the overworld songs are mixed quieter than Red/Blue's
        if (gbaFx != null) gbaFx.gain = f.apu.sfxGain * 1.3f;
        GbcEngine g = gbc, gf = gbcFx;
        if (g != null) g.apu.musicGain = e.apu.musicGain;
        if (gf != null) gf.apu.sfxGain = f.apu.sfxGain;
    }

    /** (Re)builds the engine from the downloaded audio sources. Off the main thread. */
    public void load() {
        try {
            GbAsm asm = assemble("rb", "RED");
            if (asm == null) return;
            GbAsm ya = null;
            try { ya = assemble("y", "YELLOW"); } catch (Exception ex) { android.util.Log.w("dex", "Gelb-Musik nicht geladen", ex); }
            int rate = AudioTrack.getNativeOutputSampleRate(AudioManager.STREAM_MUSIC);
            GbEngine e = new GbEngine(asm, rate), f = new GbEngine(asm, rate), y = ya == null ? null : new GbEngine(ya, rate);
            f.effectsOnly = true;
            Mp2k.Bank b = null;
            try { b = gbaBank(); } catch (Exception ex) { android.util.Log.w("dex", "GBA-Audio nicht geladen", ex); }
            GbAsm ca = null;
            try { ca = assembleGbc(); } catch (Exception ex) { android.util.Log.w("dex", "Gen-2-Audio nicht geladen", ex); }
            synchronized (lock) {
                engine = e;
                yellow = y;
                effects = f;
                current = e;
                playing = null;
                bank = b;
                gbaMusic = b == null ? null : new Mp2k(b, rate);
                gbaFx = b == null ? null : new Mp2k(b, rate);
                musicGba = false;
                gbc = ca == null ? null : new GbcEngine(ca, rate);
                gbcFx = ca == null ? null : new GbcEngine(ca, rate);
                musicGbc = false;
            }
            applyGains();
            start();
        } catch (Exception ex) {
            android.util.Log.w("dex", "Audio nicht geladen", ex);
        }
    }

    /** Assembles the audio of one pret archive ("rb" or "y"); null if it is not downloaded. */
    private GbAsm assemble(String side, String game) throws java.io.IOException {
        File dir = new File(Pret.dir(app, side), "audio");
        if (!dir.isDirectory()) return null;
        GbAsm asm = new GbAsm(game);
        List<File> files = new ArrayList<File>();
        collect(dir, files);
        java.util.Collections.sort(files);
        for (File f : files) {
            String rel = f.getPath().substring(dir.getPath().length() + 1);
            if (rel.startsWith("music/") || rel.startsWith("sfx/") || rel.startsWith("headers/") || rel.equals("wave_samples.asm"))
                asm.add("audio/" + rel, new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8));
        }
        asm.link();
        return asm;
    }

    /** Gold/Silver/Crystal: songs, cries, drum kits, note frequencies and wave shapes of the pokecrystal archive. */
    private GbAsm assembleGbc() throws java.io.IOException {
        if (!Pret.ready(app, "c")) return null;
        File dir = new File(Pret.dir(app, "c"), "audio");
        GbAsm asm = new GbAsm("CRYSTAL", true);
        List<File> files = new ArrayList<File>();
        collect(dir, files);
        java.util.Collections.sort(files);
        for (File f : files) {
            String rel = f.getPath().substring(dir.getPath().length() + 1);
            if (rel.startsWith("music/") || rel.equals("cries.asm") || rel.equals("drumkits.asm") || rel.equals("notes.asm") || rel.equals("wave_samples.asm"))
                asm.add("audio/" + rel, new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8));
        }
        asm.link();
        return asm;
    }

    /** A Gold/Silver/Crystal page is in front (or not): Johto songs and the Gen 2 cries. */
    public void gen2(boolean on) { style2 = on && gbc != null; }

    /** Can the Gold/Silver/Crystal songs ("C:" labels) play? */
    public boolean gen2Ready() { return gbc != null; }

    /** Red/Blue music labels the pages use, as Gold/Silver/Crystal songs. */
    private static String gbcMusic(String label) {
        if (label == null || label.startsWith("C:")) return label;
        switch (label) {
            case "Music_PalletTown": return "C:Music_NewBarkTown";
            case "Music_Routes1": return "C:Music_Route29";
            case "Music_Routes3": return "C:Music_Route30";
            case "Music_Routes4": return "C:Music_Route36";
            case "Music_Dungeon2": return "C:Music_DarkCave";
            case "Music_TrainerBattle": return "C:Music_JohtoTrainerBattle";
            case "Music_OaksLab": return "C:Music_ElmsLab";
            case "Music_Pokecenter": return "C:Music_PokemonCenter";
            default: return label;
        }
    }

    /** The FireRed/LeafGreen sound bank from the pokefirered archive; its samples are read once, here. */
    private Mp2k.Bank gbaBank() throws java.io.IOException {
        final File dir = Pret.dir(app, "frlg");
        if (!Pret.ready(app, "frlg")) return null;
        Mp2k.Bank b = new Mp2k.Bank(new Mp2k.Files() {
            @Override public byte[] read(String p) throws java.io.IOException {
                File f = new File(dir, p);
                return f.exists() ? Files.readAllBytes(f.toPath()) : null;
            }
        });
        b.preload();
        return b;
    }

    /** A FireRed/LeafGreen page is in front (or not): its labels, effects and cries take over. */
    public void gba(boolean on) { style = on && gbaFx != null; }

    /** Red/Blue music labels the pages use, as their FireRed/LeafGreen songs. */
    private static String gbaMusic(String label) {
        if (label == null) return null;
        switch (label) {
            case "Music_PalletTown": return "mus_pallet";
            case "Music_Routes1": return "mus_route1";
            case "Music_Routes3": return "mus_route3";
            case "Music_Routes4": return "mus_route24";
            case "Music_Dungeon2": return "mus_viridian_forest";
            case "Music_TrainerBattle": return "mus_vs_trainer";
            case "Music_OaksLab": return "mus_oak_lab";
            case "Music_Pokecenter": return "mus_poke_center";
            default: return label;
        }
    }

    /** Red/Blue effects as their FireRed/LeafGreen counterparts (the jingles are songs there). */
    private static String gbaSfx(String label) {
        switch (label) {
            case "SFX_Press_AB_1": return "se_select";
            case "SFX_Start_Menu_1": return "se_win_open";
            case "SFX_Turn_On_PC_1": return "se_pc_on";
            case "SFX_Swap_1": return "se_dex_page";
            case "SFX_Denied_1": return "se_failure";
            case "SFX_Noise_Instrument01_1": return "se_bag_cursor";
            case "SFX_Go_Inside_1": return "se_exit";
            case "SFX_Get_Item1_1": return "mus_obtain_item";
            case "SFX_Get_Key_Item_1": return "mus_obtain_key_item";
            case "SFX_Get_Item2_1": return "mus_obtain_tmhm";
            case "SFX_Caught_Mon": return "mus_caught";
            default: return null;
        }
    }

    /** Can the FireRed/LeafGreen songs ("mus_...") play? */
    public boolean gbaReady() { return gbaMusic != null; }

    /** Can the music of Yellow ("Y:" labels) play? */
    public boolean yellowReady() { return yellow != null; }

    private static void collect(File d, List<File> out) {
        File[] fs = d.listFiles();
        if (fs == null) return;
        for (File f : fs) if (f.isDirectory()) collect(f, out); else if (f.getName().endsWith(".asm")) out.add(f);
    }

    public boolean ready() { return engine != null && effects != null; }

    /** Switches the music with a short fade. Null fades out. "mus_..." labels are FireRed/LeafGreen songs. */
    public void music(String label) {
        if (style) label = gbaMusic(label);
        else if (style2) label = gbcMusic(label);
        if (label != null && label.equals(wanted)) return;
        wanted = label;
    }

    public String currentMusic() { return wanted; }

    /** Until when (uptime ms) the music holds at least; while it holds, it also waits for the effect to end. */
    private volatile long holdUntil;
    private volatile boolean holding;
    /** The music's level while it makes room for a cry or a jingle: 1 normal, 0 silent and paused. */
    private float duck = 1f;

    /**
     * Pauses the music for the cry or jingle that is about to play (a Pokédex or item entry opens): it fades out
     * quickly, stops where it is, and picks up from the same spot once the effect has ended.
     */
    public void holdMusic() {
        if (!sfxOn()) return;
        holdUntil = android.os.SystemClock.uptimeMillis() + 250;   // the effect starts within the next chunks
        holding = true;
    }

    public void sfx(final String label) {
        if (!sfxOn() || effects == null) return;
        final String g = style ? gbaSfx(label) : null;
        if (g != null) { post(new Runnable() { @Override public void run() { gbaFx.play(g); } }); return; }
        post(new Runnable() { @Override public void run() { effects.playSfx(label); } });
    }

    public void cry(int no) { cry(Data.get().mon(no)); }

    /** A Pokémon's cry as its pack has it (the all-games Pokédex picks the pack). */
    public void cry(JSONObject m) {
        if (!sfxOn() || !criesOn() || effects == null) return;
        if (m == null) return;
        Object cr = m.opt("cry");
        if (cr instanceof String) {   // FireRed/LeafGreen: the cry's sample in the pret archive
            final byte[] w = cryWav((String) cr);
            if (w != null && gbaFx != null) post(new Runnable() { @Override public void run() { gbaFx.cry(w); } });
            return;
        }
        final JSONArray c = m.optJSONArray("cry");
        if (c == null) return;
        if (c.opt(0) instanceof String) {   // Gold/Silver/Crystal: the cry's header, pitch and length
            final GbcEngine g = gbcFx;
            if (g != null) post(new Runnable() { @Override public void run() { g.playCry(c.optString(0), c.optInt(1), c.optInt(2)); } });
            return;
        }
        post(new Runnable() { @Override public void run() { effects.playCry(c.optInt(0), c.optInt(1), c.optInt(2)); } });
    }

    private byte[] cryWav(String path) {
        synchronized (cries) {
            byte[] w = cries.get(path);
            if (w == null) {
                try { w = Files.readAllBytes(Pret.file(app, "frlg", path).toPath()); } catch (java.io.IOException e) { return null; }
                if (cries.size() > 40) cries.clear();
                cries.put(path, w);
            }
            return w;
        }
    }

    private void post(Runnable r) { synchronized (queue) { queue.add(r); } }

    public void start() {
        if (engine == null || running || !visible) return;
        running = true;
        thread = new Thread(new Runnable() { @Override public void run() { loop(); } }, "dex-audio");
        thread.setPriority(Thread.MAX_PRIORITY);
        thread.start();
    }

    public void stop() {
        running = false;
        Thread t = thread;
        if (t != null) try { t.join(500); } catch (InterruptedException ignored) {}
        thread = null;
    }

    private void loop() {
        GbEngine e = engine;
        int rate = e.apu == null ? 48000 : AudioTrack.getNativeOutputSampleRate(AudioManager.STREAM_MUSIC);
        int frames = rate / 100;   // 10 ms per chunk
        int min = AudioTrack.getMinBufferSize(rate, AudioFormat.CHANNEL_OUT_STEREO, AudioFormat.ENCODING_PCM_16BIT);
        AudioTrack t = new AudioTrack.Builder()
            .setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
            .setAudioFormat(new AudioFormat.Builder().setSampleRate(rate).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_STEREO).build())
            .setBufferSizeInBytes(Math.max(min, frames * 4 * 4))
            .setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
            .build();
        track = t;
        short[] buf = new short[frames * 2], fx = new short[frames * 2], gfx = new short[frames * 2], gcx = new short[frames * 2];
        t.play();
        while (running) {
            Runnable[] cmds;
            synchronized (queue) { cmds = queue.toArray(new Runnable[0]); queue.clear(); }
            synchronized (lock) {
                e = engine;
                GbEngine f = effects;
                for (Runnable r : cmds) r.run();
                String w = musicOn() ? wanted : null;
                boolean same = w == null ? playing == null : w.equals(playing);
                if (!same) {
                    gain -= 0.06f;   // ~170 ms fade out
                    if (gain <= 0 || playing == null) {
                        gain = 0;
                        boolean y = w != null && w.startsWith("Y:") && yellow != null;
                        current.playMusic(null);
                        if (gbaMusic != null) gbaMusic.play(null);
                        if (gbc != null) gbc.playMusic(null);
                        musicGbc = w != null && w.startsWith("C:") && gbc != null;
                        musicGba = w != null && w.startsWith("mus_") && gbaMusic != null;
                        if (musicGba) gbaMusic.play(w);
                        else if (musicGbc) gbc.playMusic(w.substring(2));
                        else {
                            current = y ? yellow : e;
                            current.playMusic(y ? w.substring(2) : w);
                        }
                        playing = w;
                    }
                } else if (gain < 1) {
                    gain = Math.min(1, gain + 0.04f);
                }
                long now = android.os.SystemClock.uptimeMillis();
                if (holding && (f.sfxPlaying() || gbaFx != null && gbaFx.busy() || gbcFx != null && gbcFx.sfxPlaying())) holdUntil = Math.max(holdUntil, now + 120);   // a short breath after it
                boolean held = holding && now < holdUntil;
                if (!held) holding = false;
                duck = held ? Math.max(0f, duck - 0.34f) : Math.min(1f, duck + 0.05f);   // ~30 ms out, ~200 ms back in
                applyGains();
                if (held && duck == 0f) java.util.Arrays.fill(buf, (short) 0);   // paused: the song keeps its place
                else if (musicGba) gbaMusic.render(buf, frames);
                else if (musicGbc) gbc.render(buf, frames);
                else current.render(buf, frames);
                f.render(fx, frames);
                if (gbaFx != null && gbaFx.busy()) gbaFx.render(gfx, frames);
                else java.util.Arrays.fill(gfx, (short) 0);
                if (gbcFx != null && gbcFx.sfxPlaying()) {   // a Gold/Silver/Crystal cry, on top of the other effects
                    gbcFx.render(gcx, frames);
                    for (int i = 0; i < gfx.length; i++) gfx[i] = (short) Math.max(-32767, Math.min(32767, gfx[i] + gcx[i]));
                }
            }
            for (int i = 0; i < buf.length; i++) buf[i] = (short) Math.max(-32767, Math.min(32767, buf[i] + fx[i] + gfx[i]));
            t.write(buf, 0, buf.length);
        }
        t.stop();
        t.release();
        track = null;
    }
}
