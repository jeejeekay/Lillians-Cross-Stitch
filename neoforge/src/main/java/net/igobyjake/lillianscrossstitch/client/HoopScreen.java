package net.igobyjake.lillianscrossstitch.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.NativeImage;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import net.igobyjake.lillianscrossstitch.LilliansCrossStitch;
import net.igobyjake.lillianscrossstitch.ModComponents;
import net.igobyjake.lillianscrossstitch.network.SaveHoopPayload;
import net.igobyjake.lillianscrossstitch.pattern.Floss;
import net.igobyjake.lillianscrossstitch.pattern.FlossPalette;
import net.igobyjake.lillianscrossstitch.pattern.OxsFormat;
import net.igobyjake.lillianscrossstitch.pattern.PatternDraft;
import net.igobyjake.lillianscrossstitch.pattern.StitchLine;
import net.igobyjake.lillianscrossstitch.pattern.StitchPattern;
import net.igobyjake.lillianscrossstitch.pattern.StitchRaster;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.jspecify.annotations.Nullable;

/**
 * The stitching screen you get by using a hoop.
 *
 * <p>Left: the cloth, 64x64 cells. Left click (or drag) stitches with the chosen colour, right click
 * unpicks, middle click picks up the colour under the cursor. In line mode you drag from one cell
 * corner to another to sew a line, and right click removes the nearest line.
 *
 * <p>Right: the colour box (type a DMC number, part of a colour name, or #RRGGBB for the closest
 * thread), the colours used recently, and the pattern viewer for a picture or PDF you are working
 * from (wheel to zoom, drag to move).
 */
public class HoopScreen extends Screen {
    private static final Identifier CLOTH_TEXTURE = Identifier.fromNamespaceAndPath(LilliansCrossStitch.MOD_ID, "dynamic/hoop_cloth");
    private static final Identifier RING_TEXTURE = Identifier.fromNamespaceAndPath(LilliansCrossStitch.MOD_ID, "dynamic/hoop_ring");

    private static final int SIZE = PatternDraft.SIZE;
    private static final int KEY_Z = InputConstants.getKey("key.keyboard.z").getValue();
    // mouse buttons are not numbered 0, 1, 2 any more, so always go through the game's own names
    private static final int LEFT = InputConstants.MOUSE_BUTTON_LEFT;
    private static final int RIGHT = InputConstants.MOUSE_BUTTON_RIGHT;
    private static final int MIDDLE = InputConstants.MOUSE_BUTTON_MIDDLE;
    private static final int TOP = 26;
    private static final int MARGIN = 6;
    /** Thickness of the hoop drawn around the cloth. */
    private static final int HOOP = 6;
    private static final int MATCH_ROWS = 5;
    private static final int ROW_HEIGHT = 12;
    private static final int SWATCH = 12;
    private static final int MAX_RECENT = 16;
    private static final int MAX_UNDO = 40;
    /** The hoop's wood, from its inner edge outwards. One colour per pixel of thickness. */
    private static final int[] WOOD = { 0xFF5A3D22, 0xFF8A6238, 0xFFB08A52, 0xFFC29A5E, 0xFF8A6238, 0xFF4A3119 };

    /** Colours used lately, newest first. Kept for the whole play session so every hoop offers them. */
    private static final List<Floss> RECENT = new ArrayList<>();

    private final InteractionHand hand;
    private final boolean round;
    private final PatternDraft draft;
    private final Deque<PatternDraft> undo = new ArrayDeque<>();
    private final long[] stitchedAt = new long[PatternDraft.CELLS];
    private final int[] pixels = new int[StitchRaster.PIXELS * StitchRaster.PIXELS];
    private final ReferenceView reference = new ReferenceView();

    private Floss color;
    private boolean lineMode;
    private boolean referenceBig;
    private String colorText = "";
    private List<Floss> matches = List.of();

    private @Nullable DynamicTexture clothTexture;
    private boolean clothDirty = true;
    private boolean animating;
    private int ringSize;

