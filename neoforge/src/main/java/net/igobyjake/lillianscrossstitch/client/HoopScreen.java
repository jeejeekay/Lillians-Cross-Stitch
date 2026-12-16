package net.igobyjake.lillianscrossstitch.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.NativeImage;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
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
import net.minecraft.client.gui.screens.ConfirmScreen;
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
 * <p>Left: the hoop, showing a 64x64 part of the 128x128 cloth. The arrows on its four sides, the
 * arrow keys, the mouse wheel and the little map move it over the cloth. Left click (or drag)
 * stitches with the chosen colour, right click unpicks, middle click picks up the colour under the
 * cursor. In line mode you drag from one cell corner to another to sew a line, and right click
 * removes the nearest line.
 *
 * <p>Right: the colour box (type a DMC number, part of a colour name, or #RRGGBB for the closest
 * thread), the colours used recently, and the pattern viewer for a picture or PDF you are working
 * from (wheel to zoom, drag to move).
 *
 * <p>The cloth is drawn in whole screen pixels: every cloth pixel is the same number of screen
 * pixels, so each cell is exactly 4x4 of them and the weave lines up with the stitches.
 */
public class HoopScreen extends Screen {
    private static final Identifier CLOTH_TEXTURE = Identifier.fromNamespaceAndPath(LilliansCrossStitch.MOD_ID, "dynamic/hoop_cloth");
    private static final Identifier RING_TEXTURE = Identifier.fromNamespaceAndPath(LilliansCrossStitch.MOD_ID, "dynamic/hoop_ring");

    private static final int SIZE = PatternDraft.SIZE;
    private static final int VIEW = PatternDraft.VIEW;
    private static final int MAX_SCROLL = SIZE - VIEW;
    /** One square of the chart grid: the arrows move the hoop, or the stitches, this far. */
    private static final int GRID = 10;
    /**
     * Where the hoop can sit, across or down: one grid square apart, lined up with the guide lines,
     * plus the two edges of the cloth (the last move to an edge is a little longer).
     */
    private static final int[] STOPS = stops();
    /** How far a slide can lag behind, in cells (more than this and it jumps the rest). */
    private static final int SLIDE_LIMIT = 12;
    /** Cells of cloth drawn around the hoop's view while sliding. */
    private static final int SLIDE_MARGIN = 2 * SLIDE_LIMIT;
    private static final int SLIDE_CELLS = VIEW + 2 * SLIDE_MARGIN;
    /** How quickly a slide settles: the distance left shrinks to about a third every this many milliseconds. */
    private static final double SLIDE_MILLIS = 45;
    private static final int KEY_Z = InputConstants.getKey("key.keyboard.z").getValue();
    private static final int KEY_LEFT = InputConstants.getKey("key.keyboard.left").getValue();
    private static final int KEY_RIGHT = InputConstants.getKey("key.keyboard.right").getValue();
    private static final int KEY_UP = InputConstants.getKey("key.keyboard.up").getValue();
    private static final int KEY_DOWN = InputConstants.getKey("key.keyboard.down").getValue();
    // mouse buttons are not numbered 0, 1, 2 any more, so always go through the game's own names
    private static final int LEFT = InputConstants.MOUSE_BUTTON_LEFT;
    private static final int RIGHT = InputConstants.MOUSE_BUTTON_RIGHT;
    private static final int MIDDLE = InputConstants.MOUSE_BUTTON_MIDDLE;
    private static final int TOP = 26;
    private static final int MARGIN = 6;
    /** Thickness of the hoop drawn around the cloth. */
    private static final int HOOP = 6;
    /** Room kept on each side of the hoop for its scroll arrow. */
    private static final int ARROW = 12;
    private static final int MAP = 20;
    private static final int MATCH_ROWS = 5;
    private static final int ROW_HEIGHT = 12;
    private static final int SWATCH = 12;
    private static final int MAX_RECENT = 16;
    private static final int MAX_UNDO = 40;
    /** The hoop's wood, from its inner edge outwards. One colour per pixel of thickness. */
    private static final int[] WOOD = { 0xFF5A3D22, 0xFF8A6238, 0xFFB08A52, 0xFFC29A5E, 0xFF8A6238, 0xFF4A3119 };

    /** Colours used lately, newest first. Kept for the whole play session so every hoop offers them. */
    private static final List<Floss> RECENT = new ArrayList<>();
    /** How far along each variegated thread the stitcher is, by thread code. Kept for the play session. */
    static final Map<String, Long> VARIEGATED_USED = new HashMap<>();
    /** Which of {@link FlossPalette#CHANGE_LENGTHS} is chosen. */
    private static int changeLengthChoice = 2;

    private final InteractionHand hand;
    private final boolean round;
    private final PatternDraft draft;
    /** One Undo step: the cloth as it was, and how far along each variegated thread was at that moment. */
    private record UndoStep(PatternDraft cloth, Map<String, Long> threads) {}

