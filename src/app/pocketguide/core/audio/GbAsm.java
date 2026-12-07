package app.pocketguide.core.audio;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * A tiny assembler for the audio macros of the pret disassemblies (macros/scripts/audio.asm): turns the music and
 * sound-effect sources into the exact bytes the Game Boy sound engine reads. Labels become addresses in one memory.
 */
public final class GbAsm {
    public byte[] mem = new byte[1 << 16];
    public int size;
    public final Map<String, Integer> labels = new HashMap<String, Integer>();
    /** The four-bit wave shapes of channel 3 (audio/wave_samples.asm), 32 samples each. */
    public final List<int[]> waves = new ArrayList<int[]>();
    private final List<Object[]> fixups = new ArrayList<Object[]>();   // {position, label, file}
    private String scope = "", file = "";
    private int numChannels;
    /** Address of a lone sound_ret byte, used to silence the wave channel during cries. */
    public final int retByte;

    private static final String[] NOTES = {"C_", "C#", "D_", "D#", "E_", "F_", "F#", "G_", "G#", "A_", "A#", "B_"};
    private static final Pattern LABEL = Pattern.compile("^([A-Za-z_][\\w]*(?:\\.[\\w]+)?|\\.[\\w]+)(::?)\\s*(.*)$");

    /** The game being assembled for IF DEF(_RED) blocks: RED, BLUE or YELLOW. */
    public final String game;
    private final java.util.ArrayDeque<Boolean> cond = new java.util.ArrayDeque<Boolean>();

    /** The Gold/Silver/Crystal dialect (pret/pokecrystal macros/scripts/audio.asm): other command bytes, rest is note 0. */
    public final boolean gen2;

    public GbAsm() { this("RED"); }

    public GbAsm(String game) { this(game, false); }

    public GbAsm(String game, boolean gen2) {
        this.game = game;
        this.gen2 = gen2;
        retByte = size;
        mem[size++] = (byte) 0xFF;
    }

    /** Assembles one source file. Unknown directives are an error, so a change in pret cannot go unnoticed. */
    public void add(String name, String text) {
        file = name;
        scope = "";
        if (name.endsWith("wave_samples.asm")) { waves(text); return; }
        for (String raw : text.split("\n")) {
            String l = raw;
            int sc = l.indexOf(';');
            if (sc >= 0) l = l.substring(0, sc);
            l = l.trim();
            if (l.isEmpty()) continue;
            if (l.startsWith("IF ")) {
                Matcher d = Pattern.compile("IF\\s+DEF\\(_(\\w+)\\)").matcher(l);
                cond.push(d.find() && d.group(1).equals(game));
                continue;
            }
            if (l.equals("ELSE")) { cond.push(!cond.pop()); continue; }
            if (l.equals("ENDC")) { cond.pop(); continue; }
            if (cond.contains(Boolean.FALSE)) continue;
            if (l.startsWith(".") && l.matches("\\.[\\w]+")) { labels.put(scope + l, size); continue; }
            Matcher m = LABEL.matcher(l);
            if (m.matches() && (raw.charAt(0) != ' ' && raw.charAt(0) != '\t')) {
                String lab = m.group(1);
                if (lab.startsWith(".")) lab = scope + lab; else scope = lab.contains(".") ? lab.substring(0, lab.indexOf('.')) : lab;
                labels.put(lab, size);
                l = m.group(3).trim();
                if (l.isEmpty()) continue;
            }
            op(l);
        }
    }

    private void waves(String text) {
        boolean five = false;   // wave 5 is whatever bytes follow in ROM; pret lists them as a comment (audio 1 first)
        for (String raw : text.split("\n")) {
            String l = raw.trim();
            if (l.startsWith(".wave5")) five = true;
            if (five && waves.size() == 5 && l.startsWith(";")) l = l.substring(1).trim();
            if (!l.startsWith("dn ")) continue;
            String[] a = l.substring(3).split(",");
            int[] w = new int[a.length];
            for (int i = 0; i < a.length; i++) w[i] = Integer.parseInt(a[i].trim());
            waves.add(w);
        }
    }

    /** Resolves the label references. Call once after all files. */
    public void link() {
        for (Object[] f : fixups) {
            Integer a = labels.get((String) f[1]);
            if (a == null) throw new IllegalStateException("unbekanntes Label " + f[1] + " in " + f[2]);
            int p = (Integer) f[0];
            mem[p] = (byte) (a & 0xFF);
            mem[p + 1] = (byte) (a >> 8);
        }
        fixups.clear();
    }

