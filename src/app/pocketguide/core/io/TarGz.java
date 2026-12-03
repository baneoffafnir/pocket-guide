package app.pocketguide.core.io;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.zip.GZIPInputStream;

/** Reads the entries of a .tar.gz (GitHub's source archives) one after another. */
public final class TarGz {
    public interface Visitor {
        /** path without the archive's top folder; return true to receive the content. */
        boolean want(String path);

        void file(String path, byte[] data) throws IOException;
    }

    private TarGz() {}

    public static void read(InputStream raw, Visitor v) throws IOException {
        InputStream in = new GZIPInputStream(raw, 65536);
        byte[] hdr = new byte[512];
        String longName = null;
        while (true) {
            if (!full(in, hdr)) return;
            boolean empty = true;
            for (byte b : hdr) if (b != 0) { empty = false; break; }
            if (empty) return;
            String name = str(hdr, 0, 100);
            String prefix = str(hdr, 345, 155);
            if (!prefix.isEmpty()) name = prefix + "/" + name;
            long size = Long.parseLong(("0" + str(hdr, 124, 12).trim()).replaceAll("[^0-7]", ""), 8);
            char type = (char) hdr[156];
            if (longName != null) { name = longName; longName = null; }
            long padded = (size + 511) / 512 * 512;
            if (type == 'L') {
                byte[] b = take(in, size);
                skip(in, padded - size);
                longName = new String(b, "UTF-8").replace("\0", "");
                continue;
            }
            int slash = name.indexOf('/');
            String path = slash >= 0 ? name.substring(slash + 1) : name;
            if ((type == '0' || type == 0) && v.want(path)) {
                byte[] b = take(in, size);
                skip(in, padded - size);
                v.file(path, b);
            } else {
                skip(in, padded);
            }
        }
    }

    private static String str(byte[] b, int off, int len) {
        int end = off;
        while (end < off + len && b[end] != 0) end++;
        try { return new String(b, off, end - off, "UTF-8"); } catch (IOException e) { return ""; }
    }

    private static boolean full(InputStream in, byte[] b) throws IOException {
        int n = 0;
        while (n < b.length) {
            int r = in.read(b, n, b.length - n);
            if (r < 0) return false;
            n += r;
        }
        return true;
    }

    private static byte[] take(InputStream in, long size) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream((int) size);
        byte[] buf = new byte[16384];
        long left = size;
        while (left > 0) {
            int r = in.read(buf, 0, (int) Math.min(buf.length, left));
            if (r < 0) throw new IOException("Archiv endet zu früh");
            out.write(buf, 0, r);
            left -= r;
        }
        return out.toByteArray();
    }

    private static void skip(InputStream in, long n) throws IOException {
        byte[] buf = new byte[16384];
        while (n > 0) {
            int r = in.read(buf, 0, (int) Math.min(buf.length, n));
            if (r < 0) return;
            n -= r;
        }
    }
}