    // layout, worked out in init()
    private int cell, clothSize, clothX, clothY;
    private int panelX, panelWidth, matchY, recentY, recentColumns;
    private int viewX, viewY, viewWidth, viewHeight;
    private @Nullable EditBox titleBox;
    private @Nullable EditBox colorBox;

    // what the mouse is in the middle of doing
    private int strokeButton = -1;
    private int lastCellX, lastCellY;
    private @Nullable PatternDraft beforeStroke;
    private int lineStartX = -1, lineStartY = -1;
    private boolean panning;

    /** True while one of our own sub screens (file list) is in front, so this screen is coming back. */
    private boolean keepAlive;
    /** True once the cloth has been taken off the hoop: nothing more may be sent. */
    private boolean takenOff;
    private boolean released;
    private String status = "";
    private long statusUntil;

    public HoopScreen(InteractionHand hand, boolean round, StitchPattern pattern) {
        super(Component.translatable("gui.lillianscrossstitch.hoop.title"));
        this.hand = hand;
        this.round = round;
        this.draft = pattern.toDraft();
        for (Floss floss : draft.palette) {
            if (RECENT.size() >= MAX_RECENT) break;
            if (!RECENT.contains(floss)) RECENT.add(floss);
        }
        this.color = RECENT.isEmpty() ? FlossPalette.BLACK : RECENT.get(0);
    }

