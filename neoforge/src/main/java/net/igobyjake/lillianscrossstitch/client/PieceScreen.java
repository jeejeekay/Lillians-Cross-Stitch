package net.igobyjake.lillianscrossstitch.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.igobyjake.lillianscrossstitch.LilliansCrossStitch;
import net.igobyjake.lillianscrossstitch.ModComponents;
import net.igobyjake.lillianscrossstitch.network.SetDisplayPayload;
import net.igobyjake.lillianscrossstitch.pattern.DisplaySettings;
import net.igobyjake.lillianscrossstitch.pattern.PatternDraft;
import net.igobyjake.lillianscrossstitch.pattern.StitchPattern;
import net.igobyjake.lillianscrossstitch.pattern.StitchRaster;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

/**
 * What you get by using a finished cross stitch in the air: choose how it is framed. The stitches
 * never move on the cloth; this only picks the stitch size, how much bare cloth shows around the
 * stitching, and where the frame sits (moved a whole cell at a time, so it stays on the grid).
 */
public class PieceScreen extends Screen {
    private static final Identifier PREVIEW = Identifier.fromNamespaceAndPath(LilliansCrossStitch.MOD_ID, "dynamic/piece_preview");
    private static final int PANEL = 150;

    private final InteractionHand hand;
    private boolean round;
    private final PatternDraft draft;
    private DisplaySettings display;
    private boolean previewStale = true;
    private boolean hasPreview;
    private int previewWidth = 1, previewHeight = 1;

    public PieceScreen(InteractionHand hand, boolean round, StitchPattern pattern, DisplaySettings display) {
        super(Component.translatable("gui.lillianscrossstitch.piece.title"));
        this.hand = hand;
        this.round = round;
        this.draft = pattern.toDraft();
        this.display = display;
    }

