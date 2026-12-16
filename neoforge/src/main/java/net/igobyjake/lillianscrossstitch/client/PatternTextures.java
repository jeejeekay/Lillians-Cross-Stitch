package net.igobyjake.lillianscrossstitch.client;

import com.mojang.blaze3d.platform.NativeImage;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import net.igobyjake.lillianscrossstitch.LilliansCrossStitch;
import net.igobyjake.lillianscrossstitch.pattern.StitchPattern;
import net.igobyjake.lillianscrossstitch.pattern.StitchRaster;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

/**
 * One small texture per different framed piece, made the first time it is seen and then reused.
 * This is what keeps hung pieces cheap: drawing one is a single textured rectangle, however many
 * stitches it has, and identical copies share a texture.
 */
public final class PatternTextures {
    /** How many different pieces are kept ready. The least recently seen one is dropped beyond that. */
    private static final int MAX_TEXTURES = 256;
    /** One block is this many texture pixels wide; a full 64 cell cloth is exactly one block. */
    private static final float PIXELS_PER_BLOCK = StitchRaster.PIXELS;

    public record Piece(Identifier texture, float width, float height) {}

    private record Key(StitchPattern pattern, boolean round) {}

    private static final Map<Key, Piece> CACHE = new LinkedHashMap<>(64, 0.75F, true);
    private static int nextId;

    private PatternTextures() {}

    /** The texture and size (in blocks) of a framed piece. Call from the render thread only. */
    public static Piece get(StitchPattern pattern, boolean round) {
        Key key = new Key(pattern, round);
        Piece piece = CACHE.get(key);
        if (piece != null) return piece;

        StitchRaster.Image image = StitchRaster.drawFramed(pattern.toDraft(), round);
        Identifier id = Identifier.fromNamespaceAndPath(LilliansCrossStitch.MOD_ID, "dynamic/piece_" + nextId++);
        Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(id::toString, toNative(image)));
        // pieces bigger than a block (a round frame around a full cloth) are shrunk to fit one block
        float scale = Math.min(1F / PIXELS_PER_BLOCK, 1F / Math.max(image.width(), image.height()));
        piece = new Piece(id, image.width() * scale, image.height() * scale);
        CACHE.put(key, piece);

        if (CACHE.size() > MAX_TEXTURES) {
            Iterator<Map.Entry<Key, Piece>> oldest = CACHE.entrySet().iterator();
            Piece dropped = oldest.next().getValue();
            oldest.remove();
            Minecraft.getInstance().getTextureManager().release(dropped.texture());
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
