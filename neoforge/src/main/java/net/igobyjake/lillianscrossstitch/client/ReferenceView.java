package net.igobyjake.lillianscrossstitch.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.FilterMode;
import java.nio.file.Path;
import java.util.concurrent.CompletableFuture;
import net.igobyjake.lillianscrossstitch.LilliansCrossStitch;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

/**
 * The pattern viewer in the hoop screen: shows a picture (or a PDF page) the player is stitching
 * from, and lets them zoom with the wheel and drag it around.
 */
public final class ReferenceView {
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(LilliansCrossStitch.MOD_ID, "dynamic/reference");
    private static final double MIN_ZOOM = 0.02, MAX_ZOOM = 24.0;

    private @Nullable Path file;
    private String name = "";
    private int page;
    private int pageCount = 1;
    private boolean hasTexture;
    private boolean loading;
    private @Nullable String error;
    private int imageWidth, imageHeight;
    /** Screen (GUI) pixels per image pixel. */
    private double zoom = 1.0;
    /** The image point shown in the middle of the view. */
    private double centerX, centerY;
    private boolean fitNextDraw;
    /** Counts loads, so a slow load that is no longer wanted can be recognised and thrown away. */
    private int generation;

    public boolean hasFile() {
        return file != null;
    }

    public int pageCount() {
        return pageCount;
    }

    public void open(Path newFile) {
        file = newFile;
        name = newFile.getFileName().toString();
        page = 0;
        pageCount = 1;
        load(true);
    }

    public void turnPage(int by) {
        if (file == null || pageCount <= 1) return;
        int target = Math.max(0, Math.min(pageCount - 1, page + by));
        if (target != page) {
            page = target;
            load(false);
        }
    }

    public void fit() {
        fitNextDraw = true;
    }

    private void load(boolean fitAfter) {
        Path target = file;
        if (target == null) return;
        int wanted = ++generation;
        int wantedPage = page;
        loading = true;
        error = null;
        // Reading and decoding can take a moment (big scans, PDFs), so it happens off the main thread.
        CompletableFuture.supplyAsync(() -> {
            try {
                ReferenceLoader.Loaded loaded = ReferenceLoader.load(target, wantedPage);
                NativeImage image = new NativeImage(loaded.width(), loaded.height(), false);
                PatternTextures.copy(loaded.argb(), image);
                return new Decoded(image, loaded.pageCount(), null);
            } catch (Throwable t) {
                String message = t.getMessage();
                return new Decoded(null, 1, message == null || message.isBlank() ? t.getClass().getSimpleName() : message);
            }
        }).thenAccept(decoded -> Minecraft.getInstance().execute(() -> {
            if (wanted != generation) {
                if (decoded.image != null) decoded.image.close();
                return;
            }
            loading = false;
            if (decoded.image == null) {
                error = decoded.error;
                return;
            }
            imageWidth = decoded.image.getWidth();
            imageHeight = decoded.image.getHeight();
            pageCount = decoded.pageCount;
            // smooth scaling: a zoomed-out chart stays readable
            Minecraft.getInstance().getTextureManager().register(TEXTURE, new DynamicTexture(TEXTURE::toString, decoded.image) {
                @Override
                public void upload() {
                    sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
                    super.upload();
                }
            });
            hasTexture = true;
            if (fitAfter) fitNextDraw = true;
        }));
    }

    private record Decoded(@Nullable NativeImage image, int pageCount, @Nullable String error) {}

    public void zoomAt(double mouseX, double mouseY, int x, int y, int width, int height, double factor) {
        if (!hasTexture) return;
        double offsetX = mouseX - (x + width / 2.0), offsetY = mouseY - (y + height / 2.0);
        double imageX = centerX + offsetX / zoom, imageY = centerY + offsetY / zoom;
        zoom = Math.max(MIN_ZOOM, Math.min(MAX_ZOOM, zoom * factor));
        centerX = imageX - offsetX / zoom;
        centerY = imageY - offsetY / zoom;
    }

    public void pan(double dx, double dy) {
        if (!hasTexture) return;
        centerX = Math.max(0, Math.min(imageWidth, centerX - dx / zoom));
        centerY = Math.max(0, Math.min(imageHeight, centerY - dy / zoom));
    }

    public void draw(GuiGraphicsExtractor graphics, Font font, int x, int y, int width, int height) {
        graphics.fill(x, y, x + width, y + height, 0x70000000);
        if (width < 8 || height < 8) return;
        if (hasTexture) {
            if (fitNextDraw) {
                fitNextDraw = false;
                zoom = Math.max(MIN_ZOOM, Math.min((double) width / imageWidth, (double) height / imageHeight));
                centerX = imageWidth / 2.0;
                centerY = imageHeight / 2.0;
            }
            int left = (int) Math.round(x + width / 2.0 - centerX * zoom);
            int top = (int) Math.round(y + height / 2.0 - centerY * zoom);
            int right = left + Math.max(1, (int) Math.round(imageWidth * zoom));
            int bottom = top + Math.max(1, (int) Math.round(imageHeight * zoom));
            graphics.enableScissor(x, y, x + width, y + height);
            graphics.blit(TEXTURE, left, top, right, bottom, 0F, 1F, 0F, 1F);
            graphics.disableScissor();
        }
        String label;
        if (loading) {
            label = Component.translatable("gui.lillianscrossstitch.reference.loading").getString();
        } else if (error != null) {
            label = error;
        } else if (hasTexture) {
            label = name + (pageCount > 1 ? "  " + (page + 1) + "/" + pageCount : "") + "  " + Math.round(zoom * 100) + "%";
        } else {
            graphics.textWithWordWrap(font, Component.translatable("gui.lillianscrossstitch.reference.hint"), x + 4, y + 4, width - 8, 0xFFB8B8B8);
            return;
        }
        label = font.plainSubstrByWidth(label, width - 6);
        graphics.fill(x, y + height - 11, x + font.width(label) + 5, y + height, 0xA0000000);
        graphics.text(font, label, x + 3, y + height - 9, error != null && !loading ? 0xFFFF8080 : 0xFFFFFFFF);
    }

    public void close() {
        generation++;
        loading = false;
        if (hasTexture) {
            Minecraft.getInstance().getTextureManager().release(TEXTURE);
            hasTexture = false;
        }
    }
}
