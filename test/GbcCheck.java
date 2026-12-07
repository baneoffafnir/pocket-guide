import app.pocketguide.core.audio.GbAsm;
import app.pocketguide.core.audio.GbcEngine;
import app.pocketguide.core.io.TarGz;
import java.io.FileInputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Gold/Silver/Crystal audio: assembles the music, cries, drum kits, notes and wave shapes of pret/pokecrystal, plays
 * every song for a while (no runaway data, it makes sound), checks that every Pokémon's cry ends silent, and renders a
 * few to WAV files for listening.
 */
public final class GbcCheck {
    public static void main(String[] a) throws Exception {
        final TreeMap<String, String> files = new TreeMap<String, String>();
        try (FileInputStream in = new FileInputStream(a[0])) {
            TarGz.read(in, new TarGz.Visitor() {
                public boolean want(String p) {
                    return p.endsWith(".asm") && (p.startsWith("audio/") || p.equals("data/pokemon/cries.asm") || p.equals("constants/cry_constants.asm"));
                }
                public void file(String p, byte[] d) { files.put(p, new String(d, java.nio.charset.StandardCharsets.UTF_8)); }
            });
        }
        GbAsm asm = assemble(files);
        List<String> songs = new ArrayList<String>();
        Matcher m = Pattern.compile("(?m)^(Music_\\w+):").matcher(String.join("\n", files.subMap("audio/music/", "audio/music0").values()));
        while (m.find()) if (!m.group(1).contains("_Ch")) songs.add(m.group(1));
        System.out.println("Gen-2-Audio: " + asm.size + " Bytes, " + asm.labels.size() + " Labels, " + songs.size() + " Stücke, " + asm.waves.size() + " Wellenformen");
        int rate = 48000;
        short[] chunk = new short[rate / 10 * 2];
        for (String s : songs) {
            if (s.equals("Music_Nothing")) continue;
            GbcEngine e = new GbcEngine(asm, rate);
            e.playMusic(s);
            int peak = 0;
            for (int i = 0; i < 100; i++) { e.render(chunk, rate / 10); for (short v : chunk) peak = Math.max(peak, Math.abs(v)); }
            if (peak == 0) throw new IllegalStateException(s + " bleibt stumm");
        }
        System.out.println("Gen-2-Musik: alle " + songs.size() + " Stücke klingen");
        // cries: species -> cry header label, pitch, length (as tools/gen2.py writes them)
        List<String> consts = new ArrayList<String>();
        Matcher c = Pattern.compile("const (CRY_\\w+)").matcher(files.get("constants/cry_constants.asm"));
        while (c.find()) consts.add(c.group(1));
        List<String> heads = new ArrayList<String>();
        Matcher h = Pattern.compile("dba (Cry_\\w+)").matcher(files.get("audio/cry_pointers.asm"));
        while (h.find()) heads.add(h.group(1));
        Matcher mc = Pattern.compile("mon_cry (CRY_\\w+),\\s*(-?\\d+),\\s*(-?\\d+)").matcher(files.get("data/pokemon/cries.asm"));
        int checked = 0;
        while (mc.find()) {
            String head = heads.get(consts.indexOf(mc.group(1)));
            GbcEngine e = new GbcEngine(asm, rate);
            e.playCry(head, Integer.parseInt(mc.group(2)), Integer.parseInt(mc.group(3)));
            int t = 0, peak = 0;
            short[] small = new short[rate / 100 * 2];
            while (e.sfxPlaying() && t < 500) { e.render(small, rate / 100); for (short v : small) peak = Math.max(peak, Math.abs(v)); t++; }
            if (t >= 500) throw new IllegalStateException("Ruf " + mc.group(1) + " endet nicht");
            if (peak == 0) throw new IllegalStateException("Ruf " + mc.group(1) + " stumm");
            for (int k = 0; k < 20; k++) e.render(small, rate / 100);
            int tail = 0;
            for (int k = 0; k < 20; k++) { e.render(small, rate / 100); for (short v : small) tail = Math.max(tail, Math.abs(v)); }
            if (tail > 40) throw new IllegalStateException("Ruf " + mc.group(1) + " klingt nach dem Ende weiter (Spitze " + tail + ")");
            checked++;
        }
        System.out.println("Gen-2-Rufe: " + checked + " enden still");
        if (a.length < 2) return;
        for (String s : new String[]{"Music_NewBarkTown", "Music_Route29", "Music_GoldenrodCity", "Music_JohtoTrainerBattle", "Music_ElmsLab"}) {
            GbcEngine e = new GbcEngine(asm, rate);
            e.playMusic(s);
            short[] buf = new short[rate * 20 * 2];
            e.render(buf, rate * 20);
            write(a[1] + "/gsc_" + s + ".wav", buf, rate);
        }
        GbcEngine e = new GbcEngine(asm, rate);
        e.playCry("Cry_Cyndaquil", 0, 0x100);
        short[] buf = new short[rate * 2 * 2];
        e.render(buf, rate * 2);
        write(a[1] + "/gsc_cry.wav", buf, rate);
    }

    /** The files the app assembles too (Sound): songs, cries, drum kits, note frequencies, wave shapes. */
    static GbAsm assemble(TreeMap<String, String> files) {
        GbAsm asm = new GbAsm("CRYSTAL", true);
        for (String p : files.keySet()) {
            if (p.startsWith("audio/music/") || p.equals("audio/cries.asm") || p.equals("audio/drumkits.asm") || p.equals("audio/notes.asm")
                || p.equals("audio/wave_samples.asm")) asm.add(p, files.get(p));
        }
        asm.link();
        return asm;
    }

    static void write(String path, short[] buf, int rate) throws java.io.IOException {
        try (java.io.DataOutputStream o = new java.io.DataOutputStream(new java.io.FileOutputStream(path))) {
            int bytes = buf.length * 2;
            o.writeBytes("RIFF"); o.writeInt(Integer.reverseBytes(36 + bytes)); o.writeBytes("WAVEfmt ");
            o.writeInt(Integer.reverseBytes(16)); o.writeShort(Short.reverseBytes((short) 1)); o.writeShort(Short.reverseBytes((short) 2));
            o.writeInt(Integer.reverseBytes(rate)); o.writeInt(Integer.reverseBytes(rate * 4)); o.writeShort(Short.reverseBytes((short) 4));
            o.writeShort(Short.reverseBytes((short) 16)); o.writeBytes("data"); o.writeInt(Integer.reverseBytes(bytes));
            byte[] b = new byte[bytes];
            for (int i = 0; i < buf.length; i++) { b[2 * i] = (byte) buf[i]; b[2 * i + 1] = (byte) (buf[i] >> 8); }
            o.write(b);
        }
        System.out.println(path);
    }
}
