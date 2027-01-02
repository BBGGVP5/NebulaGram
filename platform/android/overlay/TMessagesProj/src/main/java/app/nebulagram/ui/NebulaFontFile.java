package app.nebulagram.ui;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/** Bounded sfnt/TTC reader shared by the document importer and regression tests. */
public final class NebulaFontFile {
    public static final int LIMIT = 31 * 1024 * 1024;
    private static final int TTC_TAG = 0x74746366; // "ttcf"

    private NebulaFontFile() { }

    public static byte[] read(InputStream input) throws IOException {
        if (input == null) throw new IOException("Missing font");
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        int count;
        while ((count = input.read(buffer)) != -1) {
            if (out.size() + count > LIMIT) throw new IOException("Font exceeds 31 MiB");
            out.write(buffer, 0, count);
        }
        byte[] data = out.toByteArray();
        validate(data);
        return data;
    }

    public static void validate(byte[] data) throws IOException {
        if (data.length < 12 || data.length > LIMIT) throw new IOException("Invalid font size");
        ByteBuffer b = ByteBuffer.wrap(data).order(ByteOrder.BIG_ENDIAN);
        int format = b.getInt(0);
        if (format == TTC_TAG) {
            if (data.length < 16) throw new IOException("Invalid TTC header");
            int numFonts = b.getInt(8);
            if (numFonts < 1 || numFonts > 256) throw new IOException("Invalid TTC font count");
            long headerEnd = 12L + numFonts * 4L;
            if (headerEnd > data.length) throw new IOException("Truncated TTC offset table");
            long firstOffset = b.getInt(12) & 0xffffffffL;
            if (firstOffset < headerEnd || firstOffset + 12L > data.length) {
                throw new IOException("Invalid TTC font offset");
            }
            validateSfnt(data, b, (int) firstOffset, (int) headerEnd);
            return;
        }
        validateSfnt(data, b, 0, -1);
    }

    private static void validateSfnt(byte[] data, ByteBuffer b, int headerOffset, int minTableOffset) throws IOException {
        int format = b.getInt(headerOffset);
        if (format != 0x00010000 && format != 0x4f54544f && format != 0x74727565) {
            throw new IOException("Expected TTF, OTF or TTC");
        }
        int tables = b.getShort(headerOffset + 4) & 0xffff;
        long directory = (long) headerOffset + 12L + tables * 16L;
        if (tables == 0 || tables > 256 || directory > data.length) {
            throw new IOException("Invalid font directory");
        }
        long floor = minTableOffset >= 0 ? minTableOffset : directory;
        boolean cmap = false, head = false;
        for (int i = 0; i < tables; i++) {
            b.position(headerOffset + 12 + i * 16);
            int tag = b.getInt(); b.getInt();
            long offset = b.getInt() & 0xffffffffL, length = b.getInt() & 0xffffffffL;
            if (offset < floor || offset + length > data.length) {
                throw new IOException("Invalid font table");
            }
            cmap |= tag == 0x636d6170 && length > 0;
            head |= tag == 0x68656164 && length >= 54;
        }
        if (!cmap || !head) throw new IOException("Missing required font tables");
    }

    /** Read typographic family, falling back to the legacy family name. Never use names as paths. */
    static final class Axis {
        final String tag;
        final float min, normal, max;
        Axis(String tag, float min, float normal, float max) {
            this.tag = tag;
            this.min = min;
            this.normal = normal;
            this.max = max;
        }
    }

    /** Read the first face's OpenType variation bounds. Treat malformed optional tables as absent. */
    static java.util.List<Axis> axes(byte[] data) {
        java.util.List<Axis> result = new java.util.ArrayList<>();
        if (data == null || data.length < 16) return result;
        ByteBuffer b = ByteBuffer.wrap(data).order(ByteOrder.BIG_ENDIAN);
        int face = b.getInt(0) == TTC_TAG ? b.getInt(12) : 0;
        if (face < 0 || face > data.length - 12) return result;
        int tables = b.getShort(face + 4) & 0xffff;
        if (tables > (data.length - face - 12) / 16) return result;
        for (int i = 0; i < tables; i++) {
            int record = face + 12 + i * 16;
            if (b.getInt(record) != 0x66766172) continue; // fvar
            int base = b.getInt(record + 8), length = b.getInt(record + 12);
            if (base < 0 || length < 16 || base > data.length - length || b.getShort(base) != 1) break;
            int first = b.getShort(base + 4) & 0xffff;
            int count = b.getShort(base + 8) & 0xffff, stride = b.getShort(base + 10) & 0xffff;
            if (first < 16 || stride < 20 || count > 64 || first + count * stride > length) break;
            for (int j = 0; j < count; j++) {
                int offset = base + first + j * stride;
                String tag = new String(data, offset, 4, java.nio.charset.StandardCharsets.US_ASCII);
                float min = b.getInt(offset + 4) / 65536f;
                float normal = b.getInt(offset + 8) / 65536f;
                float max = b.getInt(offset + 12) / 65536f;
                if (min <= normal && normal <= max && min < max && tag.matches("[a-zA-Z0-9 ]{4}")) {
                    result.add(new Axis(tag, min, normal, max));
                }
            }
            break;
        }
        return result;
    }

    static String family(byte[] data) {
        if (data == null || data.length < 16) return null;
        ByteBuffer b = ByteBuffer.wrap(data).order(ByteOrder.BIG_ENDIAN);
        int headerOffset = 0;
        if (b.getInt(0) == TTC_TAG) {
            long first = b.getInt(12) & 0xffffffffL;
            if (first + 12L > data.length) return null;
            headerOffset = (int) first;
        }
        int tables = b.getShort(headerOffset + 4) & 0xffff;
        for (int i = 0; i < tables; i++) {
            int record = headerOffset + 12 + 16 * i;
            if (record + 16 > data.length) return null;
            if (b.getInt(record) != 0x6e616d65) continue;
            // validate() has checked the bounds of each top-level table.
            int start = b.getInt(record + 8), length = b.getInt(record + 12);
            if (length < 6 || start < 0 || start + length > data.length) return null;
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