    public int addr(String label) {
        Integer a = labels.get(label);
        return a == null ? -1 : a;
    }

    private void b(int v) {
        if (size + 4 >= mem.length) mem = java.util.Arrays.copyOf(mem, mem.length * 2);
        mem[size++] = (byte) v;
    }

    private void dn(int hi, int lo) { b(((hi & 0xF) << 4) | (lo & 0xF)); }

    private void w(int v) { b(v & 0xFF); b((v >> 8) & 0xFF); }

    private void ref(String label) {
        String full = label.startsWith(".") ? scope + label : label;
        fixups.add(new Object[]{size, full, file});
        w(0);
    }

    private static int signed(int v) { return v < 0 ? 0x8 | -v : v; }

    private void op(String l) {
        int sp = l.indexOf(' ');
        String name = sp < 0 ? l : l.substring(0, sp);
        String[] a = sp < 0 ? new String[0] : l.substring(sp + 1).split(",");
        for (int i = 0; i < a.length; i++) a[i] = a[i].trim();
        if (gen2) { op2(name, a, l); return; }
        switch (name) {
            case "channel_count": numChannels = n(a[0]) - 1; break;
            case "channel": dn(numChannels << 2, n(a[0]) - 1); ref(a[1]); numChannels = 0; break;
            case "pitch_sweep": b(0x10); dn(n(a[0]), signed(n(a[1]))); break;
            case "square_note": b(0x20 | n(a[0])); dn(n(a[1]), signed(n(a[2]))); w(n(a[3])); break;
            case "noise_note": b(0x20 | n(a[0])); dn(n(a[1]), signed(n(a[2]))); b(n(a[3])); break;
            case "note": dn(n(a[0]), n(a[1]) - 1); break;
            case "drum_note": b(0xB0 | (n(a[1]) - 1)); b(n(a[0])); break;
            case "drum_note_short": dn(n(a[0]), n(a[1]) - 1); break;
            case "rest": b(0xC0 | (n(a[0]) - 1)); break;
            case "note_type": b(0xD0 | n(a[0])); dn(n(a[1]), signed(n(a[2]))); break;
            case "drum_speed": b(0xD0 | n(a[0])); break;
            case "octave": b(0xE0 | (8 - n(a[0]))); break;
            case "toggle_perfect_pitch": b(0xE8); break;
            case "vibrato": b(0xEA); b(n(a[0])); dn(n(a[1]), n(a[2])); break;
            case "pitch_slide": b(0xEB); b(n(a[0]) - 1); dn(8 - n(a[1]), n(a[2])); break;
            case "duty_cycle": b(0xEC); b(n(a[0])); break;
            case "tempo": b(0xED); b(n(a[0]) >> 8); b(n(a[0]) & 0xFF); break;
            case "stereo_panning": b(0xEE); dn(n(a[0]), n(a[1])); break;
            case "unknownmusic0xef": b(0xEF); b(n(a[0])); break;
            case "volume": b(0xF0); dn(n(a[0]), n(a[1])); break;
            case "execute_music": b(0xF8); break;
            case "duty_cycle_pattern": b(0xFC); b(n(a[0]) << 6 | n(a[1]) << 4 | n(a[2]) << 2 | n(a[3])); break;
            case "sound_call": b(0xFD); ref(a[0]); break;
            case "sound_loop": b(0xFE); b(n(a[0])); ref(a[1]); break;
            case "sound_ret": b(0xFF); break;
            case "db": for (String x : a) b(n(x)); break;
            case "dw": for (String x : a) w(n(x)); break;
            case "dbw": b(n(a[0])); w(n(a[1])); break;
            case "table_width": case "assert_table_length": case "ASSERT": case "assert": case "SECTION": case "INCLUDE":
            case "DEF": case "const_def": case "const": case "list_start": case "li":
                break;
            default:
                throw new IllegalStateException("unbekannte Anweisung '" + l + "' in " + file);
        }
    }

    /** A pitch in the Gold/Silver/Crystal tables: C_ is 1 (0 is the rest), drum instruments are plain numbers. */
    private static int pitch2(String s) {
        for (int i = 0; i < NOTES.length; i++) if (NOTES[i].equals(s.trim())) return i + 1;
        return n(s);
    }

    private static boolean isLabel(String s) { return s.matches("\\.?[A-Za-z_][\\w.]*") && !s.matches("[A-G][_#]"); }

