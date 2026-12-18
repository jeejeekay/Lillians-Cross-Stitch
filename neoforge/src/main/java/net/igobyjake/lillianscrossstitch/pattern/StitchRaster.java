package net.igobyjake.lillianscrossstitch.pattern;

import java.util.List;

/**
 * Turns a pattern into pixels. Plain Java with no game classes, so the same code draws the cloth in
 * the hoop screen and the picture that hangs on a wall.
 *
 * <p>Every cell is {@value #CELL}x{@value #CELL} pixels. A stitch is an X of two legs: the bottom leg
 * ("\") is a little darker and the top leg ("/") a little lighter than the thread, by the same
 * amount, so from a distance the cell still reads as the true thread colour. Metallic thread gets
 * stronger shading, and a few of its stitches at a time catch the light ("twinkle").
 */
public final class StitchRaster {
    public static final int CELL = 4;
    public static final int SIZE = PatternDraft.SIZE;
    /** The whole cloth is this many pixels wide and tall. */
    public static final int PIXELS = SIZE * CELL;
    /** At the normal stitch size this many stitches make one block (the cloth itself is bigger). */
    public static final int STITCHES_PER_BLOCK = 128;
    public static final int PIXELS_PER_BLOCK = STITCHES_PER_BLOCK * CELL;

    public static final int CLOTH = 0xFFF2EDE0;
    public static final int CLOTH_WEAVE = 0xFFE9E3D3;
    public static final int CLOTH_HOLE = 0xFFD2CAB6;
    /** Past the edge of the cloth (the strip a hoop shows above it, with the grid numbers). */
    public static final int OFF_CLOTH = 0xFFDCD3BE;

    /** How much lighter / darker the two legs are, per colour channel (0-255). */
    public static final int LEG_SHADE = 22;
    public static final int METALLIC_LEG_SHADE = 44;
    /** A fresh stitch is drawn in this many steps (4 pixels of each leg, then the fill). */
    public static final int STITCH_STEPS = 9;
    /** Milliseconds per step of the stitching animation. */
    public static final int STEP_MILLIS = 28;

    /** Metallic stitches take turns to shine: each one is lit in one of this many frames. */
    public static final int TWINKLE_FRAMES = 6;
    /** How long each twinkle frame is shown. */
    public static final int TWINKLE_MILLIS = 220;
    /** Pass as the twinkle frame to draw no shine at all. */
    public static final int NO_TWINKLE = -1;

    /** Thickness of the wooden frame around a hung piece, in pixels. */
    public static final int FRAME = 6;
    /** A hung piece is never cropped smaller than this many cells. */
    public static final int MIN_CROP = 16;

    private static final int[] WOOD = { 0xFF6B4A2B, 0xFF8A6238, 0xFFB08A52, 0xFFA07C48, 0xFF8A6238, 0xFF5A3D22 };

    private StitchRaster() {}

    /** A picture, plus where in it a plain wood-coloured pixel is (the renderer paints the piece's edges and back with it). */
    public record Image(int width, int height, int[] argb, int woodX, int woodY) {}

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

    /** Mixes a colour towards white: 0 leaves it, 256 is white. */
    private static int towardsWhite(int rgb, int amount) {
        int r = rgb >> 16 & 0xFF, g = rgb >> 8 & 0xFF, b = rgb & 0xFF;
        r += (255 - r) * amount / 256;
        g += (255 - g) * amount / 256;
        b += (255 - b) * amount / 256;
        return 0xFF000000 | r << 16 | g << 8 | b;
    }

    private static int clamp(int v) {
        return v < 0 ? 0 : Math.min(v, 255);
    }

    /** The twinkle frame to show at a moment in time. */
    public static int twinkleFrame(long millis) {
        return (int) ((millis / TWINKLE_MILLIS) % TWINKLE_FRAMES);
    }

    /** Which frame the metallic stitch in this cell shines in. Looks random, but is always the same for a cell. */
    private static int twinkleOf(int x, int y) {
        int h = x * 73856093 ^ y * 19349663;
        h ^= h >>> 13;
        return (h & 0x7FFFFFFF) % TWINKLE_FRAMES;
    }

