package app.pocketguide.core.audio;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The Game Boy Advance sound driver of FireRed/LeafGreen (Nintendo's "MusicPlayer2000", m4a in pret/pokefirered),
 * rebuilt from its sources: songs are the MIDI files of the decompilation, converted the way mid2agb does (24 ticks
 * per beat, velocities in steps of 4, "[" "]" loop markers), played by a 60 Hz sequencer with m4a's tempo counter,
 * track volume/pan/pitch maths (TrkVolPitSet, ChnVolSetAsm), LFO, key splits and drum kits from voice_groups.inc.
 * Sampled voices are mixed at 13379 Hz without interpolation like the GBA, with its envelopes and its reverb (a
 * mono echo of the frames 7 and 6 back); the Game Boy channels (square, wave, noise) follow CgbSound's envelopes.
 * One instance plays one thing at a time (music, or effects and cries); Sound mixes the instances.
 */
public final class Mp2k {
    /** Reads a file of the pret archive ("sound/voice_groups.inc"); null if it is missing. */
    public interface Files { byte[] read(String path) throws IOException; }

    /** The instruments, samples and song options of the game: loaded once, shared by all players. */
    public static final class Bank {
        final List<Voice> flat = new ArrayList<Voice>();
        final Map<String, Integer> groups = new HashMap<String, Integer>();
        final Map<String, int[]> splits = new HashMap<String, int[]>();   // [start key, index per key...]
        final Map<String, Sample> samples = new HashMap<String, Sample>();
        final Map<String, byte[]> waves = new HashMap<String, byte[]>();
        final Map<String, int[]> options = new HashMap<String, int[]>();   // song -> {voicegroup, volume, reverb}
        final Files files;

        public Bank(Files f) throws IOException {
            files = f;
            Map<String, String> sampleFile = new HashMap<String, String>(), waveFile = new HashMap<String, String>();
            Matcher m = Pattern.compile("(?m)^(\\w+)::\\s*\\n\\s*\\.incbin \"([^\"]+)\"").matcher(text("sound/direct_sound_data.inc"));
            while (m.find()) sampleFile.put(m.group(1), m.group(2).replace(".bin", ".wav"));
            m = Pattern.compile("(?m)^(\\w+)::\\s*\\n\\s*\\.incbin \"([^\"]+)\"").matcher(text("sound/programmable_wave_data.inc"));
            while (m.find()) waveFile.put(m.group(1), m.group(2));
            // key split tables: ".set KeySplitTable1, . - 36" then one byte per key
            String cur = null;
            List<Integer> vals = new ArrayList<Integer>();
            int start = 0;
            for (String l : text("sound/keysplit_tables.inc").split("\n")) {
                Matcher s = Pattern.compile("\\.set (\\w+), \\. - (\\d+)").matcher(l);
                if (s.find()) {
                    if (cur != null) splits.put(cur, table(start, vals));
                    cur = s.group(1);
                    start = Integer.parseInt(s.group(2));
                    vals.clear();
                    continue;
                }
                Matcher b = Pattern.compile("^\\s*\\.byte (\\d+)").matcher(l);
                if (b.find() && cur != null) vals.add(Integer.parseInt(b.group(1)));
            }
            if (cur != null) splits.put(cur, table(start, vals));
            // voice groups: one flat list in file order, labels point into it (drum kits read past their group)
            for (String l : text("sound/voice_groups.inc").split("\n")) {
                l = l.trim();
                if (l.endsWith("::")) { groups.put(l.substring(0, l.length() - 2), flat.size()); continue; }
                if (!l.startsWith("voice_")) continue;
                int sp = l.indexOf(' ');
                String kind = sp < 0 ? l : l.substring(0, sp);
                String[] a = sp < 0 ? new String[0] : l.substring(sp + 1).split("\\s*,\\s*");
                Voice v = new Voice();
                v.kind = kind;
                if (kind.equals("voice_keysplit")) { v.group = a[0]; v.split = a[1]; }
                else if (kind.equals("voice_keysplit_all")) { v.group = a[0]; v.drums = true; }
                else {
                    v.key = Integer.parseInt(a[0]);
                    v.pan = Integer.parseInt(a[1]);
                    if (kind.startsWith("voice_directsound")) {
                        v.type = 0;
                        v.sample = sampleFile.get(a[2]);
                        v.fixed = kind.contains("no_resample");
                        v.reverse = kind.contains("reverse");
                        v.a = num(a[3]); v.d = num(a[4]); v.s = num(a[5]); v.r = num(a[6]);
                    } else if (kind.startsWith("voice_square_1")) {
                        v.type = 1; v.duty = num(a[3]) & 3; v.a = num(a[4]) & 7; v.d = num(a[5]) & 7; v.s = num(a[6]) & 15; v.r = num(a[7]) & 7;
                    } else if (kind.startsWith("voice_square_2")) {
                        v.type = 2; v.duty = num(a[2]) & 3; v.a = num(a[3]) & 7; v.d = num(a[4]) & 7; v.s = num(a[5]) & 15; v.r = num(a[6]) & 7;
                    } else if (kind.startsWith("voice_programmable_wave")) {
                        v.type = 3; v.wave = waveFile.get(a[2]); v.a = num(a[3]) & 7; v.d = num(a[4]) & 7; v.s = num(a[5]) & 15; v.r = num(a[6]) & 7;
                    } else if (kind.startsWith("voice_noise")) {
                        v.type = 4; v.duty = num(a[2]) & 1; v.a = num(a[3]) & 7; v.d = num(a[4]) & 7; v.s = num(a[5]) & 15; v.r = num(a[6]) & 7;
                    } else continue;
                }
                flat.add(v);
            }
            // song options from midi.cfg: -G voice group, -V volume, -R reverb
            for (String l : text("sound/songs/midi/midi.cfg").split("\n")) {
                int c = l.indexOf(".mid:");
                if (c < 0) continue;
                int[] o = {0, 127, 0};
                for (String t : l.substring(c + 5).trim().split("\\s+")) {
                    if (t.startsWith("-G") && t.substring(2).matches("\\d+")) o[0] = Integer.parseInt(t.substring(2));
                    else if (t.startsWith("-V")) o[1] = Integer.parseInt(t.substring(2));
                    else if (t.startsWith("-R")) o[2] = Integer.parseInt(t.substring(2));
                }
                options.put(l.substring(0, c).trim(), o);
            }
        }

        /** Reads every sample the voice groups use now, so starting a song never waits for the disk. */
        public void preload() { for (Voice v : flat) if (v.sample != null) sample(v.sample); }

        private static int[] table(int start, List<Integer> vals) {
            int[] t = new int[vals.size() + 1];
            t[0] = start;
            for (int i = 0; i < vals.size(); i++) t[i + 1] = vals.get(i);
            return t;
        }

        private String text(String p) throws IOException {
            byte[] b = files.read(p);
            if (b == null) throw new IOException("Fehlt: " + p);
            return new String(b, StandardCharsets.UTF_8);
        }

        synchronized Sample sample(String path) {
            if (path == null) return null;
            Sample s = samples.get(path);
            if (s == null && !samples.containsKey(path)) {
                try { s = Sample.wav(files.read(path)); } catch (IOException | RuntimeException e) { s = null; }
                samples.put(path, s);
            }
            return s;
        }

        synchronized byte[] wave(String path) {
            if (path == null) return null;
            byte[] w = waves.get(path);
            if (w == null) {
                try {
                    byte[] raw = files.read(path);
                    if (raw == null) return null;
                    w = new byte[32];
                    for (int i = 0; i < 16 && i < raw.length; i++) { w[i * 2] = (byte) ((raw[i] >> 4) & 15); w[i * 2 + 1] = (byte) (raw[i] & 15); }
                    waves.put(path, w);
                } catch (IOException e) { return null; }
            }
            return w;
        }

        /** The voice a program plays at a key: key splits and drum kits resolved. */
        Voice voice(int group, int program, int key) {
            Integer base = groups.get(String.format(java.util.Locale.ROOT, "voicegroup%03d", group));
            if (base == null || base + program >= flat.size()) return null;
            Voice v = flat.get(base + program);
            if (v.group != null) {
                Integer sub = groups.get(v.group);
                if (sub == null) return null;
                int idx = key;
                if (v.split != null) {
                    int[] t = splits.get(v.split);
                    if (t == null) return null;
                    int i = key - t[0];
                    idx = i < 0 ? t[1] : i + 1 < t.length ? t[i + 1] : t[t.length - 1];
                }
                if (sub + idx >= flat.size()) return null;
                Voice s = flat.get(sub + idx);
                if (v.drums && s.group == null) { Voice d = s.copy(); d.drum = true; return d; }
                return s.group == null ? s : null;
            }
            return v;
        }
    }

    static int num(String s) { s = s.trim(); return s.startsWith("0x") ? Integer.parseInt(s.substring(2), 16) : Integer.parseInt(s); }

    static final class Voice {
        String kind, group, split, sample, wave;
        boolean drums, drum, fixed, reverse;
        int type, key = 60, pan, duty, a, d, s, r;

        Voice copy() {
            Voice v = new Voice();
            v.kind = kind; v.sample = sample; v.wave = wave; v.fixed = fixed; v.reverse = reverse;
            v.type = type; v.key = key; v.pan = pan; v.duty = duty; v.a = a; v.d = d; v.s = s; v.r = r;
            return v;
        }
    }

    /** A sampled sound: signed 8-bit data, its rate in Hz, an optional loop. */
    public static final class Sample {
        final byte[] data;
        final double rate;
        final int loop;   // loop start, -1 for none

        Sample(byte[] d, double rate, int loop) { data = d; this.rate = rate; this.loop = loop; }

        /** A WAV of the decompilation: 8-bit PCM, "smpl" loop, "agbp" = rate * 1024, "agbl" = loop end. */
        static Sample wav(byte[] f) {
            if (f == null || f.length < 12) return null;
            int i = 12, rate = 0, loop = -1, end = -1;
            long agbp = 0;
            byte[] data = null;
            int bits = 8;
            while (i + 8 <= f.length) {
                String id = new String(f, i, 4, StandardCharsets.US_ASCII);
                int n = le(f, i + 4), d = i + 8;
                if (id.equals("fmt ")) { rate = le(f, d + 4); bits = (f[d + 14] & 0xFF) | (f[d + 15] & 0xFF) << 8; }
                else if (id.equals("smpl") && n >= 36 && le(f, d + 28) > 0) loop = le(f, d + 36 + 8);
                else if (id.equals("agbp")) agbp = le(f, d) & 0xFFFFFFFFL;
                else if (id.equals("agbl")) end = le(f, d);
                else if (id.equals("data")) {
                    int len = Math.min(n, f.length - d);
                    if (bits == 16) {
                        data = new byte[len / 2];
                        for (int k = 0; k < data.length; k++) data[k] = f[d + k * 2 + 1];
                    } else {
                        data = new byte[len];
                        for (int k = 0; k < len; k++) data[k] = (byte) ((f[d + k] & 0xFF) - 128);
                    }
                }
                i = d + n + (n & 1);
            }
            if (data == null) return null;
            if (end > 0 && end + 1 < data.length) data = Arrays.copyOf(data, end + 1);
            return new Sample(data, agbp > 0 ? agbp / 1024.0 : rate, loop >= 0 && loop < data.length ? loop : -1);
        }

        private static int le(byte[] b, int i) { return (b[i] & 0xFF) | (b[i + 1] & 0xFF) << 8 | (b[i + 2] & 0xFF) << 16 | (b[i + 3] & 0xFF) << 24; }
    }

    // ------------------------------------------------------------------------------------------------- songs

    /** One converted song: per track its events in ticks (24 per beat), the loop and the voice group. */
    static final class Song {
        final List<int[]>[] tracks;   // {tick, kind, a, b, c}
        int loopStart = -1, loopEnd = -1, end, group, volume, reverb;
        final List<int[]> tempos = new ArrayList<int[]>();   // {tick, bpm}

        @SuppressWarnings("unchecked")
        Song(int n) { tracks = new List[n]; for (int i = 0; i < n; i++) tracks[i] = new ArrayList<int[]>(); }
    }

    static final int NOTE = 0, CTRL = 1, PROG = 2, BEND = 3;

    /** Parses a standard MIDI file the way mid2agb reads it. */
    static Song midi(byte[] f, int[] opt) throws IOException {
        if (f == null || f.length < 14 || f[0] != 'M' || f[1] != 'T') throw new IOException("Kein MIDI");
        int ntr = be16(f, 10), div = be16(f, 12);
        if (div <= 0) throw new IOException("SMPTE-Zeit nicht unterstützt");
        List<List<int[]>> byChan = new ArrayList<List<int[]>>();
        for (int c = 0; c < 16; c++) byChan.add(new ArrayList<int[]>());
        List<int[]> tempos = new ArrayList<int[]>();
        int loopS = -1, loopE = -1, last = 0;
        int p = 14;
        for (int t = 0; t < ntr && p + 8 <= f.length; t++) {
            int len = be32(f, p + 4), q = p + 8, endT = Math.min(f.length, q + len);
            long time = 0;
            int status = 0;
            // open notes per channel and key: {start, velocity}
            int[][] open = new int[16 * 128][];
            while (q < endT) {
                long[] vl = vlq(f, q);
                time += vl[0];
                q = (int) vl[1];
                int b = f[q] & 0xFF;
                if (b >= 0x80) { status = b; q++; }
                int tick = (int) (time * 24 / div);
                if (status == 0xFF) {
                    int type = f[q] & 0xFF;
                    long[] ml = vlq(f, q + 1);
                    int mlen = (int) ml[0], md = (int) ml[1];
                    if (type == 0x51 && mlen == 3) {
                        int us = (f[md] & 0xFF) << 16 | (f[md + 1] & 0xFF) << 8 | (f[md + 2] & 0xFF);
                        tempos.add(new int[]{tick, Math.max(1, 60000000 / Math.max(1, us))});
                    } else if (type >= 1 && type <= 7) {
                        String s = new String(f, md, mlen, StandardCharsets.US_ASCII);
                        if (s.equals("[")) loopS = tick;
                        else if (s.equals("]")) loopE = tick;
                        else if (s.equals("][")) { loopE = tick; }
                    } else if (type == 0x2F) {
                        last = Math.max(last, tick);
                    }
                    q = md + mlen;
                    continue;
                }
                if (status == 0xF0 || status == 0xF7) {
                    long[] sl = vlq(f, q);
                    q = (int) (sl[1] + sl[0]);
                    continue;
                }
                int kind = status & 0xF0, ch = status & 15;
                int d1 = f[q] & 0xFF, d2 = (kind == 0xC0 || kind == 0xD0) ? 0 : f[q + 1] & 0xFF;
                q += (kind == 0xC0 || kind == 0xD0) ? 1 : 2;
                List<int[]> ev = byChan.get(ch);
                if (kind == 0x90 && d2 > 0) {
                    int k = ch * 128 + d1;
                    if (open[k] != null) ev.add(note(open[k], tick, div, time));
                    open[k] = new int[]{tick, d2, d1, (int) time};
                } else if (kind == 0x80 || kind == 0x90) {
                    int k = ch * 128 + d1;
                    if (open[k] != null) { ev.add(note(open[k], tick, div, time)); open[k] = null; }
                } else if (kind == 0xB0) ev.add(new int[]{tick, CTRL, d1, d2, 0});
                else if (kind == 0xC0) ev.add(new int[]{tick, PROG, d1, 0, 0});
                else if (kind == 0xE0) ev.add(new int[]{tick, BEND, ((d2 << 7 | d1) - 8192) >> 7, 0, 0});
                last = Math.max(last, tick);
            }
            p = endT;
        }
        int used = 0;
        for (List<int[]> l : byChan) if (!l.isEmpty()) used++;
        Song s = new Song(used);
        int i = 0;
        for (List<int[]> l : byChan) {
            if (l.isEmpty()) continue;
            java.util.Collections.sort(l, new java.util.Comparator<int[]>() {
                @Override public int compare(int[] x, int[] y) { return x[0] != y[0] ? x[0] - y[0] : order(x) - order(y); }
            });
            s.tracks[i++].addAll(l);
        }
        java.util.Collections.sort(tempos, new java.util.Comparator<int[]>() { @Override public int compare(int[] x, int[] y) { return x[0] - y[0]; } });
        s.tempos.addAll(tempos);
        s.loopStart = loopS;
        s.loopEnd = loopE > loopS ? loopE : -1;
        s.end = last;
        s.group = opt[0];
        s.volume = opt[1];
        s.reverb = opt[2];
        return s;
    }

    /** Controllers and programs before the notes of the same tick, as mid2agb writes them. */
    private static int order(int[] e) { return e[1] == NOTE ? 1 : 0; }

    private static int[] note(int[] open, int tick, int div, long time) {
        int dur = (int) ((time - open[3]) * 24 / div);
        return new int[]{open[0], NOTE, open[2], Math.min(127, (open[1] + 3) / 4 * 4), Math.max(1, dur)};
    }

    private static int be16(byte[] b, int i) { return (b[i] & 0xFF) << 8 | (b[i + 1] & 0xFF); }

    private static int be32(byte[] b, int i) { return (b[i] & 0xFF) << 24 | (b[i + 1] & 0xFF) << 16 | (b[i + 2] & 0xFF) << 8 | (b[i + 3] & 0xFF); }

    private static long[] vlq(byte[] b, int i) {
        long v = 0;
        int c;
        do { c = b[i++] & 0xFF; v = (v << 7) | (c & 0x7F); } while ((c & 0x80) != 0 && i < b.length);
        return new long[]{v, i};
    }

    // ------------------------------------------------------------------------------------------------- playing

    static final double FRAME = 59.7275, MIX_RATE = 13379;
    static final int MAX_DS = 12;

    private final Bank bank;
    private final int rate;
    private Song song;
    private Track[] tracks = new Track[0];
    private int tick, tempo = 150, tempoC;
    private boolean playing;
    private final Chan[] ds = new Chan[MAX_DS];
    private final Chan[] cgb = new Chan[4];
    private double frameLeft;   // output samples left in the current 60 Hz frame
    private final Map<String, Song> songs = new HashMap<String, Song>();
    /** The output level of this player (music or effects), set by Sound. */
    public volatile float gain = 1f;
    /** A cry plays on its own channel, outside the sequencer. */
    private Chan cry;

    // the 13379 Hz mixer: one frame of samples at a time, plus the reverb ring (7 frames)
    private final int perFrame = (int) Math.round(MIX_RATE / FRAME);
    private final float[][] ring = new float[7][perFrame * 2];
    private int ringPos;
    private final float[] mix = new float[perFrame * 2];
    private int mixPos = perFrame;   // read position in mix; perFrame = empty
    private double mixPhase;
    private float prevL, prevR, curL, curR;
    private int reverb;

    public Mp2k(Bank bank, int rate) {
        this.bank = bank;
        this.rate = rate;
        for (int i = 0; i < MAX_DS; i++) ds[i] = new Chan();
        for (int i = 0; i < 4; i++) { cgb[i] = new Chan(); cgb[i].cgb = i + 1; }
    }

    /** Starts a song ("mus_pallet", "se_select"); null or unknown stops. */
    public void play(String name) {
        Song s = null;
        if (name != null) {
            s = songs.get(name);
            if (s == null) {
                try {
                    int[] opt = bank.options.get(name);
                    s = midi(bank.files.read("sound/songs/midi/" + name + ".mid"), opt == null ? new int[]{0, 127, 0} : opt);
                    songs.put(name, s);
                } catch (IOException | RuntimeException e) {
                    s = null;
                }
            }
        }
        for (Chan c : ds) if (c.on && c != cry) c.on = false;
        for (Chan c : cgb) c.on = false;
        song = s;
        playing = s != null;
        if (playing) quiet = 0;
        tick = 0;
        tempoC = 0;
        tempo = 150;
        if (s == null) { tracks = new Track[0]; return; }
        if (s.reverb > 0) reverb = s.reverb;
        tracks = new Track[s.tracks.length];
        for (int i = 0; i < tracks.length; i++) { tracks[i] = new Track(); tracks[i].vol = s.volume; tracks[i].flags = 3; }
        applyTempo();
    }

    /** Plays a cry sample at its own pitch, on top of whatever plays. */
    public void cry(byte[] wav) {
        Sample s = Sample.wav(wav);
        if (s == null) return;
        Chan c = cry != null ? cry : (cry = new Chan());
        c.reset();
        c.on = true;
        c.smp = s;
        c.step = s.rate / MIX_RATE;
        c.pos = 0;
        c.vr = c.vl = 190;
        c.a = 255; c.d = 255; c.s = 255; c.r = 200;
        c.env = 0;
        c.phase = 0;
        c.gate = -1;
        quiet = 0;
        if (reverb == 0) reverb = 50;
    }

    /** Something sounds: a song, a channel, or the reverb still rings out (about half a second). */
    public boolean busy() { return active() || quiet < 30; }

    private boolean active() {
        if (playing) return true;
        for (Chan c : ds) if (c.on) return true;
        for (Chan c : cgb) if (c.on) return true;
        return cry != null && cry.on;
    }

    private int quiet = 99;   // frames since the last sound

    public boolean songPlaying() { return playing; }

    private void applyTempo() {
        if (song == null) return;
        for (int[] t : song.tempos) if (t[0] <= tick) tempo = t[1];
    }

    /** Fills buf (interleaved stereo) with frames samples at the output rate. Overwrites. */
    public void render(short[] buf, int frames) {
        for (int i = 0; i < frames; i++) {
            // the 13379 Hz mix, linearly interpolated up to the output rate
            mixPhase += MIX_RATE / rate;
            while (mixPhase >= 1) {
                mixPhase -= 1;
                if (mixPos >= perFrame) { frame(); mixPos = 0; }
                prevL = curL; prevR = curR;
                curL = mix[mixPos * 2]; curR = mix[mixPos * 2 + 1];
                mixPos++;
            }
            float t = (float) mixPhase;
            float l = prevL + (curL - prevL) * t, r = prevR + (curR - prevR) * t;
            // the Game Boy channels at the output rate
            for (Chan c : cgb) if (c.on && c.vol > 0) {
                float v = c.psg(rate);
                if (c.left) l += v;
                if (c.right) r += v;
            }
            int L = Math.round(l * 18000 * gain), R = Math.round(r * 18000 * gain);
            buf[i * 2] = (short) Math.max(-32767, Math.min(32767, L));
            buf[i * 2 + 1] = (short) Math.max(-32767, Math.min(32767, R));
        }
    }

    /** One 60 Hz frame: sequencer ticks, envelopes, then the sampled voices of this frame into mix. */
    private void frame() {
        quiet = active() ? 0 : Math.min(99, quiet + 1);
        if (playing) {
            tempoC += tempo;
            while (tempoC >= 150 && playing) { tickAll(); tempoC -= 150; }
            for (Track tr : tracks) tr.lfo();
        }
        for (Chan c : ds) if (c.on) c.envelope();
        if (cry != null && cry.on) cry.envelope();
        for (Chan c : cgb) if (c.on) c.cgbEnvelope();
        // reverb: the frame starts with the echo of the frames 7 and 6 back, both sides averaged
        float[] old = ring[ringPos], older = ring[(ringPos + 1) % 7];
        float k = reverb / 512f;
        for (int i = 0; i < perFrame; i++) {
            float e = (old[i * 2] + old[i * 2 + 1] + older[i * 2] + older[i * 2 + 1]) * k;
            mix[i * 2] = e;
            mix[i * 2 + 1] = e;
        }
        for (Chan c : ds) if (c.on) c.mixInto(mix, perFrame);
        if (cry != null && cry.on) cry.mixInto(mix, perFrame);
        for (int i = 0; i < mix.length; i++) mix[i] = Math.max(-128, Math.min(127, mix[i]));
        System.arraycopy(mix, 0, ring[ringPos], 0, mix.length);
        ringPos = (ringPos + 1) % 7;
        for (int i = 0; i < mix.length; i++) mix[i] /= 128f;
    }

    private void tickAll() {
        // gate times run down per tick
        for (Chan c : ds) if (c.on && c.gate > 0 && --c.gate == 0) c.release();
        for (Chan c : cgb) if (c.on && c.gate > 0 && --c.gate == 0) c.release();
        boolean any = false;
        for (int i = 0; i < tracks.length; i++) {
            Track tr = tracks[i];
            List<int[]> ev = song.tracks[i];
            while (tr.next < ev.size() && ev.get(tr.next)[0] <= tick) { event(tr, ev.get(tr.next)); tr.next++; }
            if (tr.next < ev.size()) any = true;
            tr.volPit();
            for (Chan c : ds) if (c.on && c.track == tr) c.volSet();
            for (Chan c : cgb) if (c.on && c.track == tr) c.volSet();
        }
        for (int[] t : song.tempos) if (t[0] == tick) tempo = t[1];
        tick++;
        if (song.loopEnd > 0 && tick >= song.loopEnd) {
            tick = song.loopStart;
            for (int i = 0; i < tracks.length; i++) {
                List<int[]> ev = song.tracks[i];
                int n = 0;
                while (n < ev.size() && ev.get(n)[0] < tick) n++;
                tracks[i].next = n;
            }
            applyTempo();
        } else if (!any && tick > song.end) {
            playing = false;
        }
    }

    private void event(Track tr, int[] e) {
        switch (e[1]) {
            case PROG: tr.prog = e[2]; break;
            case BEND: tr.bend = e[2]; tr.flags |= 2; break;
            case CTRL:
                switch (e[2]) {
                    case 0x07: tr.vol = e[3] * song.volume / 127; tr.flags |= 1; break;
                    case 0x0A: tr.pan = e[3] - 64; tr.flags |= 1; break;
                    case 0x01: tr.mod = e[3]; if (tr.mod == 0) { tr.modM = 0; tr.flags |= 3; } break;
                    case 0x14: tr.bendRange = e[3]; tr.flags |= 2; break;
                    case 0x15: tr.lfoSpeed = e[3]; break;
                    case 0x16: tr.modT = e[3]; tr.flags |= 3; break;
                    case 0x18: tr.tune = e[3] - 64; tr.flags |= 2; break;
                    case 0x1A: tr.lfoDelay = e[3]; break;
                    default: break;
                }
                break;
            default:
                noteOn(tr, e[2], e[3], e[4]);
        }
    }

    private void noteOn(Track tr, int key, int vel, int gate) {
        tr.volPit();
        Voice v = bank.voice(song.group, tr.prog, key);
        if (v == null) return;
        if (tr.mod > 0) tr.lfoDelayC = tr.lfoDelay;   // the vibrato starts over with each note
        int play = v.drum ? v.key : key;
        int rhythmPan = v.pan != 0 ? (v.pan - 64) * 2 : 0;
        Chan c;
        if (v.type == 0) {
            Sample s = bank.sample(v.sample);
            if (s == null) return;
            c = freeDs();
            c.reset();
            c.smp = s;
            c.fixed = v.fixed;
            c.reverse = v.reverse;
            c.pos = v.reverse ? s.data.length - 1 : 0;
        } else {
            c = cgb[v.type - 1];
            c.reset();
            c.duty = v.duty;
            if (v.type == 3) c.wave = bank.wave(v.wave);
        }
        c.on = true;
        c.track = tr;
        c.key = play;
        c.vel = vel;
        c.rhythmPan = rhythmPan;
        c.gate = gate;
        c.a = v.a; c.d = v.d; c.s = v.s; c.r = v.r;
        c.volSet();
        c.pitch();
        if (c.cgb > 0) c.cgbStart();
    }

    private Chan freeDs() {
        Chan best = null;
        for (Chan c : ds) if (!c.on) return c;
        for (Chan c : ds) if (c.released && (best == null || c.env < best.env)) best = c;
        if (best != null) return best;
        for (Chan c : ds) if (best == null || c.age < best.age) best = c;
        return best;
    }

    private static long ages;

    private final class Track {
        int next, prog, vol = 127, pan, bend, bendRange = 2, tune, mod, modT, modM, lfoSpeed = 22, lfoSpeedC, lfoDelay, lfoDelayC, flags;
        int volMR, volML, keyM, pitM;

        /** m4a's TrkVolPitSet. */
        void volPit() {
            if ((flags & 1) != 0) {
                int x = vol * 64 >> 5;
                if (modT == 1) x = x * (modM + 128) >> 7;
                int y = 2 * pan;
                if (modT == 2) y += modM;
                y = Math.max(-128, Math.min(127, y));
                volMR = (y + 128) * x >> 8;
                volML = (127 - y) * x >> 8;
            }
            if ((flags & 2) != 0) {
                int x = (tune + bend * bendRange) * 4;
                if (modT == 0) x += 16 * modM;
                keyM = x >> 8;
                pitM = x;
            }
            flags = 0;
        }

        /** The vibrato (or tremolo, auto-pan) LFO, once per frame. */
        void lfo() {
            if (lfoSpeed == 0 || mod == 0) return;
            if (lfoDelayC > 0) { lfoDelayC--; return; }
            lfoSpeedC = (lfoSpeedC + lfoSpeed) & 0xFF;
            int r = lfoSpeedC < 64 ? lfoSpeedC : lfoSpeedC < 192 ? 128 - lfoSpeedC : lfoSpeedC - 256;
            int m = mod * r >> 6;
            if (m != modM) {
                modM = m;
                flags |= modT == 0 ? 2 : 1;
                volPit();
                for (Chan c : ds) if (c.on && c.track == this) { c.volSet(); c.pitch(); }
                for (Chan c : cgb) if (c.on && c.track == this) { c.volSet(); c.pitch(); }
            }
        }
    }

    private final class Chan {
        boolean on, released, fixed, reverse, left = true, right = true;
        int cgb;   // 0 sampled, 1-4 Game Boy channel
        Track track;
        Sample smp;
        byte[] wave;
        int key, vel, rhythmPan, gate, a, d, s, r, duty;
        int vr, vl, phase;   // phase: 0 attack, 1 decay, 2 sustain, 3 release
        double env, pos, step;
        long age;
        // Game Boy channel state
        int vol, goal, sustainGoal, counter;
        double freq, ph;
        int lfsr = 0x7FFF;

        void reset() {
            on = false; released = false; fixed = false; reverse = false; track = null; smp = null; wave = null;
            env = 0; phase = 0; pos = 0; vol = 0; counter = 0; ph = 0; lfsr = 0x7FFF; age = ++ages;
        }

        /** ChnVolSetAsm: the channel's left and right volume from velocity, drum pan and the track. */
        void volSet() {
            if (track == null) return;
            vr = Math.min(255, (vel * (128 + rhythmPan) * track.volMR) >> 14);
            vl = Math.min(255, (vel * (127 - rhythmPan) * track.volML) >> 14);
            if (cgb > 0) cgbVol();
        }

        void pitch() {
            if (track == null) return;
            int k = key + track.keyM, fine = track.pitM & 0xFF;
            double semis = k + fine / 256.0;
            if (cgb == 0) {
                step = fixed ? 1.0 : smp.rate * Math.pow(2, (semis - 60) / 12.0) / MIX_RATE;
            } else if (cgb == 4) {
                int i = Math.max(0, Math.min(59, k - 21));
                int nr43 = NOISE[i];
                int sh = nr43 >> 4, rr = nr43 & 7;
                freq = 524288.0 / (rr == 0 ? 0.5 : rr) / Math.pow(2, sh + 1);
            } else {
                // MidiKeyToCgbFreq gives the Game Boy register; the wave channel runs at half the square's rate
                double sq = 65.406 * Math.pow(2, (Math.max(36, semis) - 36) / 12.0);
                freq = cgb == 3 ? sq / 2 : sq;
            }
        }

        void release() {
            if (released) return;
            released = true;
            if (cgb > 0) { phase = 3; counter = r; if (r == 0) on = false; }
            else phase = 3;
        }

        /** The sampled voice's envelope, once per frame (attack adds, decay and release multiply). */
        void envelope() {
            switch (phase) {
                case 0: env += a; if (env >= 255) { env = 255; phase = 1; } break;
                case 1: env = Math.floor(env * d / 256); if (env <= s) { env = s; phase = 2; if (s == 0) on = false; } break;
                case 3: env = Math.floor(env * r / 256); if (env <= 0) on = false; break;
                default: break;
            }
        }

        void mixInto(float[] out, int n) {
            float er = (float) (vr * env / 256.0) / 256f, el = (float) (vl * env / 256.0) / 256f;
            byte[] d0 = smp.data;
            int len = d0.length;
            for (int i = 0; i < n; i++) {
                int p = (int) pos;
                if (reverse) {
                    if (p < 0) { on = false; return; }
                } else if (p >= len) {
                    if (smp.loop >= 0) { pos = smp.loop + (pos - len); p = (int) pos; if (p >= len) { on = false; return; } }
                    else { on = false; return; }
                }
                float v = d0[p];
                out[i * 2] += v * el;
                out[i * 2 + 1] += v * er;
                pos += reverse ? -step : step;
            }
        }

        // ---- Game Boy channels (CgbSound)

        void cgbVol() {
            int g = (vl + vr) / 16;
            boolean hard = false;
            if (vr >= vl && vr / 2 >= vl) { left = false; right = true; hard = true; }
            else if (vl > vr && vl / 2 >= vr) { left = true; right = false; hard = true; }
            else { left = true; right = true; }
            goal = hard ? Math.min(15, g) : Math.min(15, g);
            sustainGoal = (goal * s + 15) >> 4;
        }

        void cgbStart() {
            cgbVol();
            counter = a;
            if (a > 0) { vol = 0; phase = 0; }
            else decayStart();
        }

        private void decayStart() {
            phase = 1;
            counter = d;
            vol = goal;
            if (d == 0) sustainStart();
        }

        private void sustainStart() {
            if (s == 0) { on = false; return; }
            phase = 2;
            vol = sustainGoal;
            counter = 7;
        }

        void cgbEnvelope() {
            if (counter > 0) counter--;
            if (counter > 0) return;
            switch (phase) {
                case 0: vol++; if (vol >= goal) decayStart(); else counter = a; break;
                case 1: vol--; if (vol <= sustainGoal) sustainStart(); else counter = d; break;
                case 2: vol = sustainGoal; counter = 7; break;
                default: vol--; if (vol <= 0) { on = false; vol = 0; } else counter = r; break;
            }
        }

        /** One output sample of this Game Boy channel, about 1/8 of a full sampled voice at volume 15. */
        float psg(int outRate) {
            float amp = vol / 15f * 0.117f;
            switch (cgb) {
                case 1: case 2: {
                    ph += freq / outRate;
                    ph -= Math.floor(ph);
                    double dc = duty == 0 ? 0.125 : duty == 1 ? 0.25 : duty == 2 ? 0.5 : 0.75;
                    return ph < dc ? amp : -amp;
                }
                case 3: {
                    if (wave == null) return 0;
                    ph += freq / outRate;
                    ph -= Math.floor(ph);
                    int smp = wave[(int) (ph * 32) & 31];
                    float q = vol >= 12 ? 1f : vol >= 8 ? 0.75f : vol >= 5 ? 0.5f : vol >= 2 ? 0.25f : 0f;   // the wave channel's coarse volume
                    return (smp - 7.5f) / 7.5f * 0.117f * q;
                }
                default: {
                    ph += freq / outRate;
                    while (ph >= 1) {
                        ph -= 1;
                        int bit = (lfsr ^ (lfsr >> 1)) & 1;
                        lfsr = (lfsr >> 1) | (bit << 14);
                        if (duty == 1) lfsr = (lfsr & ~0x40) | (bit << 6);
                    }
                    return (lfsr & 1) == 0 ? amp : -amp;
                }
            }
        }
    }

    /** gNoiseTable of m4a: the noise register for keys 21 to 80. */
    private static final int[] NOISE = {
        0xD7, 0xD6, 0xD5, 0xD4, 0xC7, 0xC6, 0xC5, 0xC4, 0xB7, 0xB6, 0xB5, 0xB4, 0xA7, 0xA6, 0xA5, 0xA4,
        0x97, 0x96, 0x95, 0x94, 0x87, 0x86, 0x85, 0x84, 0x77, 0x76, 0x75, 0x74, 0x67, 0x66, 0x65, 0x64,
        0x57, 0x56, 0x55, 0x54, 0x47, 0x46, 0x45, 0x44, 0x37, 0x36, 0x35, 0x34, 0x27, 0x26, 0x25, 0x24,
        0x17, 0x16, 0x15, 0x14, 0x07, 0x06, 0x05, 0x04, 0x03, 0x02, 0x01, 0x00};
}
