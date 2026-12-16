package net.igobyjake.lillianscrossstitch.client;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.rendering.ImageType;
import org.apache.pdfbox.rendering.PDFRenderer;

/** Turns one page of a PDF into a picture, using Apache PDFBox (packed inside the mod jar). */
public final class PdfPages {
    /** Pages are drawn so their longer side is about this many pixels: enough to read a chart when zoomed in. */
    private static final float TARGET_PIXELS = 2600F;
    private static final float MAX_SCALE = 5F;

    public record Page(BufferedImage image, int pageCount) {}

    private PdfPages() {}

    public static Page render(Path file, int page) throws IOException {
        // PDFBox remembers which fonts the computer has; keep that note in the mod's folder, not the user's home
        if (System.getProperty("pdfbox.fontcache") == null) {
            System.setProperty("pdfbox.fontcache", ModFolders.reference().getParent().toString());
        }
        try (PDDocument document = Loader.loadPDF(file.toFile())) {
            int count = document.getNumberOfPages();
            if (count == 0) throw new IOException("This PDF has no pages");
            int index = Math.max(0, Math.min(count - 1, page));
            PDRectangle box = document.getPage(index).getCropBox();
            float longest = Math.max(1F, Math.max(box.getWidth(), box.getHeight()));
            float scale = Math.min(MAX_SCALE, TARGET_PIXELS / longest);
            BufferedImage image = new PDFRenderer(document).renderImage(index, scale, ImageType.RGB);
            return new Page(image, count);
        }
    }
}
