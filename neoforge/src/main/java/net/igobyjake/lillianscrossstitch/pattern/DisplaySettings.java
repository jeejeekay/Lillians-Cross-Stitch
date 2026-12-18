package net.igobyjake.lillianscrossstitch.pattern;

/**
 * How a finished piece is shown when framed: how big its stitches are, how much bare cloth is left
 * around the stitching, and how far the frame is moved off the middle of the stitching (in whole
 * cells, so the picture always stays on the cloth's grid).
 */
public record DisplaySettings(int scale, int margin, int dx, int dy) {
    /**
     * Stitch sizes, as how many times bigger than normal (1 = 128 stitches to a block, 0.5 = 256).
     * The number saved on an item is a place in this list, so new sizes only ever go on the end.
     */
    public static final float[] SCALES = { 1F, 1.5F, 2F, 3F, 4F, 0.5F, 0.75F };
    /** The same sizes from smallest stitches to biggest, as places in {@link #SCALES}. */
    private static final int[] ORDER = { 5, 6, 0, 1, 2, 3, 4 };
    public static final int MAX_MARGIN = 16;
    public static final DisplaySettings DEFAULT = new DisplaySettings(0, 1, 0, 0);

    public DisplaySettings {
        scale = Math.max(0, Math.min(SCALES.length - 1, scale));
        margin = Math.max(0, Math.min(MAX_MARGIN, margin));
        dx = Math.max(-PatternDraft.SIZE, Math.min(PatternDraft.SIZE, dx));
        dy = Math.max(-PatternDraft.SIZE, Math.min(PatternDraft.SIZE, dy));
    }

    public float scaleFactor() {
        return SCALES[scale];
    }

    /** Stitches to one block at this size. */
    public float stitchesPerBlock() {
        return StitchRaster.STITCHES_PER_BLOCK / scaleFactor();
    }

    private int orderOf() {
        for (int i = 0; i < ORDER.length; i++) if (ORDER[i] == scale) return i;
        return 0;
    }

    public boolean canShrink() {
        return orderOf() > 0;
    }

    public boolean canGrow() {
        return orderOf() < ORDER.length - 1;
    }

    /** Smaller stitches, so a smaller piece (more stitches to a block). */
    public DisplaySettings smaller() {
        return withScale(ORDER[Math.max(0, orderOf() - 1)]);
    }

    /** Bigger stitches, so a bigger piece. */
    public DisplaySettings bigger() {
        return withScale(ORDER[Math.min(ORDER.length - 1, orderOf() + 1)]);
    }

    public DisplaySettings withScale(int newScale) {
        return new DisplaySettings(newScale, margin, dx, dy);
    }

    public DisplaySettings withMargin(int newMargin) {
        return new DisplaySettings(scale, newMargin, dx, dy);
    }

    public DisplaySettings moved(int byX, int byY) {
        return new DisplaySettings(scale, margin, dx + byX, dy + byY);
    }

    public DisplaySettings centred() {
        return new DisplaySettings(scale, margin, 0, 0);
    }
}
