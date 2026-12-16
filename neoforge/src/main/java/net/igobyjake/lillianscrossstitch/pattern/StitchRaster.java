package net.igobyjake.lillianscrossstitch.pattern;

import java.util.List;

/**
 * Turns a pattern into pixels. Plain Java with no game classes, so the same code draws the cloth in
 * the hoop screen and the picture that hangs on a wall.
 *
 * <p>Every cell is {@value #CELL}x{@value #CELL} pixels. A stitch is an X of two legs: the bottom leg
 * ("\") is a little darker and the top leg ("/") a little lighter than the thread, by the same
 * amount, so from a distance the cell still reads as the true thread colour.
 */
public final class StitchRaster {
    public static final int CELL = 4;
    public static final int SIZE = PatternDraft.SIZE;
    /** The whole cloth is this many pixels wide and tall. */
    public static final int PIXELS = SIZE * CELL;

    public static final int CLOTH = 0xFFF2EDE0;
    public static final int CLOTH_WEAVE = 0xFFE9E3D3;
    public static final int CLOTH_HOLE = 0xFFD2CAB6;

    /** How much lighter / darker the two legs are, per colour channel (0-255). */
    public static final int LEG_SHADE = 22;
    /** A fresh stitch is drawn in this many steps (4 pixels of each leg, then the fill). */
    public static final int STITCH_STEPS = 9;
    /** Milliseconds per step of the stitching animation. */
    public static final int STEP_MILLIS = 28;

    /** Thickness of the wooden frame around a hung piece, in pixels. */
    public static final int FRAME = 6;
    /** A hung piece is never cropped smaller than this many cells. */
    public static final int MIN_CROP = 16;

    private static final int[] WOOD = { 0xFF6B4A2B, 0xFF8A6238, 0xFFB08A52, 0xFFA07C48, 0xFF8A6238, 0xFF5A3D22 };

    private StitchRaster() {}

    public record Image(int width, int height, int[] argb) {}

    public static int lighter(int rgb) {
        return shade(rgb, LEG_SHADE);
    }

    public static int darker(int rgb) {
        return shade(rgb, -LEG_SHADE);
    }

    private static int shade(int rgb, int by) {
        int r = clamp((rgb >> 16 & 0xFF) + by), g = clamp((rgb >> 8 & 0xFF) + by), b = clamp((rgb & 0xFF) + by);
        return 0xFF000000 | r << 16 | g << 8 | b;
    }

    private static int clamp(int v) {
        return v < 0 ? 0 : Math.min(v, 255);
    }

    /** True for cells a round hoop can reach: the circle that just fits inside the cloth. */
    public static boolean insideRound(int x, int y) {
        double dx = x + 0.5 - SIZE / 2.0, dy = y + 0.5 - SIZE / 2.0;
        return dx * dx + dy * dy <= (SIZE / 2.0) * (SIZE / 2.0);
    }

    private static int clothPixel(int sx, int sy) {
        if (sx == 0 && sy == 0) return CLOTH_HOLE;
        if (sx == 0 || sy == 0) return CLOTH_WEAVE;
        return CLOTH;
    }

    /**
     * One pixel of a stitched cell. {@code step} says how far the stitch has got: 1-4 the dark leg
     * appears from the top left, 5-8 the light leg from the bottom left, {@value #STITCH_STEPS} and
     * up the cell is finished. Pixels the thread has not reached yet show cloth.
     */
    private static int stitchPixel(int rgb, int sx, int sy, int step) {
        if (sx == sy) {
            return step > sx ? darker(rgb) : clothPixel(sx, sy);
        }
        if (sx + sy == CELL - 1) {
            return step > 4 + sx ? lighter(rgb) : clothPixel(sx, sy);
        }
        return step >= STITCH_STEPS ? 0xFF000000 | rgb : clothPixel(sx, sy);
    }

    /**
     * Draws the whole cloth into {@code out} ({@value #PIXELS}x{@value #PIXELS}, ARGB).
     *
     * @param round      a round hoop: cells outside the circle are left see-through
     * @param stitchedAt per cell, the time its stitch was made (same clock as {@code now}), or null
     *                   to draw everything finished
     * @return true while some stitch is still being animated
     */
    public static boolean drawCloth(PatternDraft draft, int[] out, boolean round, long[] stitchedAt, long now) {
        boolean animating = false;
        int[] colors = paletteColors(draft.palette);
        for (int cy = 0; cy < SIZE; cy++) {
            for (int cx = 0; cx < SIZE; cx++) {
                int cell = cy * SIZE + cx;
                int base = (cy * CELL) * PIXELS + cx * CELL;
                if (round && !insideRound(cx, cy)) {
                    for (int sy = 0; sy < CELL; sy++) {
                        for (int sx = 0; sx < CELL; sx++) out[base + sy * PIXELS + sx] = 0;
                    }
                    continue;
                }
                int index = (draft.cells[cell] & 0xFF) - 1;
                if (index < 0 || index >= colors.length) {
                    for (int sy = 0; sy < CELL; sy++) {
                        for (int sx = 0; sx < CELL; sx++) out[base + sy * PIXELS + sx] = clothPixel(sx, sy);
                    }
                    continue;
                }
                int step = STITCH_STEPS;
                if (stitchedAt != null && stitchedAt[cell] != 0) {
                    long age = now - stitchedAt[cell];
                    if (age >= 0 && age < (long) STITCH_STEPS * STEP_MILLIS) {
                        step = (int) (age / STEP_MILLIS) + 1;
                        if (step < STITCH_STEPS) animating = true;
                    }
                }
                int rgb = colors[index];
                for (int sy = 0; sy < CELL; sy++) {
                    for (int sx = 0; sx < CELL; sx++) out[base + sy * PIXELS + sx] = stitchPixel(rgb, sx, sy, step);
                }
            }
        }
        for (StitchLine line : draft.lines) {
            if (line.color() >= colors.length) continue;
            drawLine(out, line, 0xFF000000 | colors[line.color()]);
        }
        return animating;
    }