    private final Deque<UndoStep> undo = new ArrayDeque<>();
    private final long[] stitchedAt = new long[PatternDraft.CELLS];
    private final int[] pixels = new int[StitchRaster.VIEW_PIXELS * StitchRaster.VIEW_PIXELS];
    /** While sliding: the cloth around the view, drawn once, then cut from with the slide's offset each frame. */
    private final int[] slidePixels = new int[SLIDE_CELLS * StitchRaster.CELL * SLIDE_CELLS * StitchRaster.CELL];
    private final ReferenceView reference = new ReferenceView();

    Floss color;
    boolean lineMode;
    private boolean referenceBig;
    private String colorText = "";
    private List<Floss> matches = List.of();

    private @Nullable DynamicTexture clothTexture;
    private boolean clothDirty = true;
    private boolean animating;
    private int lastTwinkle = StitchRaster.NO_TWINKLE;
    private int ringSize;

    /** The top left cell of the part of the cloth the hoop shows. */
    int viewX, viewY;
    /**
     * The smooth slide, in cloth pixels: how far from its real place the cloth is drawn right now.
     * The hoop's slide moves the guide lines too; the stitches' slide (after moving them) does not.
     */
    double viewSlideX, viewSlideY, stitchSlideX, stitchSlideY;
    private long lastSlideMillis;
    private int drawnSlideX = Integer.MIN_VALUE, drawnSlideY = Integer.MIN_VALUE;

    // Layout, worked out in init(). "Px" values are real screen pixels, the rest are GUI units.
    int guiScale = 1;
    /** Screen pixels per cloth pixel; a cell is four of these. */
    int texel = 1;
    int cellPx, clothPx, originPxX, originPxY;
    int clothX, clothY, clothSize;
    int mapX, mapY;
    int panelX, panelWidth, matchY, recentY, recentColumns;
    int viewerX, viewerY, viewerWidth, viewerHeight;
    private @Nullable EditBox titleBox;
    private @Nullable EditBox colorBox;
    private @Nullable Button changeLengthButton;

    // what the mouse is in the middle of doing
    private int strokeButton = -1;
    private int lastCellX, lastCellY;
    private @Nullable UndoStep beforeStroke;
    private int lineStartX = -1, lineStartY = -1;
    private boolean panning;
    private boolean draggingMap;

