package net.igobyjake.lillianscrossstitch.pattern;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The standard thread colours (DMC), read from the csv files in {@code assets/lillianscrossstitch/floss/}
 * inside the mod jar:
 * <ul>
 * <li>{@code dmc.csv}: solid stranded cotton, {@code code,name,hex}</li>
 * <li>{@code dmc_metallic.csv}: Light Effects, {@code code,name,hex} (codes start with E)</li>
 * <li>{@code dmc_variegated.csv}: threads that change colour along their length,
 *     {@code code,name,solid codes,hex of each} (the colours they run through, in order)</li>
 * </ul>
 */
public final class FlossPalette {
    public static final String FOLDER = "/assets/lillianscrossstitch/floss/";
    public static final Floss BLACK = new Floss("310", "Black", 0x000000);
    /** A variegated thread blends from one of its colours to the next in at most this many shades. */
    public static final int SHADES_PER_CHANGE = 8;
    /** The choices for how many stitches a variegated thread takes to go from one colour to the next. */
    public static final int[] CHANGE_LENGTHS = { 4, 8, 16, 32, 64 };

    private static List<Floss> all;
    private static Map<String, Floss> byCode;
    private static Map<String, int[]> variegated;

    private FlossPalette() {}

    public static synchronized List<Floss> all() {
        if (all == null) load();
        return all;
    }

    private static void load() {
        List<Floss> list = new ArrayList<>();
        Map<String, Floss> map = new HashMap<>();
        Map<String, int[]> stops = new HashMap<>();
        for (String[] parts : read("dmc.csv")) {
            try {
                Floss floss = new Floss(parts[0], parts[1], Integer.parseInt(parts[2], 16));
                list.add(floss);
                map.put(key(floss.code()), floss);
            } catch (NumberFormatException ignored) {
                // skip a bad line, keep the rest
            }
        }
        for (String[] parts : read("dmc_metallic.csv")) {
            try {
                Floss floss = new Floss(parts[0], parts[1], Integer.parseInt(parts[2], 16), true);
                list.add(floss);
                map.put(key(floss.code()), floss);
            } catch (NumberFormatException ignored) {
                // skip a bad line
            }
        }
        for (String[] parts : read("dmc_variegated.csv")) {
            if (parts.length < 4) continue;
            try {
                String[] hexes = parts[3].split(";");
                int[] colors = new int[hexes.length];
                for (int i = 0; i < hexes.length; i++) colors[i] = Integer.parseInt(hexes[i].trim(), 16);
                if (colors.length < 2) continue;
                // the list shows a variegated thread by its first colour; its stitches get their own shades
                Floss floss = new Floss(parts[0], parts[1], colors[0]);
                list.add(floss);
                map.put(key(floss.code()), floss);
                stops.put(key(floss.code()), colors);
            } catch (NumberFormatException ignored) {
                // skip a bad line
            }
        }
        if (list.isEmpty()) {
            list.add(BLACK);
            map.put(key(BLACK.code()), BLACK);
        }
        // "Blanc" is what DMC prints on the white skein.
        Floss white = map.get("WHITE");
        if (white != null) map.putIfAbsent("BLANC", white);
        all = List.copyOf(list);
        byCode = map;
        variegated = stops;
    }

    /** The data lines of one of the csv files, split at the commas. */
    private static List<String[]> read(String file) {
        List<String[]> lines = new ArrayList<>();
        try (InputStream in = FlossPalette.class.getResourceAsStream(FOLDER + file)) {
            if (in == null) return lines;
            BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            String line;
            while ((line = reader.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty() || line.startsWith("#")) continue;
                String[] parts = line.split(",");
                if (parts.length < 3) continue;
                for (int i = 0; i < parts.length; i++) parts[i] = parts[i].trim();
                lines.add(parts);
            }
        } catch (Exception ignored) {
            // a missing or broken file just means fewer colours
        }
        return lines;
    }

    /** The colours a variegated thread runs through, or null when this code is not a variegated thread. */
    public static synchronized int[] variegatedStops(String code) {
        if (code == null) return null;
        if (all == null) load();
        return variegated.get(key(code));
    }