    private static int[] paletteColors(List<Floss> palette) {
        int[] colors = new int[palette.size()];
        for (int i = 0; i < colors.length; i++) colors[i] = palette.get(i).rgb();
        return colors;
    }

    private static void drawLine(int[] out, StitchLine line, int argb) {
        int x0 = Math.min(line.x1() * CELL, PIXELS - 1), y0 = Math.min(line.y1() * CELL, PIXELS - 1);
        int x1 = Math.min(line.x2() * CELL, PIXELS - 1), y1 = Math.min(line.y2() * CELL, PIXELS - 1);
        int dx = Math.abs(x1 - x0), dy = -Math.abs(y1 - y0);
        int sx = x0 < x1 ? 1 : -1, sy = y0 < y1 ? 1 : -1;
        int err = dx + dy;
        while (true) {
            if (out[y0 * PIXELS + x0] != 0) out[y0 * PIXELS + x0] = argb;
            if (x0 == x1 && y0 == y1) break;
            int e2 = 2 * err;
            if (e2 >= dy) {
                err += dy;
                x0 += sx;
            }
            if (e2 <= dx) {
                err += dx;
                y0 += sy;
            }
        }
    }

    /**
     * The picture for a piece hanging on a wall: cropped to what was stitched (plus a cell of bare
     * cloth) with a wooden frame drawn around it. A round frame is the circle that takes in the
     * whole crop. Everything outside the frame is see-through.
     */
    public static Image drawFramed(PatternDraft draft, boolean round) {
        int[] cloth = new int[PIXELS * PIXELS];
        drawCloth(draft, cloth, false, null, 0);

        int[] b = draft.bounds();
        if (b == null) {
            int a = (SIZE - MIN_CROP) / 2;
            b = new int[] { a, a, a + MIN_CROP, a + MIN_CROP };
        }
        int minX = Math.max(0, b[0] - 1), minY = Math.max(0, b[1] - 1);
        int maxX = Math.min(SIZE, b[2] + 1), maxY = Math.min(SIZE, b[3] + 1);
        // widen small crops around their middle
        while (maxX - minX < MIN_CROP) {
            if (minX > 0) minX--;
            if (maxX - minX < MIN_CROP && maxX < SIZE) maxX++;
        }
        while (maxY - minY < MIN_CROP) {
            if (minY > 0) minY--;
            if (maxY - minY < MIN_CROP && maxY < SIZE) maxY++;
        }
        int cw = (maxX - minX) * CELL, ch = (maxY - minY) * CELL;

        if (!round) {
            int w = cw + 2 * FRAME, h = ch + 2 * FRAME;
            int[] out = new int[w * h];
            for (int y = 0; y < h; y++) {
                for (int x = 0; x < w; x++) {
                    int edge = Math.min(Math.min(x, y), Math.min(w - 1 - x, h - 1 - y));
                    int pixel;
                    if (edge < FRAME) {
                        pixel = WOOD[edge];
                        // chunky bevel: light from the top left
                        boolean topLeft = (x == edge && y >= edge && y <= h - 1 - edge) || (y == edge && x >= edge && x <= w - 1 - edge);
                        if (edge == 0 || edge == FRAME - 1) pixel = topLeft ? lightenWood(pixel, 14) : lightenWood(pixel, -10);
                    } else {
                        pixel = cloth[(minY * CELL + y - FRAME) * PIXELS + minX * CELL + x - FRAME];
                    }
                    out[y * w + x] = pixel;
                }
            }
            return new Image(w, h, out);
        }

        double radius = Math.ceil(Math.sqrt((double) cw * cw + (double) ch * ch) / 2.0);
        int size = (int) (2 * radius) + 2 * FRAME;
        int[] out = new int[size * size];
        double mid = size / 2.0;
        // where the middle of the crop sits on the full cloth, in pixels
        double srcMidX = (minX + maxX) * CELL / 2.0, srcMidY = (minY + maxY) * CELL / 2.0;
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                double dx = x + 0.5 - mid, dy = y + 0.5 - mid;
                double dist = Math.sqrt(dx * dx + dy * dy);
                int pixel;
                if (dist > radius + FRAME) {
                    pixel = 0;
                } else if (dist > radius) {
                    int ring = Math.min(FRAME - 1, (int) (radius + FRAME - dist));
                    pixel = WOOD[ring];
                    if (ring == 0 || ring == FRAME - 1) pixel = lightenWood(pixel, (dx + dy < 0) == (ring == 0) ? 14 : -10);
                } else {
                    int sx = (int) Math.floor(srcMidX + dx), sy = (int) Math.floor(srcMidY + dy);
                    pixel = sx >= 0 && sy >= 0 && sx < PIXELS && sy < PIXELS ? cloth[sy * PIXELS + sx] : clothPixel(sx & 3, sy & 3);
                }
                out[y * size + x] = pixel;
            }
        }
        return new Image(size, size, out);
    }

    private static int lightenWood(int argb, int by) {
        return shade(argb & 0xFFFFFF, by);
    }
}
