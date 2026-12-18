package net.igobyjake.lillianscrossstitch.pattern;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * A pattern while it is being worked on: plain arrays that the hoop screen changes directly.
 * {@link StitchPattern} is the frozen copy that gets stored on items and blocks.
 */
public final class PatternDraft {
    /** The cloth is always this many cells wide and tall: one block at the smallest stitch size, two at the normal one. */
    public static final int SIZE = 256;
    /** The hoop shows this many cells of the cloth at a time before any zooming. */
    public static final int VIEW = 64;
    public static final int CELLS = SIZE * SIZE;
    /** Cells hold a palette index + 1 in one byte, 0 meaning "no stitch". */
    public static final int MAX_COLORS = 255;
    public static final int MAX_LINES = 1024;
    public static final int MAX_TITLE_LENGTH = 48;

    public String title = "";
    public final List<Floss> palette = new ArrayList<>();
    public final byte[] cells = new byte[CELLS];
    public final List<StitchLine> lines = new ArrayList<>();

    public PatternDraft copy() {
        PatternDraft d = new PatternDraft();
        d.set(this);
        return d;
    }

    public void set(PatternDraft other) {
        title = other.title;
        palette.clear();
        palette.addAll(other.palette);
        System.arraycopy(other.cells, 0, cells, 0, CELLS);
        lines.clear();
        lines.addAll(other.lines);
    }

    public static boolean inside(int x, int y) {
        return x >= 0 && y >= 0 && x < SIZE && y < SIZE;
    }

    /** Palette index at a cell, or -1 when the cell is empty. */
    public int get(int x, int y) {
        return (cells[y * SIZE + x] & 0xFF) - 1;
    }

    public Floss flossAt(int x, int y) {
        int i = get(x, y);
        return i >= 0 && i < palette.size() ? palette.get(i) : null;
    }

    /**
     * Palette index of this colour, adding it when it is new. Returns -1 when the palette is full
     * even after dropping colours nothing uses any more.
     */
    public int indexOf(Floss floss) {
        for (int i = 0; i < palette.size(); i++) {
            Floss f = palette.get(i);
            if (f.rgb() == floss.rgb() && f.metallic() == floss.metallic() && f.code().equals(floss.code())) return i;
        }
        if (palette.size() >= MAX_COLORS) {
            compact();
            if (palette.size() >= MAX_COLORS) return -1;
        }
        palette.add(floss);
        return palette.size() - 1;
    }

    /** Stitches a cell. Returns false when nothing changed. */
    public boolean stitch(int x, int y, Floss floss) {
        if (!inside(x, y)) return false;
        int index = indexOf(floss);
        if (index < 0) return false;
        byte value = (byte) (index + 1);
        if (cells[y * SIZE + x] == value) return false;
        cells[y * SIZE + x] = value;
        return true;
    }

