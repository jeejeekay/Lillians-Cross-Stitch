package net.igobyjake.lillianscrossstitch.pattern;

/**
 * One embroidery (backstitch) line. The ends sit on the corners between cells, so coordinates run
 * from 0 to the cloth size inclusive. {@code color} is an index into the pattern's palette.
 */
public record StitchLine(int x1, int y1, int x2, int y2, int color) {
    public long pack() {
        return (x1 & 0xFFL) | (y1 & 0xFFL) << 8 | (x2 & 0xFFL) << 16 | (y2 & 0xFFL) << 24 | (color & 0xFFL) << 32;
    }

    public static StitchLine unpack(long v) {
        return new StitchLine((int) (v & 0xFF), (int) (v >> 8 & 0xFF), (int) (v >> 16 & 0xFF), (int) (v >> 24 & 0xFF), (int) (v >> 32 & 0xFF));
    }

    public boolean isValid(int size, int paletteSize) {
        return x1 >= 0 && y1 >= 0 && x2 >= 0 && y2 >= 0 && x1 <= size && y1 <= size && x2 <= size && y2 <= size
                && color >= 0 && color < paletteSize && (x1 != x2 || y1 != y2);
    }

    /** Squared distance from a point (in cell units) to this line. */
    public double distanceSq(double px, double py) {
        double dx = x2 - x1, dy = y2 - y1;
        double len = dx * dx + dy * dy;
        double t = len == 0 ? 0 : ((px - x1) * dx + (py - y1) * dy) / len;
        t = Math.max(0, Math.min(1, t));
        double cx = x1 + t * dx - px, cy = y1 + t * dy - py;
        return cx * cx + cy * cy;
    }
}
