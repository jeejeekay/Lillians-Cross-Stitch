package net.igobyjake.lillianscrossstitch.pattern;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * A finished, unchangeable copy of a pattern: what the "pattern" data component on hoops, cross
 * stitch items and hung pieces holds. Two patterns with the same contents are equal, so identical
 * copies stack and share one texture.
 */
public final class StitchPattern {
    public static final StitchPattern EMPTY = new StitchPattern("", List.of(), new byte[PatternDraft.CELLS], List.of());

    private static final Codec<Floss> FLOSS_CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.fieldOf("code").forGetter(Floss::code),
            Codec.STRING.optionalFieldOf("name", "").forGetter(Floss::name),
            Codec.INT.fieldOf("rgb").forGetter(Floss::rgb)).apply(i, Floss::new));

    private static final Codec<byte[]> CELLS_CODEC = Codec.BYTE_BUFFER.xmap(buffer -> {
        ByteBuffer copy = buffer.duplicate();
        byte[] bytes = new byte[copy.remaining()];
        copy.get(bytes);
        return bytes;
    }, ByteBuffer::wrap);

    public static final Codec<StitchPattern> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.optionalFieldOf("title", "").forGetter(p -> p.title),
            FLOSS_CODEC.listOf().optionalFieldOf("palette", List.of()).forGetter(p -> p.palette),
            CELLS_CODEC.optionalFieldOf("cells", new byte[0]).forGetter(p -> p.cells),
            Codec.LONG.xmap(StitchLine::unpack, StitchLine::pack).listOf().optionalFieldOf("lines", List.of()).forGetter(p -> p.lines))
            .apply(i, StitchPattern::sanitized));

    private static final StreamCodec<ByteBuf, Floss> FLOSS_STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.stringUtf8(Floss.MAX_CODE_LENGTH), Floss::code,
            ByteBufCodecs.stringUtf8(Floss.MAX_NAME_LENGTH), Floss::name,
            ByteBufCodecs.INT, Floss::rgb,
            Floss::new);

    public static final StreamCodec<ByteBuf, StitchPattern> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.stringUtf8(PatternDraft.MAX_TITLE_LENGTH), p -> p.title,
            FLOSS_STREAM_CODEC.apply(ByteBufCodecs.list(PatternDraft.MAX_COLORS)), p -> p.palette,
            ByteBufCodecs.byteArray(PatternDraft.CELLS), p -> p.cells,
            ByteBufCodecs.VAR_LONG.map(StitchLine::unpack, StitchLine::pack).apply(ByteBufCodecs.list(PatternDraft.MAX_LINES)), p -> p.lines,
            StitchPattern::sanitized);

    private final String title;
    private final List<Floss> palette;
    private final byte[] cells;
    private final List<StitchLine> lines;
    private final int hash;

    private StitchPattern(String title, List<Floss> palette, byte[] cells, List<StitchLine> lines) {
        this.title = title;
        this.palette = palette;
        this.cells = cells;
        this.lines = lines;
        this.hash = 31 * (31 * (31 * title.hashCode() + palette.hashCode()) + Arrays.hashCode(cells)) + lines.hashCode();
    }

    /** Builds a pattern from data that came from a save file or another player, fixing anything out of range. */
    private static StitchPattern sanitized(String title, List<Floss> palette, byte[] cells, List<StitchLine> lines) {
        if (title.length() > PatternDraft.MAX_TITLE_LENGTH) title = title.substring(0, PatternDraft.MAX_TITLE_LENGTH);
        List<Floss> safePalette = palette.size() > PatternDraft.MAX_COLORS ? List.copyOf(palette.subList(0, PatternDraft.MAX_COLORS)) : List.copyOf(palette);
        byte[] safeCells = Arrays.copyOf(cells, PatternDraft.CELLS);
        for (int i = 0; i < safeCells.length; i++) {
            if ((safeCells[i] & 0xFF) > safePalette.size()) safeCells[i] = 0;
        }
        List<StitchLine> safeLines = new ArrayList<>();
        for (StitchLine line : lines) {
            if (safeLines.size() >= PatternDraft.MAX_LINES) break;
            if (line.isValid(PatternDraft.SIZE, safePalette.size())) safeLines.add(line);
        }
        return new StitchPattern(title, safePalette, safeCells, List.copyOf(safeLines));
    }

    public static StitchPattern fromDraft(PatternDraft source) {
        PatternDraft draft = source.copy();
        draft.compact();
        return sanitized(draft.title.trim(), draft.palette, draft.cells, draft.lines);
    }

    public PatternDraft toDraft() {
        PatternDraft draft = new PatternDraft();
        draft.title = title;
        draft.palette.addAll(palette);
        System.arraycopy(cells, 0, draft.cells, 0, PatternDraft.CELLS);
        draft.lines.addAll(lines);
        return draft;
    }

    public String title() {
        return title;
    }

    public int colorCount() {
        return palette.size();
    }

    public int lineCount() {
        return lines.size();
    }

    public int stitchCount() {
        int n = 0;
        for (byte b : cells) if (b != 0) n++;
        return n;
    }

    public boolean isBlank() {
        if (!lines.isEmpty()) return false;
        for (byte b : cells) if (b != 0) return false;
        return true;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        return o instanceof StitchPattern other && hash == other.hash && title.equals(other.title) && palette.equals(other.palette)
                && Arrays.equals(cells, other.cells) && lines.equals(other.lines);
    }

    @Override
    public int hashCode() {
        return hash;
    }

    @Override
    public String toString() {
        return "StitchPattern[" + title + ", " + stitchCount() + " stitches]";
    }
}
