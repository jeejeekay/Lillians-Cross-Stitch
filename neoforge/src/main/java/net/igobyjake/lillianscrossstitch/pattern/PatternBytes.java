package net.igobyjake.lillianscrossstitch.pattern;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.zip.DeflaterOutputStream;
import java.util.zip.InflaterInputStream;

/**
 * Packs a pattern into a small block of bytes (and back) for saving on items and sending between
 * client and server. A cloth is mostly empty or runs of one colour, so it squeezes down a lot.
 */
public final class PatternBytes {
    private static final int VERSION = 2;
    /** Nothing sensible unpacks to more than this; a bigger result means bad or hostile data. */
    private static final int MAX_UNPACKED = 1 << 20;

    private PatternBytes() {}

    public static byte[] pack(PatternDraft draft) {
        try {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream(2048);
            try (DataOutputStream out = new DataOutputStream(new DeflaterOutputStream(bytes))) {
                out.writeByte(VERSION);
                out.writeUTF(draft.title);
                out.writeShort(draft.palette.size());
                for (Floss floss : draft.palette) {
                    out.writeUTF(floss.code());
                    out.writeUTF(floss.name());
                    out.writeInt(floss.rgb() | (floss.metallic() ? 0x01000000 : 0));
                }
                out.writeShort(PatternDraft.SIZE);
                out.write(draft.cells);
                out.writeShort(draft.lines.size());
                for (StitchLine line : draft.lines) out.writeLong(line.pack());
            }
            return bytes.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException(e); // writing to memory cannot fail
        }
    }

    /** Unpacks a pattern, fixing anything out of range. Bad data gives a blank cloth instead of an error. */
    public static PatternDraft unpack(byte[] packed) {
        PatternDraft draft = new PatternDraft();
        try (DataInputStream in = new DataInputStream(new Limited(new InflaterInputStream(new ByteArrayInputStream(packed))))) {
            if (in.readUnsignedByte() != VERSION) return draft;
            String title = in.readUTF();
            draft.title = title.length() > PatternDraft.MAX_TITLE_LENGTH ? title.substring(0, PatternDraft.MAX_TITLE_LENGTH) : title;
            int colors = in.readUnsignedShort();
            for (int i = 0; i < colors; i++) {
                String code = in.readUTF(), name = in.readUTF();
                int rgb = in.readInt();
                if (draft.palette.size() < PatternDraft.MAX_COLORS) draft.palette.add(new Floss(code, name, rgb & 0xFFFFFF, (rgb & 0x01000000) != 0));
            }
            int size = in.readUnsignedShort();
            if (size < 1 || size > 1024) return new PatternDraft();
            byte[] cells = new byte[size * size];
            in.readFully(cells);
            int lineCount = in.readUnsignedShort();
            java.util.List<StitchLine> lines = new java.util.ArrayList<>();
            for (int i = 0; i < lineCount; i++) {
                StitchLine line = StitchLine.unpack(in.readLong());
                if (lines.size() < PatternDraft.MAX_LINES) lines.add(line);
            }
            if (size == PatternDraft.SIZE) {
                System.arraycopy(cells, 0, draft.cells, 0, PatternDraft.CELLS);
                draft.lines.addAll(lines);
            } else if (size < PatternDraft.SIZE) {
                draft.placeCentred(cells, size, lines);
            }
            sanitize(draft);
            return draft;
        } catch (IOException | RuntimeException e) {
            return new PatternDraft();
        }
    }

    /** Clears cells and lines that point at colours the palette does not have. */
    public static void sanitize(PatternDraft draft) {
        int colors = draft.palette.size();
        for (int i = 0; i < draft.cells.length; i++) {
            if ((draft.cells[i] & 0xFF) > colors) draft.cells[i] = 0;
        }
        draft.lines.removeIf(line -> !line.isValid(PatternDraft.SIZE, colors));
    }

    /** Stops reading after {@link #MAX_UNPACKED} bytes. */
    private static final class Limited extends java.io.FilterInputStream {
        private int left = MAX_UNPACKED;

        Limited(java.io.InputStream in) {
            super(in);
        }

        @Override
        public int read() throws IOException {
            if (left <= 0) throw new IOException("Pattern data is too big");
            int b = super.read();
            if (b >= 0) left--;
            return b;
        }

        @Override
        public int read(byte[] buffer, int offset, int length) throws IOException {
            if (left <= 0) throw new IOException("Pattern data is too big");
            int n = super.read(buffer, offset, Math.min(length, left));
            if (n > 0) left -= n;
            return n;
        }
    }
}
