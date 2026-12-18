package net.igobyjake.lillianscrossstitch.client;

import com.mojang.blaze3d.platform.NativeImage;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import net.igobyjake.lillianscrossstitch.LilliansCrossStitch;
import net.igobyjake.lillianscrossstitch.pattern.DisplaySettings;
import net.igobyjake.lillianscrossstitch.pattern.PatternDraft;
import net.igobyjake.lillianscrossstitch.pattern.StitchPattern;
import net.igobyjake.lillianscrossstitch.pattern.StitchRaster;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

/**
 * One texture per different framed piece, made the first time it is seen and then reused. This is
 * what keeps pieces cheap: drawing one is a handful of rectangles however many stitches it has, and
 * identical copies share a texture. A piece with metallic thread gets a few textures instead of one
 * (one per twinkle frame); showing the shine is then just picking which one to use.
 */
public final class PatternTextures {
    /** Textures are dropped, least recently seen first, once they add up to more than this many bytes. */
    private static final long MAX_BYTES = 96L * 1024 * 1024;
    /** One block is this many texture pixels wide at the normal stitch size. */
    private static final float PIXELS_PER_BLOCK = StitchRaster.PIXELS_PER_BLOCK;

    /**
     * @param frames        the texture, or one per twinkle frame
     * @param width,height  size in blocks, frame included
     * @param woodU,woodV   where in the texture a plain wood pixel is (for the edges and the back)
     */
    public record Piece(Identifier[] frames, float width, float height, float woodU, float woodV, float frameU, float frameV, long bytes) {
        public Identifier texture(long millis) {
            return frames.length == 1 ? frames[0] : frames[StitchRaster.twinkleFrame(millis) % frames.length];
        }
    }

    private record Key(StitchPattern pattern, boolean round, DisplaySettings display) {}

    private static final Map<Key, Piece> CACHE = new LinkedHashMap<>(64, 0.75F, true);
    private static long totalBytes;
    private static int nextId;

    private PatternTextures() {}

    /** The textures and size of a framed piece. Call from the render thread only. */
    public static Piece get(StitchPattern pattern, boolean round, DisplaySettings display) {
        Key key = new Key(pattern, round, display);
        Piece piece = CACHE.get(key);
        if (piece != null) return piece;

        PatternDraft draft = pattern.toDraft();
        int count = StitchRaster.framedHasMetallic(draft) ? StitchRaster.TWINKLE_FRAMES : 1;
        Identifier[] frames = new Identifier[count];
        StitchRaster.Image image = null;
        for (int frame = 0; frame < count; frame++) {
            image = StitchRaster.drawFramed(draft, round, display, count == 1 ? StitchRaster.NO_TWINKLE : frame);
            Identifier id = Identifier.fromNamespaceAndPath(LilliansCrossStitch.MOD_ID, "dynamic/piece_" + nextId++);
            Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(id::toString, toNative(image)));
            frames[frame] = id;
        }
        float blocksPerPixel = display.scaleFactor() / PIXELS_PER_BLOCK;
        piece = new Piece(frames, image.width() * blocksPerPixel, image.height() * blocksPerPixel,
                (image.woodX() + 0.5F) / image.width(), (image.woodY() + 0.5F) / image.height(),
                (float) StitchRaster.FRAME / image.width(), (float) StitchRaster.FRAME / image.height(), 4L * image.width() * image.height() * count);
        CACHE.put(key, piece);
        totalBytes += piece.bytes();

        Iterator<Map.Entry<Key, Piece>> oldest = CACHE.entrySet().iterator();
        while (totalBytes > MAX_BYTES && CACHE.size() > 1 && oldest.hasNext()) {
            Piece dropped = oldest.next().getValue();
            if (dropped == piece) continue;
            oldest.remove();
            totalBytes -= dropped.bytes();
            for (Identifier id : dropped.frames()) Minecraft.getInstance().getTextureManager().release(id);
        }
        return piece;
    }

    public static NativeImage toNative(StitchRaster.Image image) {
        NativeImage out = new NativeImage(image.width(), image.height(), false);
        copy(image.argb(), out);
        return out;
    }

    /** Copies ARGB pixels (row by row, same size as the image) into a native image. */
    public static void copy(int[] argb, NativeImage out) {
        int width = out.getWidth(), height = out.getHeight();
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) out.setPixel(x, y, argb[y * width + x]);
        }
    }
}
