package app.pocketguide.core.io;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.zip.DataFormatException;
import java.util.zip.Inflater;

/**
 * Reads the palette-indexed PNGs of the GBA decompilations (4 or 8 bits per pixel, colour type 3, or grey 0) as
 * colour indices, not colours: tilesets and sprites keep their real palettes in separate .pal files, and index 0
 * is the transparent colour. Also reads JASC .pal files. Plain Java, testable on the desktop.
 */
public final class Png {
    public final int w, h;
    /** One colour index per pixel, row by row. */
    public final byte[] px;
    /** The palette stored in the PNG as ARGB (may be a placeholder), or null for grey images. */
    public final int[] plte;

    private Png(int w, int h, byte[] px, int[] plte) {
        this.w = w;
        this.h = h;
        this.px = px;
        this.plte = plte;
    }

    public static Png read(byte[] f) throws IOException {
        if (f.length < 8 || (f[1] & 0xFF) != 'P' || (f[2] & 0xFF) != 'N' || (f[3] & 0xFF) != 'G') throw new IOException("Kein PNG");
        int i = 8, w = 0, h = 0, depth = 0, type = 0, interlace = 0;
        int[] plte = null;
        ByteArrayOutputStream idat = new ByteArrayOutputStream();
        while (i + 8 <= f.length) {
            int n = be(f, i);
            String t = new String(f, i + 4, 4, StandardCharsets.US_ASCII);
            int d = i + 8;
            if (t.equals("IHDR")) {
                w = be(f, d);
                h = be(f, d + 4);
                depth = f[d + 8] & 0xFF;
                type = f[d + 9] & 0xFF;
                interlace = f[d + 12] & 0xFF;
            } else if (t.equals("PLTE")) {
                plte = new int[n / 3];
                for (int k = 0; k < plte.length; k++)
                    plte[k] = 0xFF000000 | (f[d + k * 3] & 0xFF) << 16 | (f[d + k * 3 + 1] & 0xFF) << 8 | (f[d + k * 3 + 2] & 0xFF);
            } else if (t.equals("IDAT")) {
                idat.write(f, d, n);
            } else if (t.equals("IEND")) {
                break;
            }
            i = d + n + 4;
        }
        if (interlace != 0 || (type != 3 && type != 0) || depth > 8) throw new IOException("Nicht unterstützt: Typ " + type + ", " + depth + " Bit");
        int stride = (w * depth + 7) / 8;
        byte[] raw = new byte[(stride + 1) * h];
        Inflater inf = new Inflater();
        inf.setInput(idat.toByteArray());
        try {
            int got = 0;
            while (got < raw.length && !inf.finished()) {
                int k = inf.inflate(raw, got, raw.length - got);
                if (k == 0 && (inf.needsInput() || inf.needsDictionary())) break;
                got += k;
            }
        } catch (DataFormatException e) {
            throw new IOException(e);
        } finally {
            inf.end();
        }
        byte[] px = new byte[w * h];
        byte[] prev = new byte[stride], cur = new byte[stride];
        int bpp = Math.max(1, depth / 8);
        for (int y = 0; y < h; y++) {
            int filter = raw[y * (stride + 1)] & 0xFF;
            System.arraycopy(raw, y * (stride + 1) + 1, cur, 0, stride);
            for (int x = 0; x < stride; x++) {
                int a = x >= bpp ? cur[x - bpp] & 0xFF : 0, b = prev[x] & 0xFF, c = x >= bpp ? prev[x - bpp] & 0xFF : 0, v = cur[x] & 0xFF;
                switch (filter) {
                    case 1: v += a; break;
                    case 2: v += b; break;
                    case 3: v += (a + b) >> 1; break;
                    case 4: {
                        int p = a + b - c, pa = Math.abs(p - a), pb = Math.abs(p - b), pc = Math.abs(p - c);
                        v += pa <= pb && pa <= pc ? a : pb <= pc ? b : c;
                        break;
                    }
                    default: break;
                }
                cur[x] = (byte) v;
            }
            for (int x = 0; x < w; x++) {
                int v;
                if (depth == 8) v = cur[x] & 0xFF;
                else {
                    int bit = x * depth, by = cur[bit >> 3] & 0xFF, shift = 8 - depth - (bit & 7);
                    v = (by >> shift) & ((1 << depth) - 1);
                }
                if (type == 0 && depth < 8) v = v * 15 / ((1 << depth) - 1) & 15;   // grey placeholders: the index is the grey level
                px[y * w + x] = (byte) v;
            }
            byte[] t = prev; prev = cur; cur = t;
        }
        return new Png(w, h, px, plte);
    }

    /** A JASC-PAL file ("JASC-PAL", "0100", count, then "r g b" lines) as ARGB colours. */
    public static int[] pal(byte[] f) throws IOException {
        String[] l = new String(f, StandardCharsets.US_ASCII).trim().split("\\s*\\n\\s*");
        if (l.length < 3 || !l[0].trim().equals("JASC-PAL")) throw new IOException("Keine JASC-Palette");
        int n = Integer.parseInt(l[2].trim());
        int[] out = new int[n];
        for (int k = 0; k < n && k + 3 < l.length; k++) {
            String[] c = l[k + 3].trim().split("\\s+");
            out[k] = 0xFF000000 | Integer.parseInt(c[0]) << 16 | Integer.parseInt(c[1]) << 8 | Integer.parseInt(c[2]);
        }
        return out;
    }

    /** ARGB pixels in a palette; index 0 becomes transparent when clear0 is set. */
    public int[] argb(int[] pal, boolean clear0) {
        int[] out = new int[w * h];
        for (int k = 0; k < out.length; k++) {
            int v = px[k] & 0xFF;
            out[k] = clear0 && v == 0 ? 0 : v < pal.length ? pal[v] : 0xFFFF00FF;
        }
        return out;
    }

    private static int be(byte[] b, int i) { return (b[i] & 0xFF) << 24 | (b[i + 1] & 0xFF) << 16 | (b[i + 2] & 0xFF) << 8 | (b[i + 3] & 0xFF); }
}