    /** Envelope nibbles: a negative change is written as %1000 | -change. */
    private static int env(String vol, String change) { int c = n(change); return ((n(vol) & 0xF) << 4) | (c < 0 ? 0x8 | -c : c & 0xF); }

    private void op2(String name, String[] a, String l) {
        switch (name) {
            case "channel_count": numChannels = n(a[0]) - 1; break;
            case "channel": dn(numChannels << 2, n(a[0]) - 1); ref(a[1]); numChannels = 0; break;
            case "note": case "drum_note": dn(pitch2(a[0]), n(a[1]) - 1); break;
            case "rest": dn(0, n(a[0]) - 1); break;
            case "square_note": b(n(a[0])); b(env(a[1], a[2])); w(n(a[3])); break;
            case "noise_note": b(n(a[0])); b(env(a[1], a[2])); b(n(a[3])); break;
            case "octave": b(0xD0 + 8 - n(a[0])); break;
            case "note_type": b(0xD8); b(n(a[0])); if (a.length >= 3) b(env(a[1], a[2])); break;
            case "drum_speed": b(0xD8); b(n(a[0])); break;
            case "transpose": b(0xD9); dn(n(a[0]), n(a[1])); break;
            case "tempo": b(0xDA); b((n(a[0]) >> 8) & 0xFF); b(n(a[0]) & 0xFF); break;
            case "duty_cycle": b(0xDB); b(n(a[0])); break;
            case "volume_envelope": b(0xDC); b(env(a[0], a[1])); break;
            case "pitch_sweep": b(0xDD); b(env(a[0], a[1])); break;
            case "duty_cycle_pattern": b(0xDE); b(n(a[0]) << 6 | n(a[1]) << 4 | n(a[2]) << 2 | n(a[3])); break;
            case "toggle_sfx": b(0xDF); break;
            case "pitch_slide": b(0xE0); b(n(a[0]) - 1); dn(8 - n(a[1]), pitch2(a[2]) % 12); break;
            case "vibrato": b(0xE1); b(n(a[0])); if (a.length > 2) dn(n(a[1]), n(a[2])); else b(n(a[1])); break;
            case "toggle_noise": b(0xE3); if (a.length > 0 && !a[0].isEmpty()) b(n(a[0])); break;
            case "force_stereo_panning": b(0xE4); dn(n(a[0]) != 0 ? 15 : 0, n(a[1]) != 0 ? 15 : 0); break;
            case "volume": b(0xE5); if (a.length > 1) dn(n(a[0]), n(a[1])); else b(n(a[0])); break;
            case "pitch_offset": b(0xE6); b((n(a[0]) >> 8) & 0xFF); b(n(a[0]) & 0xFF); break;
            case "tempo_relative": b(0xE9); b(n(a[0])); break;
            case "stereo_panning": b(0xEF); dn(n(a[0]) != 0 ? 15 : 0, n(a[1]) != 0 ? 15 : 0); break;
            case "sfx_toggle_noise": b(0xF0); if (a.length > 0 && !a[0].isEmpty()) b(n(a[0])); break;
            case "set_condition": b(0xFA); b(n(a[0])); break;
            case "sound_jump_if": b(0xFB); b(n(a[0])); ref(a[1]); break;
            case "sound_jump": b(0xFC); ref(a[0]); break;
            case "sound_loop": b(0xFD); b(n(a[0])); ref(a[1]); break;
            case "sound_call": b(0xFE); ref(a[0]); break;
            case "sound_ret": b(0xFF); break;
            case "db": for (String x : a) b(n(x)); break;
            case "dw": for (String x : a) { if (isLabel(x)) ref(x); else w(n(x)); } break;
            case "table_width": case "assert_table_length": case "ASSERT": case "assert": case "SECTION": case "INCLUDE":
            case "DEF": case "const_def": case "const": case "list_start": case "li":
                break;
            default:
                throw new IllegalStateException("unbekannte Anweisung '" + l + "' in " + file);
        }
    }

    private static int n(String s) {
        s = s.trim();
        if (s.equals("TRUE")) return 1;
        if (s.equals("FALSE")) return 0;
        for (int i = 0; i < NOTES.length; i++) if (NOTES[i].equals(s)) return i;
        boolean neg = s.startsWith("-");
        if (neg) s = s.substring(1).trim();
        int v;
        if (s.startsWith("$")) v = Integer.parseInt(s.substring(1), 16);
        else if (s.startsWith("%")) v = Integer.parseInt(s.substring(1), 2);
        else v = Integer.parseInt(s);
        return neg ? -v : v;
    }
}