    /** Opens the screen for the hoop the player holds in that hand. */
    public static void open(InteractionHand hand, boolean round) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null) return;
        StitchPattern pattern = minecraft.player.getItemInHand(hand).get(ModComponents.PATTERN.get());
        minecraft.gui.setScreen(new HoopScreen(hand, round, pattern == null ? StitchPattern.EMPTY : pattern));
    }

    // ---------------------------------------------------------------- layout

    @Override
    protected void init() {
        keepAlive = false;
        released = false;
        int bottom = this.height - MARGIN;
        int roomHigh = bottom - TOP - 2 * HOOP;
        int roomWide = this.width / 2 - 2 * HOOP - MARGIN;
        cell = Math.max(1, Math.min(roomHigh, roomWide) / SIZE);
        clothSize = cell * SIZE;
        clothX = MARGIN + HOOP;
        clothY = TOP + HOOP + Math.max(0, (roomHigh - clothSize) / 2);
        panelX = clothX + clothSize + HOOP + 8;
        panelWidth = Math.max(60, this.width - panelX - MARGIN);

        // top row: name and the buttons that act on the whole piece
        int x = MARGIN;
        titleBox = new EditBox(this.font, x, 3, 104, 20, Component.translatable("gui.lillianscrossstitch.hoop.name"));
        titleBox.setMaxLength(PatternDraft.MAX_TITLE_LENGTH);
        titleBox.setValue(draft.title);
        titleBox.setHint(Component.translatable("gui.lillianscrossstitch.hoop.name"));
        titleBox.setResponder(text -> draft.title = text);
        this.addRenderableWidget(titleBox);
        x += 108;
        x = topButton(x, 40, "save", () -> saveFile());
        x = topButton(x, 40, "load", () -> openPicker(Component.translatable("gui.lillianscrossstitch.files.patterns"), ModFolders.patterns(), List.of(OxsFormat.EXTENSION), this::loadPattern));
        x = topButton(x, 40, "undo", this::undo);
        x = topButton(x, 40, "clear", this::clearCloth);
        x = topButton(x, 74, "take_off", this::takeOff);
        topButton(x, 40, "done", this::onClose);

        // colour box
        int boxWidth = Math.min(84, panelWidth - 22);
        colorBox = new EditBox(this.font, panelX, TOP, boxWidth, 18, Component.translatable("gui.lillianscrossstitch.hoop.color"));
        colorBox.setMaxLength(32);
        colorBox.setValue(colorText);
        colorBox.setHint(Component.translatable("gui.lillianscrossstitch.hoop.color"));
        colorBox.setResponder(text -> {
            colorText = text;
            matches = FlossPalette.search(text, MATCH_ROWS);
        });
        this.addRenderableWidget(colorBox);
        matches = FlossPalette.search(colorText, MATCH_ROWS);

        matchY = TOP + 22;
        recentColumns = Math.max(1, Math.min(MAX_RECENT, panelWidth / SWATCH));
        int recentRows = (MAX_RECENT + recentColumns - 1) / recentColumns;
        recentY = matchY + MATCH_ROWS * ROW_HEIGHT + 12;
        int buttonsY = referenceBig ? bottom - 20 : recentY + recentRows * SWATCH + 4;
        viewX = panelX;
        viewWidth = panelWidth;
        viewY = referenceBig ? matchY : buttonsY + 24;
        viewHeight = Math.max(0, (referenceBig ? buttonsY - 4 : bottom) - viewY);

        // tool row
        int bx = panelX;
        bx = toolButton(bx, buttonsY, 52, Component.translatable(lineMode ? "gui.lillianscrossstitch.hoop.mode.lines" : "gui.lillianscrossstitch.hoop.mode.stitch"), "mode", () -> {
            lineMode = !lineMode;
            this.rebuildWidgets();
        });
        bx = toolButton(bx, buttonsY, 58, Component.translatable("gui.lillianscrossstitch.hoop.reference"), "reference",
                () -> openPicker(Component.translatable("gui.lillianscrossstitch.files.reference"), ModFolders.reference(), ReferenceLoader.EXTENSIONS, reference::open));
        bx = toolButton(bx, buttonsY, 16, Component.literal("<"), "previous_page", () -> reference.turnPage(-1));
        bx = toolButton(bx, buttonsY, 16, Component.literal(">"), "next_page", () -> reference.turnPage(1));
        bx = toolButton(bx, buttonsY, 24, Component.translatable("gui.lillianscrossstitch.hoop.fit"), "fit", reference::fit);
        toolButton(bx, buttonsY, 16, Component.literal(referenceBig ? "-" : "+"), "bigger", () -> {
            referenceBig = !referenceBig;
            reference.fit();
            this.rebuildWidgets();
        });

        ensureTextures();
    }

    private int topButton(int x, int width, String key, Runnable action) {
        this.addRenderableWidget(Button.builder(Component.translatable("gui.lillianscrossstitch.hoop." + key), _ -> action.run())
                .bounds(x, 3, width, 20)
                .tooltip(Tooltip.create(Component.translatable("gui.lillianscrossstitch.hoop." + key + ".tooltip")))
                .build());
        return x + width + 2;
    }

    private int toolButton(int x, int y, int width, Component label, String key, Runnable action) {
        this.addRenderableWidget(Button.builder(label, _ -> action.run())
                .bounds(x, y, width, 20)
                .tooltip(Tooltip.create(Component.translatable("gui.lillianscrossstitch.hoop." + key + ".tooltip")))
                .build());
        return x + width + 2;
    }

    private void ensureTextures() {
        if (clothTexture == null) {
            clothTexture = new DynamicTexture(() -> "Cross stitch hoop cloth", StitchRaster.PIXELS, StitchRaster.PIXELS, false);
            this.minecraft.getTextureManager().register(CLOTH_TEXTURE, clothTexture);
            clothDirty = true;
        }
        if (round) {
            // the wooden ring is drawn once into a texture (again whenever the window changes size)
            int size = clothSize + 2 * HOOP;
            if (size != ringSize) {
                ringSize = size;
                NativeImage ring = new NativeImage(size, size, true);
                double middle = size / 2.0, inner = clothSize / 2.0;
                for (int y = 0; y < size; y++) {
                    for (int x = 0; x < size; x++) {
                        double dx = x + 0.5 - middle, dy = y + 0.5 - middle;
                        double depth = Math.sqrt(dx * dx + dy * dy) - inner;
                        ring.setPixel(x, y, depth >= 0 && depth < HOOP ? WOOD[(int) depth] : 0);
                    }
                }
                this.minecraft.getTextureManager().register(RING_TEXTURE, new DynamicTexture(() -> "Cross stitch hoop ring", ring));
            }
        }
    }

    private void releaseTextures() {
        if (released) return;
        released = true;
        this.minecraft.getTextureManager().release(CLOTH_TEXTURE);
        clothTexture = null;
        if (ringSize != 0) {
            this.minecraft.getTextureManager().release(RING_TEXTURE);
            ringSize = 0;
        }
        reference.close();
    }

    // ---------------------------------------------------------------- drawing

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTicks) {
        long now = System.currentTimeMillis();
        if (clothTexture != null && (clothDirty || animating)) {
            animating = StitchRaster.drawCloth(draft, pixels, round, stitchedAt, now);
            NativeImage image = clothTexture.getPixels();
            if (image != null) {
                PatternTextures.copy(pixels, image);
                clothTexture.upload();
            }
            clothDirty = false;
        }

        drawHoop(graphics);
        graphics.blit(CLOTH_TEXTURE, clothX, clothY, clothX + clothSize, clothY + clothSize, 0F, 1F, 0F, 1F);
        drawGuides(graphics);
        drawCursor(graphics, mouseX, mouseY);
        drawColorPanel(graphics, mouseX, mouseY);
        if (!referenceBig || matches.isEmpty()) {
            reference.draw(graphics, this.font, viewX, viewY, viewWidth, viewHeight);
        } else {
            // the big viewer leaves room for the colour matches while a colour is being typed
            int taken = MATCH_ROWS * ROW_HEIGHT + 2;
            reference.draw(graphics, this.font, viewX, viewY + taken, viewWidth, Math.max(0, viewHeight - taken));
        }
        if (!status.isEmpty() && now < statusUntil) {
            String line = this.font.plainSubstrByWidth(status, Math.max(20, clothSize - 8));
            graphics.fill(clothX, clothY, clothX + this.font.width(line) + 8, clothY + 13, 0xD0000000);
            graphics.text(this.font, line, clothX + 4, clothY + 3, 0xFFFFE080);
        }
        super.extractRenderState(graphics, mouseX, mouseY, partialTicks);
    }

    private void drawHoop(GuiGraphicsExtractor graphics) {
        if (round) {
            if (ringSize != 0) {
                graphics.blit(RING_TEXTURE, clothX - HOOP, clothY - HOOP, clothX - HOOP + ringSize, clothY - HOOP + ringSize, 0F, 1F, 0F, 1F);
            }
            return;
        }
        // the comically square hoop: nested squares of wood
        for (int inset = HOOP; inset >= 1; inset--) {
            graphics.fill(clothX - inset, clothY - inset, clothX + clothSize + inset, clothY + clothSize + inset, WOOD[inset - 1]);
        }
    }

    /** The heavier lines every ten cells that charts have, so cells are easy to count. */
    private void drawGuides(GuiGraphicsExtractor graphics) {
        // counted out from the middle (cell 32), like the bold lines on a printed chart
        for (int i = 2; i < SIZE; i += 10) {
            int reach = round ? (int) Math.sqrt(Math.max(0, 32.0 * 32.0 - (i - 32.0) * (i - 32.0))) : 32;
            int color = i == 32 ? 0x50000000 : 0x28000000;
            int p = i * cell;
            graphics.fill(clothX + p, clothY + (32 - reach) * cell, clothX + p + 1, clothY + (32 + reach) * cell, color);
            graphics.fill(clothX + (32 - reach) * cell, clothY + p, clothX + (32 + reach) * cell, clothY + p + 1, color);
        }
    }

    private void drawCursor(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        if (!overCloth(mouseX, mouseY) && lineStartX < 0) return;
        if (lineMode) {
            int cornerX = corner(mouseX - clothX), cornerY = corner(mouseY - clothY);
            int px = clothX + cornerX * cell, py = clothY + cornerY * cell;
            if (lineStartX >= 0) {
                int sx = clothX + lineStartX * cell, sy = clothY + lineStartY * cell;
                int steps = Math.max(1, Math.max(Math.abs(px - sx), Math.abs(py - sy)));
                int lineColor = 0xFF000000 | color.rgb();
                for (int s = 0; s <= steps; s++) {
                    int lx = sx + (px - sx) * s / steps, ly = sy + (py - sy) * s / steps;
                    graphics.fill(lx, ly, lx + 1, ly + 1, lineColor);
                }
            }
            graphics.fill(px - 1, py - 1, px + 2, py + 2, 0xFFFFFFFF);
            graphics.fill(px, py, px + 1, py + 1, 0xFF000000);
            return;
        }
        int cellX = cellAt(mouseX - clothX), cellY = cellAt(mouseY - clothY);
        if (!PatternDraft.inside(cellX, cellY) || (round && !StitchRaster.insideRound(cellX, cellY))) return;
        graphics.outline(clothX + cellX * cell - 1, clothY + cellY * cell - 1, cell + 2, cell + 2, 0xFFFFFFFF);
        Floss under = draft.flossAt(cellX, cellY);
        if (under != null && strokeButton < 0) {
            graphics.setTooltipForNextFrame(this.font, Component.literal(under.label()), mouseX, mouseY);
        }
    }

    private void drawColorPanel(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        // the colour in use, next to the box
        int boxRight = colorBox != null ? colorBox.getRight() : panelX;
        swatch(graphics, boxRight + 4, TOP, 18, color);
        String current = this.font.plainSubstrByWidth(color.label(), Math.max(0, panelX + panelWidth - boxRight - 28));
        graphics.text(this.font, current, boxRight + 26, TOP + 5, 0xFFFFFFFF);
        if (mouseX >= boxRight + 4 && mouseX < panelX + panelWidth && mouseY >= TOP && mouseY < TOP + 18) {
            graphics.setTooltipForNextFrame(this.font, Component.literal(color.label() + "  #" + color.hex()), mouseX, mouseY);
        }

        if (!matches.isEmpty()) {
            graphics.fill(panelX, matchY - 1, panelX + panelWidth, matchY + MATCH_ROWS * ROW_HEIGHT + 1, 0xC0000000);
            for (int i = 0; i < matches.size(); i++) {
                Floss floss = matches.get(i);
                int y = matchY + i * ROW_HEIGHT;
                boolean hovered = mouseX >= panelX && mouseX < panelX + panelWidth && mouseY >= y && mouseY < y + ROW_HEIGHT;
                if (hovered) graphics.fill(panelX, y, panelX + panelWidth, y + ROW_HEIGHT, 0x40FFFFFF);
                swatch(graphics, panelX + 1, y + 1, ROW_HEIGHT - 2, floss);
                graphics.text(this.font, this.font.plainSubstrByWidth(floss.label(), panelWidth - ROW_HEIGHT - 4), panelX + ROW_HEIGHT + 2, y + 2, i == 0 ? 0xFFFFFFFF : 0xFFD0D0D0);
            }
        } else if (!referenceBig) {
            Component hint = Component.translatable(colorText.isBlank() ? "gui.lillianscrossstitch.hoop.color.hint" : "gui.lillianscrossstitch.hoop.color.none");
            graphics.textWithWordWrap(this.font, hint, panelX, matchY + 2, panelWidth, 0xFFA8A8A8);
        }

        if (!referenceBig) {
            graphics.text(this.font, Component.translatable("gui.lillianscrossstitch.hoop.recent"), panelX, recentY - 10, 0xFFD0D0D0);
            for (int i = 0; i < RECENT.size(); i++) {
                int x = panelX + (i % recentColumns) * SWATCH, y = recentY + (i / recentColumns) * SWATCH;
                Floss floss = RECENT.get(i);
                swatch(graphics, x, y, SWATCH - 1, floss);
                if (mouseX >= x && mouseX < x + SWATCH && mouseY >= y && mouseY < y + SWATCH) {
                    graphics.outline(x - 1, y - 1, SWATCH + 1, SWATCH + 1, 0xFFFFFFFF);
                    graphics.setTooltipForNextFrame(this.font, Component.literal(floss.label()), mouseX, mouseY);
                }
            }
        }
    }

    /** A little square of thread colour, drawn like a stitch so it shows the same shading as the cloth. */
    private static void swatch(GuiGraphicsExtractor graphics, int x, int y, int size, Floss floss) {
        graphics.fill(x, y, x + size, y + size, 0xFF000000);
        graphics.fill(x + 1, y + 1, x + size - 1, y + size - 1, 0xFF000000 | floss.rgb());
        int light = StitchRaster.lighter(floss.rgb()), dark = StitchRaster.darker(floss.rgb());
        for (int i = 1; i < size - 1; i++) {
            graphics.fill(x + i, y + i, x + i + 1, y + i + 1, dark);
            graphics.fill(x + i, y + size - 1 - i, x + i + 1, y + size - i, light);
        }
    }

    // ---------------------------------------------------------------- mouse and keys

    private boolean overCloth(double mouseX, double mouseY) {
        return mouseX >= clothX && mouseY >= clothY && mouseX < clothX + clothSize && mouseY < clothY + clothSize;
    }

    private boolean overView(double mouseX, double mouseY) {
        return mouseX >= viewX && mouseY >= viewY && mouseX < viewX + viewWidth && mouseY < viewY + viewHeight;
    }

    private int cellAt(double offset) {
        return (int) Math.floor(offset / cell);
    }

    private int corner(double offset) {
        return Math.max(0, Math.min(SIZE, (int) Math.round(offset / cell)));
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (super.mouseClicked(event, doubleClick)) return true;
        double mouseX = event.x(), mouseY = event.y();
        int button = event.button();
        this.setFocused(null);

        // a colour match or a recent colour
        if (button == LEFT && mouseX >= panelX && mouseX < panelX + panelWidth) {
            if (!matches.isEmpty() && mouseY >= matchY && mouseY < matchY + matches.size() * ROW_HEIGHT) {
                pickMatch((int) ((mouseY - matchY) / ROW_HEIGHT));
                return true;
            }
            if (!referenceBig && mouseY >= recentY) {
                int column = (int) ((mouseX - panelX) / SWATCH), row = (int) ((mouseY - recentY) / SWATCH);
                int index = row * recentColumns + column;
                if (column < recentColumns && index < RECENT.size()) {
                    setColor(RECENT.get(index));
                    return true;
                }
            }
        }

        if (overCloth(mouseX, mouseY)) {
            if (lineMode) {
                if (button == LEFT) {
                    lineStartX = corner(mouseX - clothX);
                    lineStartY = corner(mouseY - clothY);
                } else if (button == RIGHT) {
                    removeLineNear((mouseX - clothX) / cell, (mouseY - clothY) / cell);
                }
                return true;
            }
            int cellX = cellAt(mouseX - clothX), cellY = cellAt(mouseY - clothY);
            if (button == MIDDLE) {
                Floss under = draft.flossAt(cellX, cellY);
                if (under != null) setColor(under);
                return true;
            }
            if (button == LEFT || button == RIGHT) {
                strokeButton = button;
                beforeStroke = draft.copy();
                lastCellX = cellX;
                lastCellY = cellY;
                touch(cellX, cellY);
                return true;
            }
        }

        if (button == LEFT && overView(mouseX, mouseY)) {
            panning = true;
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        if (strokeButton >= 0) {
            int cellX = cellAt(event.x() - clothX), cellY = cellAt(event.y() - clothY);
            // walk every cell between the last one and this one, so a fast drag leaves no gaps
            int steps = Math.max(Math.abs(cellX - lastCellX), Math.abs(cellY - lastCellY));
            for (int s = 1; s <= steps; s++) {
                touch(lastCellX + Math.round((cellX - lastCellX) * s / (float) steps), lastCellY + Math.round((cellY - lastCellY) * s / (float) steps));
            }
            lastCellX = cellX;
            lastCellY = cellY;
            return true;
        }
        if (panning) {
            reference.pan(dragX, dragY);
            return true;
        }
        if (lineStartX >= 0) return true;
        return super.mouseDragged(event, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (strokeButton >= 0) {
            strokeButton = -1;
            beforeStroke = null;
        }
        panning = false;
        if (lineStartX >= 0) {
            int endX = corner(event.x() - clothX), endY = corner(event.y() - clothY);
            if (endX != lineStartX || endY != lineStartY) addLine(lineStartX, lineStartY, endX, endY);
            lineStartX = -1;
        }
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (overView(mouseX, mouseY) && scrollY != 0) {
            reference.zoomAt(mouseX, mouseY, viewX, viewY, viewWidth, viewHeight, Math.pow(1.2, scrollY));
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        boolean typing = (colorBox != null && colorBox.isFocused()) || (titleBox != null && titleBox.isFocused());
        if (colorBox != null && colorBox.isFocused() && event.isConfirmation() && !matches.isEmpty()) {
            pickMatch(0);
            return true;
        }
        if (!typing && event.hasControlDown() && event.key() == KEY_Z) {
            undo();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public void onFilesDrop(List<Path> files) {
        if (files.isEmpty()) return;
        Path file = files.get(0);
        String name = file.getFileName().toString().toLowerCase(Locale.ROOT);
        if (name.endsWith(OxsFormat.EXTENSION)) {
            loadPattern(file);
        } else if (ReferenceLoader.isSupported(file)) {
            reference.open(file);
        } else {
            say(Component.translatable("gui.lillianscrossstitch.hoop.status.unknown_file").getString());
        }
    }

    // ---------------------------------------------------------------- changing the cloth

    private void rememberForUndo(PatternDraft before) {
        undo.push(before);
        while (undo.size() > MAX_UNDO) undo.removeLast();
    }

    /** Stitches or unpicks one cell as part of the stroke in progress. */
    private void touch(int cellX, int cellY) {
        if (!PatternDraft.inside(cellX, cellY) || (round && !StitchRaster.insideRound(cellX, cellY))) return;
        boolean changed;
        if (strokeButton == LEFT) {
            changed = draft.stitch(cellX, cellY, color);
            if (!changed && draft.palette.size() >= PatternDraft.MAX_COLORS && !color.equals(draft.flossAt(cellX, cellY))) {
                say(Component.translatable("gui.lillianscrossstitch.hoop.status.too_many_colors").getString());
            }
        } else {
            changed = draft.erase(cellX, cellY);
        }
        if (!changed) return;
        if (beforeStroke != null) {
            rememberForUndo(beforeStroke);
            beforeStroke = null;
        }
        stitchedAt[cellY * SIZE + cellX] = strokeButton == LEFT ? System.currentTimeMillis() : 0;
        clothDirty = true;
    }

    private void addLine(int x1, int y1, int x2, int y2) {
        if (draft.lines.size() >= PatternDraft.MAX_LINES) {
            say(Component.translatable("gui.lillianscrossstitch.hoop.status.too_many_lines").getString());
            return;
        }
        PatternDraft before = draft.copy();
        int index = draft.indexOf(color);
        if (index < 0) {
            say(Component.translatable("gui.lillianscrossstitch.hoop.status.too_many_colors").getString());
            return;
        }
        rememberForUndo(before);
        draft.lines.add(new StitchLine(x1, y1, x2, y2, index));
        clothDirty = true;
    }

    private void removeLineNear(double x, double y) {
        int nearest = -1;
        double best = 1.5 * 1.5;
        for (int i = 0; i < draft.lines.size(); i++) {
            double distance = draft.lines.get(i).distanceSq(x, y);
            if (distance < best) {
                best = distance;
                nearest = i;
            }
        }
        if (nearest < 0) return;
        rememberForUndo(draft.copy());
        draft.lines.remove(nearest);
        clothDirty = true;
    }

    private void undo() {
        if (undo.isEmpty()) return;
        PatternDraft previous = undo.pop();
        previous.title = draft.title;
        draft.set(previous);
        Arrays.fill(stitchedAt, 0);
        clothDirty = true;
    }

    private void clearCloth() {
        if (draft.isBlank()) return;
        rememberForUndo(draft.copy());
        String title = draft.title;
        draft.clear();
        draft.title = title;
        Arrays.fill(stitchedAt, 0);
        clothDirty = true;
    }

    private void setColor(Floss floss) {
        color = floss;
        RECENT.remove(floss);
        RECENT.add(0, floss);
        while (RECENT.size() > MAX_RECENT) RECENT.remove(RECENT.size() - 1);
    }

    private void pickMatch(int index) {
        if (index < 0 || index >= matches.size()) return;
        setColor(matches.get(index));
        if (colorBox != null) colorBox.setValue("");
    }

    private void say(String message) {
        status = message;
        statusUntil = System.currentTimeMillis() + 5000;
    }

    // ---------------------------------------------------------------- files

    private void saveFile() {
        try {
            Path file = ModFolders.patterns().resolve(OxsFormat.fileName(draft.title));
            OxsFormat.write(draft, file);
            say(Component.translatable("gui.lillianscrossstitch.hoop.status.saved", file.getFileName().toString()).getString());
        } catch (Exception e) {
            say(Component.translatable("gui.lillianscrossstitch.hoop.status.save_failed", String.valueOf(e.getMessage())).getString());
        }
    }

    private void loadPattern(Path file) {
        try {
            PatternDraft loaded = OxsFormat.read(file);
            if (loaded.title.isEmpty()) {
                String name = file.getFileName().toString();
                loaded.title = name.substring(0, Math.max(0, name.length() - OxsFormat.EXTENSION.length()));
                if (loaded.title.length() > PatternDraft.MAX_TITLE_LENGTH) loaded.title = loaded.title.substring(0, PatternDraft.MAX_TITLE_LENGTH);
            }
            rememberForUndo(draft.copy());
            draft.set(loaded);
            Arrays.fill(stitchedAt, 0);
            clothDirty = true;
            if (titleBox != null) titleBox.setValue(draft.title);
            for (Floss floss : draft.palette) {
                if (RECENT.size() >= MAX_RECENT) break;
                if (!RECENT.contains(floss)) RECENT.add(floss);
            }
            say(Component.translatable("gui.lillianscrossstitch.hoop.status.loaded", file.getFileName().toString()).getString());
        } catch (Exception e) {
            say(Component.translatable("gui.lillianscrossstitch.hoop.status.load_failed", String.valueOf(e.getMessage())).getString());
        }
    }

    private void openPicker(Component title, Path folder, List<String> extensions, java.util.function.Consumer<Path> onPick) {
        // the work is sent to the server first, so nothing is lost if the game closes the file list for us
        send(false);
        keepAlive = true;
        this.minecraft.gui.setScreen(new FilePickerScreen(this, title, folder, extensions, onPick));
    }

    // ---------------------------------------------------------------- saving to the hoop

    private void send(boolean takeOff) {
        if (takenOff || this.minecraft.getConnection() == null) return;
        if (takeOff) takenOff = true;
        try {
            ClientPacketDistributor.sendToServer(new SaveHoopPayload(hand == InteractionHand.MAIN_HAND, StitchPattern.fromDraft(draft), takeOff));
        } catch (RuntimeException ignored) {
            // the connection is going away; the hoop keeps what was last sent
        }
    }

    private void takeOff() {
        send(true);
        this.onClose();
    }

    @Override
    public void onClose() {
        // removed() below does the saving and tidying up
        this.minecraft.gui.setScreen(null);
    }

    @Override
    public void removed() {
        // reached when the player closes the screen and when the game closes it (death, leaving the world)
        if (!keepAlive && !released) {
            send(false);
            releaseTextures();
        }
        super.removed();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