    public boolean erase(int x, int y) {
        if (!inside(x, y) || cells[y * SIZE + x] == 0) return false;
        cells[y * SIZE + x] = 0;
        return true;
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

    /** Drops palette colours that no stitch or line uses and renumbers the rest. */
    public void compact() {
        boolean[] used = new boolean[palette.size()];
        for (byte b : cells) {
            int i = (b & 0xFF) - 1;
            if (i >= 0 && i < used.length) used[i] = true;
        }
        for (StitchLine line : lines) {
            if (line.color() < used.length) used[line.color()] = true;
        }
        int[] remap = new int[palette.size()];
        List<Floss> kept = new ArrayList<>();
        for (int i = 0; i < used.length; i++) {
            if (used[i]) {
                remap[i] = kept.size();
                kept.add(palette.get(i));
            } else {
                remap[i] = -1;
            }
        }
        if (kept.size() == palette.size()) return;
        for (int i = 0; i < CELLS; i++) {
            int index = (cells[i] & 0xFF) - 1;
            cells[i] = index >= 0 && index < remap.length && remap[index] >= 0 ? (byte) (remap[index] + 1) : 0;
        }
        List<StitchLine> newLines = new ArrayList<>();
        for (StitchLine line : lines) {
            if (line.color() < remap.length && remap[line.color()] >= 0) {
                newLines.add(new StitchLine(line.x1(), line.y1(), line.x2(), line.y2(), remap[line.color()]));
            }
        }
        lines.clear();
        lines.addAll(newLines);
        palette.clear();
        palette.addAll(kept);
    }

    /**
     * The smallest box around everything stitched, as {minX, minY, maxX, maxY} in cells with the max
     * side exclusive. Null when the cloth is blank.
     */
    public int[] bounds() {
        int minX = SIZE, minY = SIZE, maxX = 0, maxY = 0;
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                if (cells[y * SIZE + x] != 0) {
                    minX = Math.min(minX, x);
                    minY = Math.min(minY, y);
                    maxX = Math.max(maxX, x + 1);
                    maxY = Math.max(maxY, y + 1);
                }
            }
        }
        for (StitchLine line : lines) {
            minX = Math.min(minX, Math.min(line.x1(), line.x2()));
            minY = Math.min(minY, Math.min(line.y1(), line.y2()));
            maxX = Math.max(maxX, Math.max(line.x1(), line.x2()));
            maxY = Math.max(maxY, Math.max(line.y1(), line.y2()));
        }
        if (maxX <= minX && maxY <= minY) return null;
        // a perfectly straight line has no thickness: give it one cell
        if (maxX == minX) maxX = Math.min(SIZE, minX + 1);
        if (maxY == minY) maxY = Math.min(SIZE, minY + 1);
        minX = Math.min(minX, SIZE - 1);
        minY = Math.min(minY, SIZE - 1);
        return new int[] { minX, minY, Math.min(SIZE, maxX), Math.min(SIZE, maxY) };
    }

    public boolean hasMetallic() {
        for (Floss floss : palette) if (floss.metallic()) return true;
        return false;
    }

    /**
     * Puts a cloth of an older, smaller size in the middle of this one. {@code oldCells} is
     * {@code oldSize * oldSize} cells; line ends are moved by the same amount.
     */
    public void placeCentred(byte[] oldCells, int oldSize, List<StitchLine> oldLines) {
        int offset = (SIZE - oldSize) / 2;
        for (int y = 0; y < oldSize; y++) {
            for (int x = 0; x < oldSize; x++) {
                int from = y * oldSize + x;
                if (from < oldCells.length) cells[(y + offset) * SIZE + x + offset] = oldCells[from];
            }
        }
        for (StitchLine line : oldLines) {
            lines.add(new StitchLine(line.x1() + offset, line.y1() + offset, line.x2() + offset, line.y2() + offset, line.color()));
        }
    }

    /**
     * Moves every stitch and line by ({@code dx}, {@code dy}) cells. Nothing moves, and false comes
     * back, when that would push any of them off the cloth.
     */
    public boolean shift(int dx, int dy) {
        if ((dx == 0 && dy == 0) || isBlank()) return false;
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                if (cells[y * SIZE + x] != 0 && !inside(x + dx, y + dy)) return false;
            }
        }
        for (StitchLine line : lines) {
            if (Math.min(line.x1(), line.x2()) + dx < 0 || Math.max(line.x1(), line.x2()) + dx > SIZE
                    || Math.min(line.y1(), line.y2()) + dy < 0 || Math.max(line.y1(), line.y2()) + dy > SIZE) return false;
        }
        byte[] moved = new byte[CELLS];
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                if (cells[y * SIZE + x] != 0) moved[(y + dy) * SIZE + x + dx] = cells[y * SIZE + x];
            }
        }
        System.arraycopy(moved, 0, cells, 0, CELLS);
        lines.replaceAll(line -> new StitchLine(line.x1() + dx, line.y1() + dy, line.x2() + dx, line.y2() + dy, line.color()));
        return true;
    }

    public void clear() {
        Arrays.fill(cells, (byte) 0);
        lines.clear();
        palette.clear();
    }
}
