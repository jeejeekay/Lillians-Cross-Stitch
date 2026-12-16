package net.igobyjake.lillianscrossstitch.pattern;

/**
 * One thread colour as it sits in a pattern. {@code code} is the colour code the stitcher knows it by
 * (a DMC number such as "310", or whatever an imported pattern called it), {@code rgb} is how it looks
 * on screen (0xRRGGBB), and {@code metallic} threads get shinier shading and a twinkle.
 *
 * <p>A variegated thread has no colour of its own: every stitch made with it is stored as an ordinary
 * Floss with the thread's code and the shade that stitch came out as.
 */
public record Floss(String code, String name, int rgb, boolean metallic) {
    public static final int MAX_CODE_LENGTH = 32;
    public static final int MAX_NAME_LENGTH = 64;

    public Floss {
        code = clip(code, MAX_CODE_LENGTH);
        name = clip(name, MAX_NAME_LENGTH);
        rgb &= 0xFFFFFF;
    }

    public Floss(String code, String name, int rgb) {
        this(code, name, rgb, false);
    }

    private static String clip(String s, int max) {
        if (s == null) return "";
        return s.length() > max ? s.substring(0, max) : s;
    }

    public Floss withColor(int newRgb) {
        return new Floss(code, name, newRgb, metallic);
    }

    /** "310 Black", or just the code when there is no name. */
    public String label() {
        return name.isEmpty() || name.equalsIgnoreCase(code) ? code : code + " " + name;
    }

    public String hex() {
        return String.format("%06X", rgb);
    }
}
