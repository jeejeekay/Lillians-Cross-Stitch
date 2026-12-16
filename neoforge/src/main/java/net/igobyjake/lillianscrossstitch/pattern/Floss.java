package net.igobyjake.lillianscrossstitch.pattern;

/**
 * One thread colour. {@code code} is the colour code the stitcher knows it by (a DMC number such as
 * "310", or whatever an imported pattern called it), {@code rgb} is how it looks on screen (0xRRGGBB).
 */
public record Floss(String code, String name, int rgb) {
    public static final int MAX_CODE_LENGTH = 32;
    public static final int MAX_NAME_LENGTH = 64;

    public Floss {
        code = clip(code, MAX_CODE_LENGTH);
        name = clip(name, MAX_NAME_LENGTH);
        rgb &= 0xFFFFFF;
    }

    private static String clip(String s, int max) {
        if (s == null) return "";
        return s.length() > max ? s.substring(0, max) : s;
    }

    /** "310 Black", or just the code when there is no name. */
    public String label() {
        return name.isEmpty() || name.equalsIgnoreCase(code) ? code : code + " " + name;
    }

    public String hex() {
        return String.format("%06X", rgb);
    }
}
