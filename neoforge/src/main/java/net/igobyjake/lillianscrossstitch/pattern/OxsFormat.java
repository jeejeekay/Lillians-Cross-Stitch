package net.igobyjake.lillianscrossstitch.pattern;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reads and writes Open Cross Stitch (.oxs) files, the XML format cross stitch programs use to pass
 * patterns to each other (ursasoftware.com/OXSFormat). Whole cross stitches and backstitch lines are
 * kept; part stitches, knots and beads in a file made elsewhere are skipped.
 *
 * <p>An .oxs file only ever has attributes on flat elements, so it is read with a small scanner
 * instead of a full XML parser.
 */
public final class OxsFormat {
    public static final String EXTENSION = ".oxs";
    private static final String SOFTWARE = "Lillian's Cross Stitch (Minecraft)";

    private static final Pattern ELEMENT = Pattern.compile("<([A-Za-z_][\\w.-]*)((?:\\s+[\\w:.-]+\\s*=\\s*(?:\"[^\"]*\"|'[^']*'))*)\\s*/?>");
    private static final Pattern ATTRIBUTE = Pattern.compile("([\\w:.-]+)\\s*=\\s*(?:\"([^\"]*)\"|'([^']*)')");

    private OxsFormat() {}

    public static void write(PatternDraft source, Path file) throws IOException {
        Files.createDirectories(file.toAbsolutePath().getParent());
        Files.writeString(file, toXml(source), StandardCharsets.UTF_8);
    }

    public static PatternDraft read(Path file) throws IOException {
        if (Files.size(file) > 16L * 1024 * 1024) throw new IOException("File is too big to be a pattern");
        return fromXml(Files.readString(file, StandardCharsets.UTF_8));
    }