    /**
     * True for cells a round hoop shows: the circle that just fits inside a view {@code view} cells
     * across. x and y count from the view's corner.
     */
    public static boolean insideRound(int x, int y, int view) {
        double dx = x + 0.5 - view / 2.0, dy = y + 0.5 - view / 2.0;
        return dx * dx + dy * dy <= (view / 2.0) * (view / 2.0);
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
    private static int stitchPixel(int rgb, boolean metallic, boolean shining, int sx, int sy, int step) {
        int legShade = metallic ? METALLIC_LEG_SHADE : LEG_SHADE;
        if (sx == sy) {
            return step > sx ? shade(rgb, -legShade) : clothPixel(sx, sy);
        }
        if (sx + sy == CELL - 1) {
            if (step <= 4 + sx) return clothPixel(sx, sy);
            return shining ? towardsWhite(rgb, 200) : shade(rgb, legShade);
        }
        if (step < STITCH_STEPS) return clothPixel(sx, sy);
        return shining ? towardsWhite(rgb, 70) : 0xFF000000 | rgb;
    }

    /**
     * Draws a square part of the cloth, {@code cells} cells wide and tall starting at cell
     * ({@code fromX}, {@code fromY}), into {@code out} ({@code cells * CELL} pixels each way, ARGB).
     *
     * @param round      a round hoop: cells outside the circle that fits the part drawn are left see-through
     * @param stitchedAt per cell of the whole cloth, the time its stitch was made (same clock as {@code now}),
     *                   or null to draw everything finished
     * @param twinkle    which metallic stitches shine: a frame from {@link #twinkleFrame}, or {@link #NO_TWINKLE}
     * @return true while some stitch is still being animated
     */
    public static boolean draw(PatternDraft draft, int[] out, int fromX, int fromY, int cells, boolean round, long[] stitchedAt, long now, int twinkle) {
        boolean animating = false;
        int width = cells * CELL;
        int[] colors = new int[draft.palette.size()];
        boolean[] metallic = new boolean[colors.length];
        for (int i = 0; i < colors.length; i++) {
            colors[i] = draft.palette.get(i).rgb();
            metallic[i] = draft.palette.get(i).metallic();
        }
        for (int vy = 0; vy < cells; vy++) {
            for (int vx = 0; vx < cells; vx++) {
                int cx = fromX + vx, cy = fromY + vy;
                int base = (vy * CELL) * width + vx * CELL;
                if (round && !insideRound(vx, vy, cells)) {
                    for (int sy = 0; sy < CELL; sy++) {
                        for (int sx = 0; sx < CELL; sx++) out[base + sy * width + sx] = 0;
                    }
                    continue;
                }
                if (!PatternDraft.inside(cx, cy)) {
                    for (int sy = 0; sy < CELL; sy++) {
                        for (int sx = 0; sx < CELL; sx++) out[base + sy * width + sx] = OFF_CLOTH;
                    }
                    continue;
                }
                int index = (draft.cells[cy * SIZE + cx] & 0xFF) - 1;
                if (index < 0 || index >= colors.length) {
                    for (int sy = 0; sy < CELL; sy++) {
                        for (int sx = 0; sx < CELL; sx++) out[base + sy * width + sx] = clothPixel(sx, sy);
                    }
                    continue;
                }
                int step = STITCH_STEPS;
                if (stitchedAt != null && stitchedAt[cy * SIZE + cx] != 0) {
                    long age = now - stitchedAt[cy * SIZE + cx];
                    if (age >= 0 && age < (long) STITCH_STEPS * STEP_MILLIS) {
                        step = (int) (age / STEP_MILLIS) + 1;
                        if (step < STITCH_STEPS) animating = true;
                    }
                }
                int rgb = colors[index];
                boolean shining = metallic[index] && twinkle >= 0 && twinkleOf(cx, cy) == twinkle;
                for (int sy = 0; sy < CELL; sy++) {
                    for (int sx = 0; sx < CELL; sx++) out[base + sy * width + sx] = stitchPixel(rgb, metallic[index], shining, sx, sy, step);
                }
            }
        }
        for (StitchLine line : draft.lines) {
            if (line.color() >= colors.length) continue;
            drawLine(out, width, line, fromX, fromY, 0xFF000000 | colors[line.color()]);
        }
        return animating;
    }

    /** One line, clipped to the part of the cloth being drawn. Never draws on see-through pixels. */
    private static void drawLine(int[] out, int width, StitchLine line, int fromX, int fromY, int argb) {
        int x0 = (line.x1() - fromX) * CELL, y0 = (line.y1() - fromY) * CELL;
        int x1 = (line.x2() - fromX) * CELL, y1 = (line.y2() - fromY) * CELL;
        if (Math.max(x0, x1) < 0 || Math.max(y0, y1) < 0 || Math.min(x0, x1) > width || Math.min(y0, y1) > width) return;
        int dx = Math.abs(x1 - x0), dy = -Math.abs(y1 - y0);
        int sx = x0 < x1 ? 1 : -1, sy = y0 < y1 ? 1 : -1;
        int err = dx + dy;
        while (true) {
            // a line along the far edge of the cloth sits on the last pixel row instead of falling off it
            int px = Math.min(x0, width - 1), py = Math.min(y0, width - 1);
            if (x0 >= 0 && y0 >= 0 && x0 <= width && y0 <= width && out[py * width + px] != 0) out[py * width + px] = argb;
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
     * The part of the cloth a framed piece shows, as {minX, minY, maxX, maxY} in cells (max exclusive):
     * the box around everything stitched, plus the chosen margin of bare cloth, never smaller than
     * {@value #MIN_CROP} cells, then moved by the chosen number of cells without leaving the cloth.
     */
    public static int[] crop(PatternDraft draft, DisplaySettings settings) {
        int[] b = draft.bounds();
        if (b == null) {
            int a = (SIZE - MIN_CROP) / 2;
            b = new int[] { a, a, a + MIN_CROP, a + MIN_CROP };
        }
        int minX = Math.max(0, b[0] - settings.margin()), minY = Math.max(0, b[1] - settings.margin());
        int maxX = Math.min(SIZE, b[2] + settings.margin()), maxY = Math.min(SIZE, b[3] + settings.margin());
        // widen small crops around their middle
        while (maxX - minX < MIN_CROP) {
            if (minX > 0) minX--;
            if (maxX - minX < MIN_CROP && maxX < SIZE) maxX++;
        }
        while (maxY - minY < MIN_CROP) {
            if (minY > 0) minY--;
            if (maxY - minY < MIN_CROP && maxY < SIZE) maxY++;
        }
        int moveX = Math.max(-minX, Math.min(SIZE - maxX, settings.dx()));
        int moveY = Math.max(-minY, Math.min(SIZE - maxY, settings.dy()));
        return new int[] { minX + moveX, minY + moveY, maxX + moveX, maxY + moveY };
    }

    /**
     * The picture for a framed piece: the {@link #crop} with a wooden frame drawn around it. A round
     * frame is the circle that takes in the whole crop. Everything outside the frame is see-through.
     */
    public static Image drawFramed(PatternDraft draft, boolean round, DisplaySettings settings, int twinkle) {
        int[] cloth = new int[PIXELS * PIXELS];
        draw(draft, cloth, 0, 0, SIZE, false, null, 0, twinkle);

        int[] c = crop(draft, settings);
        int minX = c[0], minY = c[1], maxX = c[2], maxY = c[3];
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
                        if (edge == 0 || edge == FRAME - 1) pixel = topLeft ? shade(pixel & 0xFFFFFF, 14) : shade(pixel & 0xFFFFFF, -10);
                    } else {
                        pixel = cloth[(minY * CELL + y - FRAME) * PIXELS + minX * CELL + x - FRAME];
                    }
                    out[y * w + x] = pixel;
                }
            }
            return new Image(w, h, out, w / 2, 1);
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
                    if (ring == 0 || ring == FRAME - 1) pixel = shade(pixel & 0xFFFFFF, (dx + dy < 0) == (ring == 0) ? 14 : -10);
                } else {
                    int sx = (int) Math.floor(srcMidX + dx), sy = (int) Math.floor(srcMidY + dy);
                    pixel = sx >= 0 && sy >= 0 && sx < PIXELS && sy < PIXELS ? cloth[sy * PIXELS + sx] : clothPixel(sx & 3, sy & 3);
                }
                out[y * size + x] = pixel;
            }
        }
        // the frame is FRAME pixels thick all the way round, so this pixel near the top is always wood
        return new Image(size, size, out, size / 2, 2);
    }

    /** True when the part of the cloth a framed piece shows has metallic stitches (so it needs twinkle frames). */
    public static boolean framedHasMetallic(PatternDraft draft) {
        List<Floss> palette = draft.palette;
        for (byte b : draft.cells) {
            int index = (b & 0xFF) - 1;
            if (index >= 0 && index < palette.size() && palette.get(index).metallic()) return true;
        }
        return false;
    }
}
