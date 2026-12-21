package app.nebulagram.ui;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/** Bounded sfnt reader shared by the document importer and regression tests. */
public final class NebulaFontFile {
    public static final int LIMIT = 8 * 1024 * 1024;
    private NebulaFontFile() { }
    public static byte[] read(InputStream input) throws IOException {
        if (input == null) throw new IOException("Missing font");
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        int count;
        while ((count = input.read(buffer)) != -1) {
            if (out.size() + count > LIMIT) throw new IOException("Font exceeds 8 MiB");
            out.write(buffer, 0, count);
        }
        byte[] data = out.toByteArray();
        validate(data);
        return data;
    }
    public static void validate(byte[] data) throws IOException {
        if (data.length < 12 || data.length > LIMIT) throw new IOException("Invalid font size");
        ByteBuffer b = ByteBuffer.wrap(data).order(ByteOrder.BIG_ENDIAN);
        int format = b.getInt();
        if (format != 0x00010000 && format != 0x4f54544f && format != 0x74727565)
            throw new IOException("Expected TTF or OTF");
        int tables = b.getShort() & 0xffff;
        int directory = 12 + tables * 16;
        if (tables == 0 || tables > 256 || directory > data.length) throw new IOException("Invalid font directory");
        boolean cmap = false, head = false;
        for (int i = 0; i < tables; i++) {
            b.position(12 + i * 16);
            int tag = b.getInt(); b.getInt();
            long offset = b.getInt() & 0xffffffffL, length = b.getInt() & 0xffffffffL;
            if (offset < directory || offset + length > data.length) throw new IOException("Invalid font table");
            cmap |= tag == 0x636d6170 && length > 0;
            head |= tag == 0x68656164 && length >= 54;
        }
        if (!cmap || !head) throw new IOException("Missing required font tables");
    }

    /** Read typographic family, falling back to the legacy family name. Never use names as paths. */
    static String family(byte[] data) {
        ByteBuffer b = ByteBuffer.wrap(data).order(ByteOrder.BIG_ENDIAN);
        int tables = b.getShort(4) & 0xffff;
        for (int i = 0; i < tables; i++) {
            int record = 12 + 16 * i;
            if (b.getInt(record) != 0x6e616d65) continue;
            // read() has validated the bounds of each top-level table.
            int start = b.getInt(record + 8), length = b.getInt(record + 12);
            if (length < 6) return null;
            int count = b.getShort(start + 2) & 0xffff;
            int storage = b.getShort(start + 4) & 0xffff;
            if (6 + 12 * count > storage || storage > length) return null;
            String best = null;
            int score = 0;
            for (int j = 0; j < count; j++) {
                int pos = start + 6 + 12 * j;
                int platform = b.getShort(pos), id = b.getShort(pos + 6);
                if ((platform != 0 && platform != 3) || (id != 16 && id != 1)) continue;
                int rank = (id == 16 ? 3 : 1) + (b.getShort(pos + 4) == 0x409 ? 1 : 0);
                if (rank <= score) continue;
                int size = b.getShort(pos + 8) & 0xffff;
                int offset = storage + (b.getShort(pos + 10) & 0xffff);
                if (size == 0 || size > 256 || size % 2 != 0 || offset + size > length) continue;
                String name = new String(data, start + offset, size, java.nio.charset.StandardCharsets.UTF_16BE)
                        .replaceAll("[\\p{Cntrl}\\p{Cf}]", "").trim();
                if (!name.isEmpty()) {
                    best = name;
                    score = rank;
                }
            }
            return best;
        }
        return null;
    }
}