    /**
     * The shade of the {@code position}-th stitch made with a variegated thread: it blends from each
     * of its colours to the next over {@code changeLength} stitches, round and round.
     */
    public static int variegatedShade(int[] stops, long position, int changeLength) {
        int length = Math.max(1, changeLength);
        int from = (int) ((position / length) % stops.length);
        int to = (from + 1) % stops.length;
        int shades = Math.min(length, SHADES_PER_CHANGE);
        int shade = (int) ((position % length) * shades / length);
        int a = stops[from], b = stops[to];
        int r = mix(a >> 16 & 0xFF, b >> 16 & 0xFF, shade, shades);
        int g = mix(a >> 8 & 0xFF, b >> 8 & 0xFF, shade, shades);
        int bl = mix(a & 0xFF, b & 0xFF, shade, shades);
        return r << 16 | g << 8 | bl;
    }

    private static int mix(int a, int b, int step, int steps) {
        return a + (b - a) * step / steps;
    }

    private static String key(String code) {
        String k = code.trim().toUpperCase(Locale.ROOT);
        if (k.startsWith("DMC")) k = k.substring(3).trim();
        return k;
    }

    /** The colour with exactly this code ("310", "dmc 310", "ecru", "B5200"), or null. */
    public static synchronized Floss byCode(String code) {
        if (code == null) return null;
        if (all == null) load();
        return byCode.get(key(code));
    }

    /** The standard colour that looks closest to the given 0xRRGGBB colour. */
    public static Floss nearest(int rgb) {
        Floss best = BLACK;
        double bestDist = Double.MAX_VALUE;
        int r = rgb >> 16 & 0xFF, g = rgb >> 8 & 0xFF, b = rgb & 0xFF;
        for (Floss floss : all()) {
            int fr = floss.rgb() >> 16 & 0xFF, fg = floss.rgb() >> 8 & 0xFF, fb = floss.rgb() & 0xFF;
            double rm = (r + fr) / 2.0;
            int dr = r - fr, dg = g - fg, db = b - fb;
            // "redmean" distance: cheap and much closer to what the eye sees than plain RGB distance
            double dist = (2 + rm / 256) * dr * dr + 4.0 * dg * dg + (2 + (255 - rm) / 256) * db * db;
            if (dist < bestDist) {
                bestDist = dist;
                best = floss;
            }
        }
        return best;
    }

    /** Parses "#A1B2C3" / "A1B2C3" typed by the player; -1 when it isn't a hex colour. */
    public static int parseHex(String text) {
        String t = text.trim();
        if (t.startsWith("#")) t = t.substring(1);
        else return -1; // without the # a six digit code could not be told apart from a thread number
        if (t.length() != 6) return -1;
        try {
            return Integer.parseInt(t, 16);
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    /**
     * What the colour box offers while the player types: an exact code first, then codes that start
     * with the text, then names that contain it. "#RRGGBB" gives the closest standard colour.
     */
    public static List<Floss> search(String text, int limit) {
        List<Floss> out = new ArrayList<>();
        String query = text.trim();
        if (query.isEmpty()) return out;
        int hex = parseHex(query);
        if (hex >= 0) {
            out.add(nearest(hex));
            return out;
        }
        String k = key(query);
        Floss exact = byCode(query);
        if (exact != null) out.add(exact);
        List<Floss> starts = new ArrayList<>();
        for (Floss floss : all()) {
            if (floss != exact && floss.code().toUpperCase(Locale.ROOT).startsWith(k)) starts.add(floss);
        }
        // 31 -> 310, 311, 312 ... before 3101: shorter codes first, then in order
        starts.sort((a, b) -> a.code().length() != b.code().length() ? a.code().length() - b.code().length() : a.code().compareTo(b.code()));
        for (Floss floss : starts) {
            if (out.size() >= limit) return out;
            out.add(floss);
        }
        String lower = query.toLowerCase(Locale.ROOT);
        String[] words = lower.split("\\s+");
        for (Floss floss : all()) {
            if (out.size() >= limit) return out;
            if (out.contains(floss)) continue;
            String name = floss.name().toLowerCase(Locale.ROOT);
            boolean allWords = true;
            for (String word : words) {
                if (!name.contains(word)) {
                    allWords = false;
                    break;
                }
            }
            if (allWords) out.add(floss);
        }
        return out;
    }
}
