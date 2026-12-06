import app.pocketguide.core.audio.GbAsm;
import app.pocketguide.core.audio.GbEngine;
import app.pocketguide.core.io.TarGz;
import java.io.DataOutputStream;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.TreeMap;

/** Assembles all music and sound effects from a pret archive and renders a few to WAV files for listening. */
public final class AudioCheck {
    public static void main(String[] a) throws Exception {
        final TreeMap<String, String> files = new TreeMap<String, String>();
        try (FileInputStream in = new FileInputStream(a[0])) {
            TarGz.read(in, new TarGz.Visitor() {
                public boolean want(String p) { return p.startsWith("audio/") && p.endsWith(".asm"); }
                public void file(String p, byte[] d) { files.put(p, new String(d, java.nio.charset.StandardCharsets.UTF_8)); }
            });
        }
        GbAsm asm = new GbAsm();
        int n = 0;
        for (String p : files.keySet()) {
            if (p.startsWith("audio/music/") || p.startsWith("audio/sfx/") || p.startsWith("audio/headers/") || p.endsWith("wave_samples.asm")) {
                asm.add(p, files.get(p));
                n++;
            }
        }
        asm.link();
        System.out.println("Audio: " + n + " Dateien, " + asm.size + " Bytes, " + asm.labels.size() + " Labels, " + asm.waves.size() + " Wellenformen");
        if (a.length < 2) return;
        int rate = 48000;
        String[] songs = {"Music_PalletTown", "Music_TitleScreen", "Music_Routes1", "Music_Lavender", "Music_WildBattle"};
        for (String s : songs) {
            GbEngine e = new GbEngine(asm, rate);
            e.playMusic(s);
            wav(a[1] + "/" + s + ".wav", e, rate, 20);
        }
        GbEngine e = new GbEngine(asm, rate);
        e.playCry(0x0F, 0xEE, 0x01);   // Pikachu
        wav(a[1] + "/cry_pikachu.wav", e, rate, 2);
        e = new GbEngine(asm, rate);
        e.playCry(0x0F, 0x80, 0x01);   // Bulbasaur
        wav(a[1] + "/cry_bulbasaur.wav", e, rate, 2);
        // music and effects on two engines, as in the app: the effect must not take a channel from the music
        GbEngine mus = new GbEngine(asm, rate), ref = new GbEngine(asm, rate), fx = new GbEngine(asm, rate);
        mus.playMusic("Music_PalletTown");
        ref.playMusic("Music_PalletTown");
        fx.playSfx("SFX_Press_AB_1");
        short[] m = new short[rate * 2 * 2], r = new short[rate * 2 * 2], f = new short[rate * 2 * 2];
        mus.render(m, rate * 2);
        ref.render(r, rate * 2);
        fx.render(f, rate * 2);
        if (!java.util.Arrays.equals(m, r)) throw new IllegalStateException("Musik wird von einem Effekt verändert");
        int peak = 0;
        for (short v : f) peak = Math.max(peak, Math.abs(v));
        if (peak == 0) throw new IllegalStateException("Effekt stumm");
        System.out.println("Musik und Effekte getrennt: ok (Effekt-Spitze " + peak + ")");
        // every effect (and every cry) must fall silent when it ends: nothing may hang on, e.g. a held wave note
        java.util.List<String> sfx = new java.util.ArrayList<String>();
        for (String p : files.keySet()) {
            if (!p.startsWith("audio/headers/sfx")) continue;
            java.util.regex.Matcher mm = java.util.regex.Pattern.compile("(?m)^(SFX_\\w+)::").matcher(files.get(p));
            while (mm.find()) if (!mm.group(1).startsWith("SFX_Headers")) sfx.add(mm.group(1));   // not the table itself
        }
        java.util.Collections.sort(sfx);
        int checked = 0;
        short[] chunk = new short[rate / 100 * 2];
        for (int i = -1; i < sfx.size(); i++) {
            GbEngine x = new GbEngine(asm, rate);
            x.effectsOnly = true;
            String name = i < 0 ? "Schrei Pikachu" : sfx.get(i);
            if (i < 0) x.playCry(0x0F, 0xEE, 0x01); else x.playSfx(name);
            int t = 0;
            while ((x.sfxPlaying() || x.musicPlaying()) && t < 3000) { x.render(chunk, rate / 100); t++; }
            if (t >= 3000) continue;   // endless by design (none in the game)
            for (int k = 0; k < 20; k++) x.render(chunk, rate / 100);   // 200 ms for the output filters to settle
            int tail = 0;
            for (int k = 0; k < 20; k++) { x.render(chunk, rate / 100); for (short v : chunk) tail = Math.max(tail, Math.abs(v)); }
            if (tail > 40) throw new IllegalStateException(name + " klingt nach dem Ende weiter (Spitze " + tail + ")");
            checked++;
        }
        System.out.println("Effekte enden still: ok (" + checked + " geprüft)");
    }

    static void wav(String path, GbEngine e, int rate, int seconds) throws IOException {
        short[] buf = new short[rate * seconds * 2];
        long t = System.nanoTime();
        e.render(buf, rate * seconds);
        double ms = (System.nanoTime() - t) / 1e6;
        int peak = 0;
        for (short s : buf) peak = Math.max(peak, Math.abs(s));
        try (DataOutputStream o = new DataOutputStream(new FileOutputStream(path))) {
            int bytes = buf.length * 2;
            o.writeBytes("RIFF"); o.writeInt(Integer.reverseBytes(36 + bytes)); o.writeBytes("WAVEfmt ");
            o.writeInt(Integer.reverseBytes(16)); o.writeShort(Short.reverseBytes((short) 1)); o.writeShort(Short.reverseBytes((short) 2));
            o.writeInt(Integer.reverseBytes(rate)); o.writeInt(Integer.reverseBytes(rate * 4)); o.writeShort(Short.reverseBytes((short) 4));
            o.writeShort(Short.reverseBytes((short) 16)); o.writeBytes("data"); o.writeInt(Integer.reverseBytes(bytes));
            byte[] b = new byte[bytes];
            for (int i = 0; i < buf.length; i++) { b[2 * i] = (byte) buf[i]; b[2 * i + 1] = (byte) (buf[i] >> 8); }
            o.write(b);
        }
        System.out.printf("%s: Spitze %d, %.0f ms für %d s%n", path, peak, ms, seconds);
    }
}
