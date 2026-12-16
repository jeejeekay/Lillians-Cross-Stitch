package net.igobyjake.lillianscrossstitch.client;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;

/** Turns a page of a PDF into a picture. */
public final class PdfPages {
    public record Page(BufferedImage image, int pageCount) {}

    private PdfPages() {}

    public static Page render(Path file, int page) throws IOException {
        throw new IOException("PDF patterns are not supported yet. Save the page as a picture (PNG or JPG) instead.");
    }
}
