package net.igobyjake.lillianscrossstitch.client;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import javax.imageio.ImageIO;

/** Reads a picture or one page of a PDF from disk into plain pixels. Safe to run off the main thread. */
public final class ReferenceLoader {
    /** Pictures are shrunk so their longest side is at most this many pixels. */
    public static final int MAX_SIDE = 4096;
    public static final List<String> EXTENSIONS = List.of(".png", ".jpg", ".jpeg", ".gif", ".bmp", ".pdf");

    public record Loaded(int width, int height, int[] argb, int pageCount) {}

    private ReferenceLoader() {}

    public static boolean isSupported(Path file) {
        String name = file.getFileName().toString().toLowerCase(Locale.ROOT);
        return EXTENSIONS.stream().anyMatch(name::endsWith);
    }

    public static boolean isPdf(Path file) {
        return file.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".pdf");
    }

    public static Loaded load(Path file, int page) throws IOException {
        BufferedImage image;
        int pages = 1;
        if (isPdf(file)) {
            PdfPages.Page rendered = PdfPages.render(file, page);
            image = rendered.image();
            pages = rendered.pageCount();
        } else {
            image = ImageIO.read(file.toFile());
            if (image == null) throw new IOException("This is not a picture the game can read");
        }
        int width = image.getWidth(), height = image.getHeight();
        double scale = Math.min(1.0, (double) MAX_SIDE / Math.max(width, height));
        if (scale < 1.0) {
            int w = Math.max(1, (int) (width * scale)), h = Math.max(1, (int) (height * scale));
            BufferedImage small = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = small.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.drawImage(image, 0, 0, w, h, null);
            g.dispose();
            image = small;
            width = w;
            height = h;
        }
        return new Loaded(width, height, image.getRGB(0, 0, width, height, null, 0, width), pages);
    }
}