    /** True while one of our own sub screens (file list, "are you sure") is in front, so this screen is coming back. */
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
        rememberColors();
        this.color = RECENT.isEmpty() ? FlossPalette.BLACK : RECENT.get(0);
        // start over the stitching if there is any, else in the middle of the cloth
        int[] bounds = draft.bounds();
        int midX = bounds == null ? SIZE / 2 : (bounds[0] + bounds[2]) / 2, midY = bounds == null ? SIZE / 2 : (bounds[1] + bounds[3]) / 2;
        viewX = nearestStop(midX - VIEW / 2);
        viewY = nearestStop(midY - VIEW / 2);
    }

    private static int[] stops() {
        List<Integer> list = new ArrayList<>();
        list.add(0);
        // the guide lines are at 4, 14 ... 124, so a hoop at 2, 12 ... 62 shows them in the same places
        int first = (MAX_SCROLL / 2) % GRID;
        for (int at = first; at <= MAX_SCROLL; at += GRID) {
            if (at >= GRID && at <= MAX_SCROLL - GRID) list.add(at);
        }
        list.add(MAX_SCROLL);
        return list.stream().mapToInt(Integer::intValue).toArray();
    }

    private static int nearestStop(int value) {
        int best = STOPS[0];
        for (int stop : STOPS) if (Math.abs(stop - value) < Math.abs(best - value)) best = stop;
        return best;
    }

    /** The next place the hoop can sit from {@code value} in direction {@code direction} (-1, 0 or 1). */
    private static int nextStop(int value, int direction) {
        if (direction > 0) {
            for (int stop : STOPS) if (stop > value) return stop;
            return MAX_SCROLL;
        }
        if (direction < 0) {
            for (int i = STOPS.length - 1; i >= 0; i--) if (STOPS[i] < value) return STOPS[i];
            return 0;
        }
        return value;
    }

    /** Opens the screen for the hoop the player holds in that hand. */
    public static void open(InteractionHand hand, boolean round) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null) return;
        StitchPattern pattern = minecraft.player.getItemInHand(hand).get(ModComponents.PATTERN.get());
        minecraft.gui.setScreen(new HoopScreen(hand, round, pattern == null ? StitchPattern.EMPTY : pattern));
    }

    private static int clampScroll(int value) {
        return Math.max(0, Math.min(MAX_SCROLL, value));
    }

    /** Puts the piece's own colours in the recent list (a variegated thread once, not shade by shade). */
    private void rememberColors() {
        for (Floss floss : draft.palette) {
            if (RECENT.size() >= MAX_RECENT) break;
            Floss thread = threadOf(floss);
            if (!RECENT.contains(thread)) RECENT.add(thread);
        }
    }

    /** The thread a stitch was made with: for a shade of a variegated thread, the thread itself. */
    private static Floss threadOf(Floss floss) {
        if (FlossPalette.variegatedStops(floss.code()) != null) {
            Floss thread = FlossPalette.byCode(floss.code());
            if (thread != null) return thread;
        }
        return floss;
    }

    // ---------------------------------------------------------------- layout

    @Override
    protected void init() {
        keepAlive = false;
        released = false;
        guiScale = Math.max(1, (int) Math.round((double) this.minecraft.getWindow().getGuiScale()));
        int bottom = this.height - MARGIN;
        int around = 2 * (HOOP + ARROW);
        int roomHigh = bottom - TOP - around;
        int roomWide = this.width / 2 - around - MARGIN;
        texel = Math.max(1, Math.min(roomHigh, roomWide) * guiScale / StitchRaster.VIEW_PIXELS);
        cellPx = StitchRaster.CELL * texel;
        clothPx = StitchRaster.VIEW_PIXELS * texel;
        clothSize = (clothPx + guiScale - 1) / guiScale;
        clothX = MARGIN + ARROW + HOOP;
        clothY = TOP + ARROW + HOOP + Math.max(0, (roomHigh - clothSize) / 2);
        originPxX = clothX * guiScale;
        originPxY = clothY * guiScale;
        panelX = clothX + clothSize + HOOP + ARROW + 6;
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
        x = topButton(x, 40, "reset", this::askReset);
        x = topButton(x, 74, "take_off", this::takeOff);
        x = topButton(x, 40, "done", this::onClose);
        mapX = Math.min(x + 2, this.width - MAP - 2);
        mapY = 3;

        // an arrow on each side of the hoop: moves the hoop a grid square, or with Shift moves the stitches
        int midX = clothX + clothSize / 2, midY = clothY + clothSize / 2;
        scrollButton("<", clothX - HOOP - ARROW, midY - 10, ARROW - 2, 20, -1, 0);
        scrollButton(">", clothX + clothSize + HOOP + 2, midY - 10, ARROW - 2, 20, 1, 0);
        scrollButton("^", midX - 10, clothY - HOOP - ARROW, 20, ARROW - 2, 0, -1);
        scrollButton("v", midX - 10, clothY + clothSize + HOOP + 2, 20, ARROW - 2, 0, 1);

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
        viewerX = panelX;
        viewerWidth = panelWidth;
        viewerY = referenceBig ? matchY : buttonsY + 24;
        viewerHeight = Math.max(0, (referenceBig ? buttonsY - 4 : bottom) - viewerY);

        // only shown while a variegated thread is chosen: how long it takes to change colour
        changeLengthButton = this.addRenderableWidget(Button.builder(changeLengthLabel(), _ -> {
            changeLengthChoice = (changeLengthChoice + 1) % FlossPalette.CHANGE_LENGTHS.length;
            if (changeLengthButton != null) changeLengthButton.setMessage(changeLengthLabel());
        }).bounds(panelX, matchY + 2, Math.min(panelWidth, 170), 20)
                .tooltip(Tooltip.create(Component.translatable("gui.lillianscrossstitch.hoop.change_length.tooltip"))).build());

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

    private Component changeLengthLabel() {
        return Component.translatable("gui.lillianscrossstitch.hoop.change_length", FlossPalette.CHANGE_LENGTHS[changeLengthChoice]);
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

    private void scrollButton(String label, int x, int y, int width, int height, int dx, int dy) {
        this.addRenderableWidget(Button.builder(Component.literal(label), _ -> {
            if (this.minecraft.hasShiftDown()) moveStitches(dx, dy);
            else step(dx, dy);
        }).bounds(x, y, width, height).tooltip(Tooltip.create(Component.translatable("gui.lillianscrossstitch.hoop.scroll.tooltip"))).build());
    }

    /** Moves the hoop one grid square in a direction (each of dx, dy is -1, 0 or 1). */
    void step(int dx, int dy) {
        moveViewTo(nextStop(viewX, dx), nextStop(viewY, dy));
    }

    private void moveViewTo(int x, int y) {
        x = clampScroll(x);
        y = clampScroll(y);
        if (x == viewX && y == viewY) return;
        // the cloth slides from where it was to where it is now
        viewSlideX = limitSlide(viewSlideX + (x - viewX) * StitchRaster.CELL);
        viewSlideY = limitSlide(viewSlideY + (y - viewY) * StitchRaster.CELL);
        viewX = x;
        viewY = y;
        clothDirty = true;
    }

    /**
     * Moves every stitch and line one grid square in a direction, leaving the hoop where it is. Says
     * so and does nothing when something would go off the cloth.
     */
    void moveStitches(int dx, int dy) {
        UndoStep before = undoStep();
        if (!draft.shift(dx * GRID, dy * GRID)) {
            say(Component.translatable(draft.isBlank() ? "gui.lillianscrossstitch.hoop.status.nothing_to_move" : "gui.lillianscrossstitch.hoop.status.cannot_move").getString());
            return;
        }
        rememberForUndo(before);
        Arrays.fill(stitchedAt, 0);
        stitchSlideX = limitSlide(stitchSlideX - dx * GRID * StitchRaster.CELL);
        stitchSlideY = limitSlide(stitchSlideY - dy * GRID * StitchRaster.CELL);
        clothDirty = true;
    }

    private static double limitSlide(double value) {
        double limit = SLIDE_LIMIT * StitchRaster.CELL;
        return Math.max(-limit, Math.min(limit, value));
    }

    boolean sliding() {
        return viewSlideX != 0 || viewSlideY != 0 || stitchSlideX != 0 || stitchSlideY != 0;
    }

    /** Lets the slide settle by however much time has passed since the last frame. */
    private void settleSlide(long now) {
        long elapsed = lastSlideMillis == 0 ? 16 : Math.max(0, Math.min(100, now - lastSlideMillis));
        lastSlideMillis = now;
        if (!sliding()) return;
        double keep = Math.exp(-elapsed / SLIDE_MILLIS);
        viewSlideX = settle(viewSlideX * keep);
        viewSlideY = settle(viewSlideY * keep);
        stitchSlideX = settle(stitchSlideX * keep);
        stitchSlideY = settle(stitchSlideY * keep);
        // the last frame of a slide draws the cloth the normal way again
        if (!sliding()) clothDirty = true;
    }

    private static double settle(double value) {
        return Math.abs(value) < 0.5 ? 0 : value;
    }

    private void ensureTextures() {
        if (clothTexture == null) {
            clothTexture = new DynamicTexture(() -> "Cross stitch hoop cloth", StitchRaster.VIEW_PIXELS, StitchRaster.VIEW_PIXELS, false);
            this.minecraft.getTextureManager().register(CLOTH_TEXTURE, clothTexture);
            clothDirty = true;
        }
        if (round) {
            // the wooden ring is drawn once into a texture (again whenever the window changes size)
            int size = clothPx + 2 * HOOP * guiScale;
            if (size != ringSize) {
                ringSize = size;
                NativeImage ring = new NativeImage(size, size, true);
                double middle = size / 2.0, inner = clothPx / 2.0;
                for (int y = 0; y < size; y++) {
                    for (int x = 0; x < size; x++) {
                        double dx = x + 0.5 - middle, dy = y + 0.5 - middle;
                        double depth = (Math.sqrt(dx * dx + dy * dy) - inner) / guiScale;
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
        // metallic stitches twinkle: the cloth is drawn again each time the twinkle moves on, a few times a second
        int twinkle = draft.hasMetallic() ? StitchRaster.twinkleFrame(now) : StitchRaster.NO_TWINKLE;
        settleSlide(now);
        if (clothTexture != null) {
            if (sliding()) {
                drawSlidingCloth(now, twinkle);
            } else if (clothDirty || animating || twinkle != lastTwinkle) {
                animating = StitchRaster.draw(draft, pixels, viewX, viewY, VIEW, round, stitchedAt, now, twinkle);
                uploadCloth();
                clothDirty = false;
                lastTwinkle = twinkle;
            }
        }
        boolean variegated = FlossPalette.variegatedStops(color.code()) != null;
        if (changeLengthButton != null) changeLengthButton.visible = variegated && matches.isEmpty() && !referenceBig;

        // the hoop and cloth are drawn in real screen pixels so every cloth pixel comes out the same size
        graphics.pose().pushMatrix();
        graphics.pose().scale(1F / guiScale, 1F / guiScale);
        drawHoop(graphics);
        graphics.blit(CLOTH_TEXTURE, originPxX, originPxY, originPxX + clothPx, originPxY + clothPx, 0F, 1F, 0F, 1F);
        drawGuides(graphics);
        // the exact mouse position: the whole-number one the screen is handed is too coarse for small cells
        double exactX = this.minecraft.mouseHandler.getScaledXPos(this.minecraft.getWindow()) * guiScale;
        double exactY = this.minecraft.mouseHandler.getScaledYPos(this.minecraft.getWindow()) * guiScale;
        drawCursor(graphics, (int) exactX, (int) exactY);
        graphics.pose().popMatrix();

        drawMap(graphics);
        drawColorPanel(graphics, mouseX, mouseY, variegated);
        if (!referenceBig || matches.isEmpty()) {
            reference.draw(graphics, this.font, viewerX, viewerY, viewerWidth, viewerHeight);
        } else {
            // the big viewer leaves room for the colour matches while a colour is being typed
            int taken = MATCH_ROWS * ROW_HEIGHT + 2;
            reference.draw(graphics, this.font, viewerX, viewerY + taken, viewerWidth, Math.max(0, viewerHeight - taken));
        }
        if (!status.isEmpty() && now < statusUntil) {
            String line = this.font.plainSubstrByWidth(status, Math.max(20, clothSize - 8));
            graphics.fill(clothX, clothY, clothX + this.font.width(line) + 8, clothY + 13, 0xD0000000);
            graphics.text(this.font, line, clothX + 4, clothY + 3, 0xFFFFE080);
        }
        super.extractRenderState(graphics, mouseX, mouseY, partialTicks);

        if (strokeButton < 0 && !lineMode && overCloth(mouseX, mouseY)) {
            int cellX = cellAt(exactX - originPxX) + viewX, cellY = cellAt(exactY - originPxY) + viewY;
            Floss under = showing(cellX, cellY) ? draft.flossAt(cellX, cellY) : null;
            if (under != null) graphics.setTooltipForNextFrame(this.font, Component.literal(under.label()), mouseX, mouseY);
        }
    }

    private void uploadCloth() {
        NativeImage image = clothTexture == null ? null : clothTexture.getPixels();
        if (image != null) {
            PatternTextures.copy(pixels, image);
            clothTexture.upload();
        }
    }

    /**
     * While sliding, the cloth around the view is drawn once (and again only if it changes) and each
     * frame the hoop's part is cut out of it at the slide's offset, which is a plain copy.
     */
    private void drawSlidingCloth(long now, int twinkle) {
        boolean redraw = clothDirty || animating || twinkle != lastTwinkle;
        if (redraw) {
            animating = StitchRaster.draw(draft, slidePixels, viewX - SLIDE_MARGIN, viewY - SLIDE_MARGIN, SLIDE_CELLS, false, stitchedAt, now, twinkle);
            clothDirty = false;
            lastTwinkle = twinkle;
        }
        int offsetX = (int) Math.round(viewSlideX + stitchSlideX), offsetY = (int) Math.round(viewSlideY + stitchSlideY);
        if (!redraw && offsetX == drawnSlideX && offsetY == drawnSlideY) return;
        drawnSlideX = offsetX;
        drawnSlideY = offsetY;
        int width = StitchRaster.VIEW_PIXELS, from = SLIDE_CELLS * StitchRaster.CELL, margin = SLIDE_MARGIN * StitchRaster.CELL;
        for (int y = 0; y < width; y++) {
            int sy = Math.max(0, Math.min(from - 1, y - offsetY + margin));
            for (int x = 0; x < width; x++) {
                // a round hoop still shows only its circle; the cloth moves under it
                if (round && !StitchRaster.insideRound(x / StitchRaster.CELL, y / StitchRaster.CELL)) {
                    pixels[y * width + x] = 0;
                    continue;
                }
                int sx = Math.max(0, Math.min(from - 1, x - offsetX + margin));
                pixels[y * width + x] = slidePixels[sy * from + sx];
            }
        }
        uploadCloth();
    }

    private void drawHoop(GuiGraphicsExtractor graphics) {
        int band = guiScale;
        if (round) {
            if (ringSize != 0) {
                int left = originPxX - HOOP * band, top = originPxY - HOOP * band;
                graphics.blit(RING_TEXTURE, left, top, left + ringSize, top + ringSize, 0F, 1F, 0F, 1F);
            }
            return;
        }
        // the comically square hoop: nested squares of wood
        for (int i = HOOP; i >= 1; i--) {
            int inset = i * band;
            graphics.fill(originPxX - inset, originPxY - inset, originPxX + clothPx + inset, originPxY + clothPx + inset, WOOD[i - 1]);
        }
    }

    /**
     * The heavier lines every ten cells that charts have, so cells are easy to count. They belong to
     * the cloth (they move with it when the hoop scrolls) and are one cloth pixel wide, like the weave.
     */
    private void drawGuides(GuiGraphicsExtractor graphics) {
        // while the hoop slides the lines slide with the cloth (by whole cloth pixels)
        int slideX = (int) Math.round(viewSlideX) * texel, slideY = (int) Math.round(viewSlideY) * texel;
        for (int i = 4; i < SIZE; i += GRID) {   // 4, 14 ... 64 ... 124: one runs through the middle of the cloth
            int color = i == SIZE / 2 ? 0x60000000 : 0x30000000;
            int offsetX = (i - viewX) * cellPx + slideX, offsetY = (i - viewY) * cellPx + slideY;
            if (offsetX > 0 && offsetX < clothPx) {
                int reach = reach(offsetX);
                int px = originPxX + offsetX;
                graphics.fill(px, originPxY + (32 - reach) * cellPx, px + texel, originPxY + (32 + reach) * cellPx, color);
            }
            if (offsetY > 0 && offsetY < clothPx) {
                int reach = reach(offsetY);
                int py = originPxY + offsetY;
                graphics.fill(originPxX + (32 - reach) * cellPx, py, originPxX + (32 + reach) * cellPx, py + texel, color);
            }
        }
    }

    /** How many cells either side of the middle a guide line at this distance across the view reaches (a round hoop cuts them short). */
    private int reach(int offsetPx) {
        if (!round) return VIEW / 2;
        double column = (double) offsetPx / cellPx - VIEW / 2.0;
        return (int) Math.sqrt(Math.max(0, VIEW / 2.0 * (VIEW / 2.0) - column * column));
    }

    /** Mouse position here is in screen pixels. */
    private void drawCursor(GuiGraphicsExtractor graphics, int mousePxX, int mousePxY) {
        boolean over = mousePxX >= originPxX && mousePxY >= originPxY && mousePxX < originPxX + clothPx && mousePxY < originPxY + clothPx;
        if (!over && lineStartX < 0) return;
        if (lineMode) {
            int cornerX = corner(mousePxX - originPxX), cornerY = corner(mousePxY - originPxY);
            int px = originPxX + cornerX * cellPx, py = originPxY + cornerY * cellPx;
            if (lineStartX >= 0) {
                int sx = originPxX + (lineStartX - viewX) * cellPx, sy = originPxY + (lineStartY - viewY) * cellPx;
                int steps = Math.max(1, Math.max(Math.abs(px - sx), Math.abs(py - sy)) / texel);
                int lineColor = 0xFF000000 | color.rgb();
                for (int s = 0; s <= steps; s++) {
                    int lx = sx + (px - sx) * s / steps, ly = sy + (py - sy) * s / steps;
                    graphics.fill(lx, ly, lx + texel, ly + texel, lineColor);
                }
            }
            graphics.fill(px - texel, py - texel, px + 2 * texel, py + 2 * texel, 0xFFFFFFFF);
            graphics.fill(px, py, px + texel, py + texel, 0xFF000000);
            return;
        }
        int column = cellAt(mousePxX - originPxX), row = cellAt(mousePxY - originPxY);
        if (!showing(column + viewX, row + viewY)) return;
        // exactly the cell, no bigger
        int x = originPxX + column * cellPx, y = originPxY + row * cellPx;
        graphics.outline(x, y, cellPx, cellPx, 0xFFFFFFFF);
        if (cellPx >= 8) graphics.outline(x + 1, y + 1, cellPx - 2, cellPx - 2, 0x80000000);
    }

    /** The little map of the whole cloth, with the part the hoop shows marked. */
    private void drawMap(GuiGraphicsExtractor graphics) {
        graphics.fill(mapX - 1, mapY - 1, mapX + MAP + 1, mapY + MAP + 1, 0xFF000000);
        graphics.fill(mapX, mapY, mapX + MAP, mapY + MAP, StitchRaster.CLOTH);
        int[] bounds = draft.bounds();
        if (bounds != null) {
            graphics.fill(mapX + bounds[0] * MAP / SIZE, mapY + bounds[1] * MAP / SIZE,
                    mapX + Math.max(bounds[0] * MAP / SIZE + 1, bounds[2] * MAP / SIZE), mapY + Math.max(bounds[1] * MAP / SIZE + 1, bounds[3] * MAP / SIZE), 0xFFB05060);
        }
        int x = mapX + viewX * MAP / SIZE, y = mapY + viewY * MAP / SIZE, size = VIEW * MAP / SIZE;
        graphics.outline(x, y, size, size, 0xFF000000);
    }

    private void drawColorPanel(GuiGraphicsExtractor graphics, int mouseX, int mouseY, boolean variegated) {
        // the colour in use, next to the box
        int boxRight = colorBox != null ? colorBox.getRight() : panelX;
        swatch(graphics, boxRight + 4, TOP, 18, color);
        String current = this.font.plainSubstrByWidth(color.label(), Math.max(0, panelX + panelWidth - boxRight - 28));
        graphics.text(this.font, current, boxRight + 26, TOP + 5, 0xFFFFFFFF);
        if (mouseX >= boxRight + 4 && mouseX < panelX + panelWidth && mouseY >= TOP && mouseY < TOP + 18) {
            graphics.setTooltipForNextFrame(this.font, Component.literal(variegated ? color.label() : color.label() + "  #" + color.hex()), mouseX, mouseY);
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
        } else if (!referenceBig && !variegated) {
            Component hint = Component.translatable(colorText.isBlank() ? "gui.lillianscrossstitch.hoop.color.hint" : "gui.lillianscrossstitch.hoop.color.none");
            graphics.textWithWordWrap(this.font, hint, panelX, matchY + 2, panelWidth, 0xFFA8A8A8);
        } else if (!referenceBig) {
            graphics.textWithWordWrap(this.font, Component.translatable("gui.lillianscrossstitch.hoop.change_length.note"), panelX, matchY + 26, panelWidth, 0xFFA8A8A8);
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

    /**
     * A little square of thread colour, drawn like a stitch so it shows the same shading as the cloth.
     * A variegated thread shows its colours side by side; a metallic one gets a glint.
     */
    private static void swatch(GuiGraphicsExtractor graphics, int x, int y, int size, Floss floss) {
        graphics.fill(x, y, x + size, y + size, 0xFF000000);
        int[] stops = FlossPalette.variegatedStops(floss.code());
        if (stops != null) {
            int inner = size - 2;
            for (int i = 0; i < stops.length; i++) {
                graphics.fill(x + 1 + inner * i / stops.length, y + 1, x + 1 + inner * (i + 1) / stops.length, y + size - 1, 0xFF000000 | stops[i]);
            }
            return;
        }
        graphics.fill(x + 1, y + 1, x + size - 1, y + size - 1, 0xFF000000 | floss.rgb());
        int light = StitchRaster.lighter(floss.rgb()), dark = StitchRaster.darker(floss.rgb());
        for (int i = 1; i < size - 1; i++) {
            graphics.fill(x + i, y + i, x + i + 1, y + i + 1, dark);
            graphics.fill(x + i, y + size - 1 - i, x + i + 1, y + size - i, light);
        }
        if (floss.metallic()) {
            graphics.fill(x + size - 4, y + 1, x + size - 1, y + 2, 0xFFFFFFFF);
            graphics.fill(x + size - 2, y + 1, x + size - 1, y + 4, 0xFFFFFFFF);
        }
    }

    // ---------------------------------------------------------------- mouse and keys

    boolean overCloth(double mouseX, double mouseY) {
        double px = mouseX * guiScale, py = mouseY * guiScale;
        return px >= originPxX && py >= originPxY && px < originPxX + clothPx && py < originPxY + clothPx;
    }

    private boolean overViewer(double mouseX, double mouseY) {
        return mouseX >= viewerX && mouseY >= viewerY && mouseX < viewerX + viewerWidth && mouseY < viewerY + viewerHeight;
    }

    private boolean overMap(double mouseX, double mouseY) {
        return mouseX >= mapX && mouseY >= mapY && mouseX < mapX + MAP && mouseY < mapY + MAP;
    }

    /** Column or row of the hoop's view (0-63) for a distance in screen pixels from the cloth's corner. */
    private int cellAt(double offsetPx) {
        return (int) Math.floor(offsetPx / cellPx);
    }

    private int corner(double offsetPx) {
        return Math.max(0, Math.min(VIEW, (int) Math.round(offsetPx / cellPx)));
    }

    /** True for a cell (of the whole cloth) that is inside the hoop right now. */
    private boolean showing(int cellX, int cellY) {
        int column = cellX - viewX, row = cellY - viewY;
        return column >= 0 && row >= 0 && column < VIEW && row < VIEW && (!round || StitchRaster.insideRound(column, row));
    }

    private void moveMapTo(double mouseX, double mouseY) {
        int x = nearestStop((int) Math.round((mouseX - mapX) * SIZE / MAP - VIEW / 2.0));
        int y = nearestStop((int) Math.round((mouseY - mapY) * SIZE / MAP - VIEW / 2.0));
        moveViewTo(x, y);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (super.mouseClicked(event, doubleClick)) return true;
        double mouseX = event.x(), mouseY = event.y();
        int button = event.button();
        this.setFocused(null);

        if (button == LEFT && overMap(mouseX, mouseY)) {
            draggingMap = true;
            moveMapTo(mouseX, mouseY);
            return true;
        }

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
            double offsetX = mouseX * guiScale - originPxX, offsetY = mouseY * guiScale - originPxY;
            if (lineMode) {
                if (button == LEFT) {
                    lineStartX = corner(offsetX) + viewX;
                    lineStartY = corner(offsetY) + viewY;
                } else if (button == RIGHT) {
                    removeLineNear(offsetX / cellPx + viewX, offsetY / cellPx + viewY);
                }
                return true;
            }
            int cellX = cellAt(offsetX) + viewX, cellY = cellAt(offsetY) + viewY;
            if (button == MIDDLE) {
                Floss under = showing(cellX, cellY) ? draft.flossAt(cellX, cellY) : null;
                if (under != null) setColor(threadOf(under));
                return true;
            }
            if (button == LEFT || button == RIGHT) {
                strokeButton = button;
                beforeStroke = undoStep();
                lastCellX = cellX;
                lastCellY = cellY;
                touch(cellX, cellY);
                return true;
            }
        }

        if (button == LEFT && overViewer(mouseX, mouseY)) {
            panning = true;
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        if (strokeButton >= 0) {
            int cellX = cellAt(event.x() * guiScale - originPxX) + viewX, cellY = cellAt(event.y() * guiScale - originPxY) + viewY;
            // walk every cell between the last one and this one, so a fast drag leaves no gaps
            int steps = Math.max(Math.abs(cellX - lastCellX), Math.abs(cellY - lastCellY));
            for (int s = 1; s <= steps; s++) {
                touch(lastCellX + Math.round((cellX - lastCellX) * s / (float) steps), lastCellY + Math.round((cellY - lastCellY) * s / (float) steps));
            }
            lastCellX = cellX;
            lastCellY = cellY;
            return true;
        }
        if (draggingMap) {
            moveMapTo(event.x(), event.y());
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
        draggingMap = false;
        if (lineStartX >= 0) {
            int endX = corner(event.x() * guiScale - originPxX) + viewX, endY = corner(event.y() * guiScale - originPxY) + viewY;
            if (endX != lineStartX || endY != lineStartY) addLine(lineStartX, lineStartY, endX, endY);
            lineStartX = -1;
        }
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (overViewer(mouseX, mouseY) && scrollY != 0) {
            reference.zoomAt(mouseX, mouseY, viewerX, viewerY, viewerWidth, viewerHeight, Math.pow(1.2, scrollY));
            return true;
        }
        if (overCloth(mouseX, mouseY) && (scrollX != 0 || scrollY != 0)) {
            // the wheel moves the hoop a grid square up and down the cloth, with Shift (or a sideways wheel) across it
            int direction = (int) -Math.signum(scrollY != 0 ? scrollY : scrollX);
            if (this.minecraft.hasShiftDown() || scrollY == 0) step(direction, 0);
            else step(0, direction);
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
        if (!typing) {
            if (event.hasControlDown() && event.key() == KEY_Z) {
                undo();
                return true;
            }
            int key = event.key();
            if (key == KEY_LEFT || key == KEY_RIGHT || key == KEY_UP || key == KEY_DOWN) {
                int dx = key == KEY_LEFT ? -1 : key == KEY_RIGHT ? 1 : 0, dy = key == KEY_UP ? -1 : key == KEY_DOWN ? 1 : 0;
                if (event.hasShiftDown()) moveStitches(dx, dy);
                else step(dx, dy);
                return true;
            }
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

    /** The cloth and the thread positions right now, to go back to later. */
    private UndoStep undoStep() {
        return new UndoStep(draft.copy(), new HashMap<>(VARIEGATED_USED));
    }

    private void rememberForUndo(UndoStep before) {
        undo.push(before);
        while (undo.size() > MAX_UNDO) undo.removeLast();
    }

    /** Stitches or unpicks one cell as part of the stroke in progress. */
    private void touch(int cellX, int cellY) {
        if (!showing(cellX, cellY)) return;
        boolean changed;
        if (strokeButton == LEFT) {
            Floss thread = color;
            int[] stops = FlossPalette.variegatedStops(color.code());
            long used = 0;
            if (stops != null) {
                // a variegated thread: this stitch gets whatever shade the thread has reached
                used = VARIEGATED_USED.getOrDefault(color.code(), 0L);
                thread = color.withColor(FlossPalette.variegatedShade(stops, used, FlossPalette.CHANGE_LENGTHS[changeLengthChoice]));
            }
            changed = draft.stitch(cellX, cellY, thread);
            if (changed && stops != null) VARIEGATED_USED.put(color.code(), used + 1);
            if (!changed && draft.palette.size() >= PatternDraft.MAX_COLORS && !thread.equals(draft.flossAt(cellX, cellY))) {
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
        UndoStep before = undoStep();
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
        rememberForUndo(undoStep());
        draft.lines.remove(nearest);
        clothDirty = true;
    }

    private void undo() {
        if (undo.isEmpty()) return;
        UndoStep step = undo.pop();
        PatternDraft previous = step.cloth();
        previous.title = draft.title;
        draft.set(previous);
        // wind the variegated threads back to where they were, so the next stitch carries on from there
        VARIEGATED_USED.clear();
        VARIEGATED_USED.putAll(step.threads());
        Arrays.fill(stitchedAt, 0);
        clothDirty = true;
    }

    /** The Reset button: asks first, because it wipes the whole cloth (Undo still brings it back for a while). */
    private void askReset() {
        if (draft.isBlank()) return;
        send(false);
        keepAlive = true;
        this.minecraft.gui.setScreen(new ConfirmScreen(yes -> {
            if (yes) reset();
            this.minecraft.gui.setScreen(this);
        }, Component.translatable("gui.lillianscrossstitch.hoop.reset.title"), Component.translatable("gui.lillianscrossstitch.hoop.reset.message")));
    }

    private void reset() {
        rememberForUndo(undoStep());
        String title = draft.title;
        draft.clear();
        draft.title = title;
        // a fresh cloth starts every variegated thread from its beginning (Undo puts them back)
        VARIEGATED_USED.clear();
        Arrays.fill(stitchedAt, 0);
        clothDirty = true;
    }

    void setColor(Floss floss) {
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
            rememberForUndo(undoStep());
            draft.set(loaded);
            Arrays.fill(stitchedAt, 0);
            clothDirty = true;
            if (titleBox != null) titleBox.setValue(draft.title);
            rememberColors();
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
        StitchPattern pattern = StitchPattern.fromDraft(draft);
        if (pattern.packedSize() > StitchPattern.MAX_SENDABLE) {
            // only a cloth packed with hundreds of colours in no order at all gets this big
            say(Component.translatable("gui.lillianscrossstitch.hoop.status.too_big").getString());
            return;
        }
        if (takeOff) takenOff = true;
        try {
            ClientPacketDistributor.sendToServer(new SaveHoopPayload(hand == InteractionHand.MAIN_HAND, pattern, takeOff));
        } catch (RuntimeException ignored) {
            // the connection is going away; the hoop keeps what was last sent
        }
    }

    private void takeOff() {
        send(true);
        if (takenOff) this.onClose();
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