    /** Opens the screen for the finished piece the player holds in that hand. */
    public static void open(InteractionHand hand) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null) return;
        ItemStack stack = minecraft.player.getItemInHand(hand);
        StitchPattern pattern = stack.get(ModComponents.PATTERN.get());
        if (pattern == null) return;
        minecraft.gui.setScreen(new PieceScreen(hand, ModComponents.isRound(stack), pattern, stack.getOrDefault(ModComponents.DISPLAY.get(), DisplaySettings.DEFAULT)));
    }

    private void change(DisplaySettings changed) {
        display = changed;
        previewStale = true;
        this.rebuildWidgets();
    }

    @Override
    protected void init() {
        int x = this.width - PANEL - 8, y = 30;
        // the frame's shape
        this.addRenderableWidget(Button.builder(Component.translatable(round ? "gui.lillianscrossstitch.piece.shape.round" : "gui.lillianscrossstitch.piece.shape.square"), _ -> {
            round = !round;
            change(display);
        }).bounds(x, y, PANEL, 20).tooltip(Tooltip.create(Component.translatable("gui.lillianscrossstitch.piece.shape.tooltip"))).build());
        y += 26;
        // stitch size: smaller stitches (a smaller piece) or bigger
        this.addRenderableWidget(Button.builder(Component.literal("-"), _ -> change(display.smaller())).bounds(x, y, 20, 20)
                .tooltip(Tooltip.create(Component.translatable("gui.lillianscrossstitch.piece.smaller.tooltip"))).build()).active = display.canShrink();
        this.addRenderableWidget(Button.builder(Component.literal("+"), _ -> change(display.bigger())).bounds(x + PANEL - 20, y, 20, 20)
                .tooltip(Tooltip.create(Component.translatable("gui.lillianscrossstitch.piece.bigger.tooltip"))).build()).active = display.canGrow();
        y += 26;
        // bare cloth around the stitching
        this.addRenderableWidget(Button.builder(Component.literal("-"), _ -> change(display.withMargin(display.margin() - 1))).bounds(x, y, 20, 20).build()).active = display.margin() > 0;
        this.addRenderableWidget(Button.builder(Component.literal("+"), _ -> change(display.withMargin(display.margin() + 1))).bounds(x + PANEL - 20, y, 20, 20).build()).active = display.margin() < DisplaySettings.MAX_MARGIN;
        y += 34;
        // moving the frame over the cloth: one row of arrows
        int left = x + PANEL / 2 - 43;
        this.addRenderableWidget(Button.builder(Component.literal("<"), _ -> change(display.moved(-1, 0))).bounds(left, y, 20, 20).build());
        this.addRenderableWidget(Button.builder(Component.literal("^"), _ -> change(display.moved(0, -1))).bounds(left + 22, y, 20, 20).build());
        this.addRenderableWidget(Button.builder(Component.literal("v"), _ -> change(display.moved(0, 1))).bounds(left + 44, y, 20, 20).build());
        this.addRenderableWidget(Button.builder(Component.literal(">"), _ -> change(display.moved(1, 0))).bounds(left + 66, y, 20, 20).build());
        y += 24;
        this.addRenderableWidget(Button.builder(Component.translatable("gui.lillianscrossstitch.piece.centre"), _ -> change(display.centred()))
                .bounds(x, y, PANEL, 20).tooltip(Tooltip.create(Component.translatable("gui.lillianscrossstitch.piece.centre.tooltip"))).build()).active = display.dx() != 0 || display.dy() != 0;

        int bottom = this.height - 28;
        this.addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, _ -> {
            if (this.minecraft.getConnection() != null) {
                ClientPacketDistributor.sendToServer(new SetDisplayPayload(hand == InteractionHand.MAIN_HAND, display, round));
            }
            this.onClose();
        }).bounds(x, bottom, PANEL / 2 - 2, 20).build());
        this.addRenderableWidget(Button.builder(CommonComponents.GUI_CANCEL, _ -> this.onClose()).bounds(x + PANEL / 2 + 2, bottom, PANEL / 2 - 2, 20).build());
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTicks) {
        if (previewStale) {
            previewStale = false;
            StitchRaster.Image image = StitchRaster.drawFramed(draft, round, display, StitchRaster.NO_TWINKLE);
            previewWidth = image.width();
            previewHeight = image.height();
            this.minecraft.getTextureManager().register(PREVIEW, new DynamicTexture(PREVIEW::toString, PatternTextures.toNative(image)));
            hasPreview = true;
        }
        super.extractRenderState(graphics, mouseX, mouseY, partialTicks);
        graphics.centeredText(this.font, this.title, this.width / 2, 10, 0xFFFFFFFF);

        // the piece, as big as fits on the left
        int roomX = 10, roomY = 30, roomWidth = this.width - PANEL - 28, roomHeight = this.height - 40;
        float fit = Math.min((float) roomWidth / previewWidth, (float) roomHeight / previewHeight);
        int w = Math.max(1, Math.round(previewWidth * fit)), h = Math.max(1, Math.round(previewHeight * fit));
        int left = roomX + (roomWidth - w) / 2, top = roomY + (roomHeight - h) / 2;
        if (hasPreview) graphics.blit(PREVIEW, left, top, left + w, top + h, 0F, 1F, 0F, 1F);

        int x = this.width - PANEL - 8;
        graphics.centeredText(this.font, Component.translatable("gui.lillianscrossstitch.piece.size", Math.round(display.stitchesPerBlock())), x + PANEL / 2, 62, 0xFFFFFFFF);
        graphics.centeredText(this.font, Component.translatable("gui.lillianscrossstitch.piece.margin", display.margin()), x + PANEL / 2, 88, 0xFFFFFFFF);
        graphics.centeredText(this.font, Component.translatable("gui.lillianscrossstitch.piece.move"), x + PANEL / 2, 106, 0xFFD0D0D0);
        float blocksPerPixel = display.scaleFactor() / StitchRaster.PIXELS_PER_BLOCK;
        String size = String.format("%.2f x %.2f", previewWidth * blocksPerPixel, previewHeight * blocksPerPixel);
        graphics.centeredText(this.font, Component.translatable("gui.lillianscrossstitch.piece.blocks", size), x + PANEL / 2, 168, 0xFFD0D0D0);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int key = event.key();
        int step = event.hasShiftDown() ? 8 : 1;
        if (key == InputConstants.getKey("key.keyboard.left").getValue()) change(display.moved(-step, 0));
        else if (key == InputConstants.getKey("key.keyboard.right").getValue()) change(display.moved(step, 0));
        else if (key == InputConstants.getKey("key.keyboard.up").getValue()) change(display.moved(0, -step));
        else if (key == InputConstants.getKey("key.keyboard.down").getValue()) change(display.moved(0, step));
        else return super.keyPressed(event);
        return true;
    }

    @Override
    public void removed() {
        if (hasPreview) {
            this.minecraft.getTextureManager().release(PREVIEW);
            hasPreview = false;
        }
        super.removed();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
