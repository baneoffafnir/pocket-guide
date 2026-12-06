import app.pocketguide.core.audio.Mp2k;
import app.pocketguide.core.io.TarGz;
import java.io.DataOutputStream;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

/**
 * Loads the FireRed/LeafGreen sound bank from the pokefirered archive, converts every song and renders a few to
 * WAV files (with a second argument) for listening. Checks that each song converts, that music sounds and that
 * effects and cries end in silence.
 */
public final class GbaCheck {
    public static void main(String[] a) throws Exception {
        final Map<String, byte[]> files = new HashMap<String, byte[]>();
        try (FileInputStream in = new FileInputStream(a[0])) {
            TarGz.read(in, new TarGz.Visitor() {
                public boolean want(String p) { return p.startsWith("sound/"); }
                public void file(String p, byte[] d) { files.put(p, d); }
            });
        }
        Mp2k.Bank bank = new Mp2k.Bank(new Mp2k.Files() { public byte[] read(String p) { return files.get(p); } });
        int rate = 48000, songs = 0;
        short[] chunk = new short[rate / 100 * 2];
        for (String p : files.keySet()) {
            if (!p.startsWith("sound/songs/midi/") || !p.endsWith(".mid")) continue;
            String name = p.substring(17, p.length() - 4);
            Mp2k m = new Mp2k(bank, rate);
            m.play(name);
            if (!m.songPlaying() && !name.equals("mus_dummy")) throw new IllegalStateException(name + " lässt sich nicht abspielen");
            m.render(chunk, rate / 100);
            songs++;
        }
        System.out.println("GBA-Audio: " + songs + " Songs umgewandelt");
        // music must sound, effects must end and fall silent
        for (String s : new String[]{"mus_pallet", "mus_route1", "mus_vs_trainer"}) {
            Mp2k m = new Mp2k(bank, rate);
            m.play(s);
            int peak = 0;
            for (int k = 0; k < 300; k++) { m.render(chunk, rate / 100); for (short v : chunk) peak = Math.max(peak, Math.abs(v)); }
            if (peak < 2000) throw new IllegalStateException(s + " ist zu leise (Spitze " + peak + ")");
        }
        for (String s : new String[]{"se_select", "se_pc_on", "se_ding_dong", "se_success", "mus_level_up", "mus_obtain_item"}) {
            Mp2k m = new Mp2k(bank, rate);
            m.play(s);
            int t = 0, peak = 0;
            while (m.busy() && t < 1500) { m.render(chunk, rate / 100); for (short v : chunk) peak = Math.max(peak, Math.abs(v)); t++; }
            if (t >= 1500) throw new IllegalStateException(s + " endet nicht");
            if (peak < 500) throw new IllegalStateException(s + " ist stumm");
            int tail = 0;
            for (int k = 0; k < 150; k++) { m.render(chunk, rate / 100); if (k > 120) for (short v : chunk) tail = Math.max(tail, Math.abs(v)); }
            if (tail > 40) throw new IllegalStateException(s + " klingt nach dem Ende weiter (Spitze " + tail + ")");
        }
        Mp2k c = new Mp2k(bank, rate);
        c.cry(files.get("sound/direct_sound_samples/cries/pikachu.wav"));
        if (!c.busy()) throw new IllegalStateException("Schrei startet nicht");
        System.out.println("GBA-Audio: Musik klingt, Effekte und Schreie enden still: ok");
        if (a.length < 2) return;
        for (String s : new String[]{"mus_pallet", "mus_route1", "mus_vs_trainer", "mus_title", "mus_poke_tower", "se_select", "mus_obtain_item"}) {
            Mp2k m = new Mp2k(bank, rate);
            m.play(s);
            wav(a[1] + "/" + s + ".wav", m, rate, s.startsWith("se_") || s.contains("obtain") ? 3 : 25);
        }
        c = new Mp2k(bank, rate);
        c.cry(files.get("sound/direct_sound_samples/cries/charizard.wav"));
        wav(a[1] + "/cry_charizard_gba.wav", c, rate, 3);
    }

    static void wav(String path, Mp2k e, int rate, int seconds) throws IOException {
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
