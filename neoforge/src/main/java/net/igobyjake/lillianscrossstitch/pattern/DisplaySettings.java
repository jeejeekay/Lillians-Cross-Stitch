package net.igobyjake.lillianscrossstitch.pattern;

/**
 * How a finished piece is shown when framed: how big its stitches are, how much bare cloth is left
 * around the stitching, and how far the frame is moved off the middle of the stitching (in whole
 * cells, so the picture always stays on the cloth's grid).
 */
public record DisplaySettings(int scale, int margin, int dx, int dy) {
    /** Stitch sizes to choose from. 1 is the normal size: 128 stitches to a block. */
    public static final float[] SCALES = { 1F, 1.5F, 2F, 3F, 4F };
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
        return PatternDraft.SIZE / scaleFactor();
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
