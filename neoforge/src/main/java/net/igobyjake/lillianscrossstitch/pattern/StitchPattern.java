package net.igobyjake.lillianscrossstitch.pattern;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.List;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * A finished, unchangeable copy of a pattern: what the "pattern" data component on hoops, cross
 * stitch items and hung pieces holds. It is kept packed small ({@link PatternBytes}); two patterns
 * with the same contents are equal, so identical copies stack and share one texture.
 */
public final class StitchPattern {
    /**
     * Packed patterns are a few hundred bytes to a few tens of KB (the worst, every cell a different
     * colour in no order, is about 80 KB). Anything bigger than this is refused.
     */
    public static final int MAX_PACKED = 262144;
    /** The most the hoop screen sends to the server (NeoForge splits big packets, so this is just a sanity limit). */
    public static final int MAX_SENDABLE = MAX_PACKED;

    public static final StitchPattern EMPTY = fromDraft(new PatternDraft());

    private static final Codec<byte[]> BYTES_CODEC = Codec.BYTE_BUFFER.xmap(buffer -> {
        ByteBuffer copy = buffer.duplicate();
        byte[] bytes = new byte[copy.remaining()];
        copy.get(bytes);
        return bytes;
    }, ByteBuffer::wrap);

    private static final Codec<StitchPattern> PACKED_CODEC = RecordCodecBuilder.create(i -> i.group(
            BYTES_CODEC.fieldOf("data").forGetter(p -> p.packed)).apply(i, StitchPattern::fromBytes));

    // Pieces made before the cloth grew from 64 to 128 cells were saved field by field. They are read
    // (and put in the middle of the bigger cloth); everything is written the new way.
    private static final Codec<Floss> OLD_FLOSS_CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.fieldOf("code").forGetter(Floss::code),
            Codec.STRING.optionalFieldOf("name", "").forGetter(Floss::name),
            Codec.INT.fieldOf("rgb").forGetter(Floss::rgb)).apply(i, (code, name, rgb) -> new Floss(code, name, rgb)));

    private static final Codec<StitchPattern> OLD_CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.optionalFieldOf("title", "").forGetter(p -> p.title),
            OLD_FLOSS_CODEC.listOf().optionalFieldOf("palette", List.of()).forGetter(p -> List.of()),
            BYTES_CODEC.optionalFieldOf("cells", new byte[0]).forGetter(p -> new byte[0]),
            Codec.LONG.xmap(StitchLine::unpack, StitchLine::pack).listOf().optionalFieldOf("lines", List.of()).forGetter(p -> List.of()))
            .apply(i, StitchPattern::fromOldSave));

    public static final Codec<StitchPattern> CODEC = Codec.withAlternative(PACKED_CODEC, OLD_CODEC);

    public static final StreamCodec<ByteBuf, StitchPattern> STREAM_CODEC = ByteBufCodecs.byteArray(MAX_PACKED).map(StitchPattern::fromBytes, p -> p.packed);

    private final byte[] packed;
    private final int hash;
    private final String title;
    private final int stitches;
    private final int colors;
    private final int lines;

    private StitchPattern(PatternDraft tidy) {
        this.packed = PatternBytes.pack(tidy);
        this.hash = Arrays.hashCode(packed);
        this.title = tidy.title;
        this.stitches = tidy.stitchCount();
        this.colors = tidy.palette.size();
        this.lines = tidy.lines.size();
    }

    /** From data that came from a save file or another player: unpacked, checked and packed again, so equal patterns always have equal bytes. */
    private static StitchPattern fromBytes(byte[] bytes) {
        return fromDraft(PatternBytes.unpack(bytes));
    }

    private static StitchPattern fromOldSave(String title, List<Floss> palette, byte[] cells, List<StitchLine> lines) {
        PatternDraft draft = new PatternDraft();
        draft.title = title.length() > PatternDraft.MAX_TITLE_LENGTH ? title.substring(0, PatternDraft.MAX_TITLE_LENGTH) : title;
        for (Floss floss : palette) {
            if (draft.palette.size() < PatternDraft.MAX_COLORS) draft.palette.add(floss);
        }
        draft.placeCentred(cells, 64, lines);
        PatternBytes.sanitize(draft);
        return fromDraft(draft);
    }

    public static StitchPattern fromDraft(PatternDraft source) {
        PatternDraft draft = source.copy();
        draft.title = draft.title.trim();
        draft.compact();
        return new StitchPattern(draft);
    }

    public PatternDraft toDraft() {
        return PatternBytes.unpack(packed);
    }

    /** How many bytes this pattern takes when sent or saved. */
    public int packedSize() {
        return packed.length;
    }

    public String title() {
        return title;
    }

    public int colorCount() {
        return colors;
    }

    public int lineCount() {
        return lines;
    }

    public int stitchCount() {
        return stitches;
    }

    public boolean isBlank() {
        return stitches == 0 && lines == 0;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        return o instanceof StitchPattern other && hash == other.hash && Arrays.equals(packed, other.packed);
    }

    @Override
    public int hashCode() {
        return hash;
    }

    @Override
    public String toString() {
        return "StitchPattern[" + title + ", " + stitches + " stitches]";
    }
}