    public static String toXml(PatternDraft source) {
        PatternDraft draft = source.copy();
        draft.compact();
        int size = PatternDraft.SIZE;
        StringBuilder xml = new StringBuilder(8192);
        xml.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<chart>\n");
        xml.append("<format comments01=\"Designed to allow interchange of basic pattern data between any cross stitch style software\"")
                .append(" comments02=\"the 'properties' section establishes size, copyright, authorship and software used\"")
                .append(" comments03=\"The features of each software package varies, but using XML each can pick out the things it can deal with, while ignoring others\"")
                .append(" comments04=\"All coordinates are zero based: x and y count cells from the top left, backstitch ends count cell corners\"/>\n");
        xml.append("<properties oxsversion=\"1.0\" software=\"").append(escape(SOFTWARE)).append("\" software_version=\"1\"")
                .append(" chartheight=\"").append(size).append("\" chartwidth=\"").append(size).append('"')
                .append(" charttitle=\"").append(escape(draft.title)).append('"')
                .append(" author=\"\" copyright=\"\" instructions=\"\" stitchesperinch=\"14\" stitchesperinch_y=\"14\"")
                .append(" palettecount=\"").append(draft.palette.size()).append("\" misc1=\"normal\" misc2=\"\"/>\n");
        xml.append("<palette>\n");
        xml.append("<palette_item index=\"0\" number=\"cloth\" name=\"cloth\" color=\"").append(hex(StitchRaster.CLOTH))
                .append("\" printcolor=\"FFFFFF\" blendcolor=\"nil\" comments=\"aida\" strands=\"2\" symbol=\"0\" dashpattern=\"\" misc1=\"\" bsstrands=\"1\" bscolor=\"")
                .append(hex(StitchRaster.CLOTH)).append("\"/>\n");
        for (int i = 0; i < draft.palette.size(); i++) {
            Floss floss = draft.palette.get(i);
            String number = FlossPalette.byCode(floss.code()) != null ? "DMC " + floss.code() : floss.code();
            xml.append("<palette_item index=\"").append(i + 1).append("\" number=\"").append(escape(number))
                    .append("\" name=\"").append(escape(floss.name())).append("\" color=\"").append(floss.hex())
                    .append("\" printcolor=\"").append(floss.hex()).append("\" blendcolor=\"nil\" comments=\"\" strands=\"2\" symbol=\"")
                    .append(i + 1).append("\" dashpattern=\"\" misc1=\"\" bsstrands=\"1\" bscolor=\"").append(floss.hex()).append("\"/>\n");
        }
        xml.append("</palette>\n<fullstitches>\n");
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                int index = draft.get(x, y);
                if (index >= 0) {
                    xml.append("<stitch x=\"").append(x).append("\" y=\"").append(y).append("\" palindex=\"").append(index + 1).append("\"/>\n");
                }
            }
        }
        xml.append("</fullstitches>\n<partstitches>\n</partstitches>\n<backstitches>\n");
        int sequence = 0;
        for (StitchLine line : draft.lines) {
            xml.append("<backstitch x1=\"").append(line.x1()).append("\" x2=\"").append(line.x2())
                    .append("\" y1=\"").append(line.y1()).append("\" y2=\"").append(line.y2())
                    .append("\" palindex=\"").append(line.color() + 1).append("\" objecttype=\"backstitch\" sequence=\"").append(sequence++).append("\"/>\n");
        }
        xml.append("</backstitches>\n<ornaments_inc_knots_and_beads>\n</ornaments_inc_knots_and_beads>\n<commentboxes>\n</commentboxes>\n</chart>\n");
        return xml.toString();
    }

    public static PatternDraft fromXml(String xml) throws IOException {
        if (!xml.contains("<chart")) throw new IOException("Not an Open Cross Stitch file");
        PatternDraft draft = new PatternDraft();
        int size = PatternDraft.SIZE;
        int chartWidth = size, chartHeight = size;
        // file palette index -> our palette index
        Map<Integer, Integer> paletteMap = new HashMap<>();
        // stitches and lines wait until the chart size is known, so a smaller chart can be centred
        java.util.List<int[]> stitches = new java.util.ArrayList<>();
        java.util.List<double[]> backstitches = new java.util.ArrayList<>();

        Matcher element = ELEMENT.matcher(xml);
        while (element.find()) {
            String name = element.group(1);
            Map<String, String> a = attributes(element.group(2));
            switch (name) {
                case "properties" -> {
                    chartWidth = (int) number(a.get("chartwidth"), size);
                    chartHeight = (int) number(a.get("chartheight"), size);
                    String title = a.getOrDefault("charttitle", "");
                    draft.title = title.length() > PatternDraft.MAX_TITLE_LENGTH ? title.substring(0, PatternDraft.MAX_TITLE_LENGTH) : title;
                }
                case "palette_item" -> {
                    int index = (int) number(a.get("index"), -1);
                    String number = a.getOrDefault("number", "").trim();
                    if (index <= 0 || number.equalsIgnoreCase("cloth")) break;
                    if (draft.palette.size() >= PatternDraft.MAX_COLORS) break;
                    String code = number;
                    if (code.toUpperCase(Locale.ROOT).startsWith("DMC")) code = code.substring(3).trim();
                    Floss known = FlossPalette.byCode(code);
                    int rgb = parseColor(a.get("color"), known != null ? known.rgb() : 0x808080);
                    String flossName = a.getOrDefault("name", "");
                    if (flossName.isEmpty() && known != null) flossName = known.name();
                    if (known != null) code = known.code();
                    if (code.isEmpty()) code = "#" + String.format("%06X", rgb);
                    paletteMap.put(index, draft.palette.size());
                    draft.palette.add(new Floss(code, flossName, rgb, known != null && known.metallic()));
                }
                case "stitch" -> {
                    Integer index = paletteMap.get((int) number(a.get("palindex"), -1));
                    if (index != null) stitches.add(new int[] { (int) number(a.get("x"), -1), (int) number(a.get("y"), -1), index });
                }
                case "backstitch" -> {
                    Integer index = paletteMap.get((int) number(a.get("palindex"), -1));
                    String type = a.getOrDefault("objecttype", "backstitch");
                    if (index != null && type.startsWith("backstitch")) {
                        backstitches.add(new double[] { number(a.get("x1"), -1), number(a.get("y1"), -1), number(a.get("x2"), -1), number(a.get("y2"), -1), index });
                    }
                }
                default -> {
                    // everything else (part stitches, knots, beads, comments) is not something this mod can stitch
                }
            }
        }

        // a chart smaller than the cloth goes in the middle; a bigger one is cut off at the bottom right
        int offsetX = chartWidth < size ? (size - chartWidth) / 2 : 0;
        int offsetY = chartHeight < size ? (size - chartHeight) / 2 : 0;
        for (int[] s : stitches) {
            int x = s[0] + offsetX, y = s[1] + offsetY;
            if (s[0] >= 0 && s[1] >= 0 && PatternDraft.inside(x, y)) draft.cells[y * size + x] = (byte) (s[2] + 1);
        }
        for (double[] l : backstitches) {
            if (draft.lines.size() >= PatternDraft.MAX_LINES) break;
            StitchLine line = new StitchLine((int) Math.round(l[0]) + offsetX, (int) Math.round(l[1]) + offsetY,
                    (int) Math.round(l[2]) + offsetX, (int) Math.round(l[3]) + offsetY, (int) l[4]);
            if (l[0] >= 0 && l[1] >= 0 && line.isValid(size, draft.palette.size())) draft.lines.add(line);
        }
        draft.compact();
        return draft;
    }

    private static Map<String, String> attributes(String text) {
        Map<String, String> map = new HashMap<>();
        Matcher m = ATTRIBUTE.matcher(text);
        while (m.find()) {
            map.put(m.group(1).toLowerCase(Locale.ROOT), unescape(m.group(2) != null ? m.group(2) : m.group(3)));
        }
        return map;
    }

    private static double number(String text, double fallback) {
        if (text == null) return fallback;
        try {
            return Double.parseDouble(text.trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private static int parseColor(String text, int fallback) {
        if (text == null) return fallback;
        String t = text.trim();
        if (t.startsWith("#")) t = t.substring(1);
        if (t.length() != 6) return fallback;
        try {
            return Integer.parseInt(t, 16);
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private static String hex(int argb) {
        return String.format("%06X", argb & 0xFFFFFF);
    }

    private static String escape(String s) {
        StringBuilder out = new StringBuilder(s.length() + 8);
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '&' -> out.append("&amp;");
                case '<' -> out.append("&lt;");
                case '>' -> out.append("&gt;");
                case '"' -> out.append("&quot;");
                case '\'' -> out.append("&apos;");
                default -> {
                    if (c >= 0x20 || c == '\t') out.append(c);
                }
            }
        }
        return out.toString();
    }

    private static String unescape(String s) {
        if (s.indexOf('&') < 0) return s;
        return s.replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"").replace("&apos;", "'").replace("&amp;", "&");
    }

    /** A file name that is safe on every system, made from a pattern title. */
    public static String fileName(String title) {
        StringBuilder out = new StringBuilder();
        for (char c : title.trim().toCharArray()) {
            if (Character.isLetterOrDigit(c) || c == '-' || c == '_' || c == ' ') out.append(c);
        }
        String name = out.toString().trim();
        if (name.isEmpty()) name = "pattern";
        if (name.length() > 48) name = name.substring(0, 48).trim();
        return name + EXTENSION;
    }
}
