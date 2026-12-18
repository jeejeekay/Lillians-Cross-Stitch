package net.igobyjake.lillianscrossstitch.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.logging.LogUtils;
import java.util.List;
import java.util.Set;
import net.igobyjake.lillianscrossstitch.ModComponents;
import net.igobyjake.lillianscrossstitch.block.CrossStitchBlockEntity;
import net.igobyjake.lillianscrossstitch.block.FramedCrossStitchBlock;
import net.igobyjake.lillianscrossstitch.block.ModBlocks;
import net.igobyjake.lillianscrossstitch.item.ModItems;
import net.igobyjake.lillianscrossstitch.network.SetDisplayPayload;
import net.igobyjake.lillianscrossstitch.pattern.DisplaySettings;
import net.igobyjake.lillianscrossstitch.pattern.Floss;
import net.igobyjake.lillianscrossstitch.pattern.FlossPalette;
import net.igobyjake.lillianscrossstitch.pattern.PatternDraft;
import net.igobyjake.lillianscrossstitch.pattern.StitchLine;
import net.igobyjake.lillianscrossstitch.pattern.StitchPattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;

/** CI only (never on the mc/ branches): drives the real client and takes screenshots. */
public final class SelfTest {
    private static final Logger LOG = LogUtils.getLogger();
    private static int stage, wait, total;
    private static final int BX = 0, BY = 120, BZ = 0;

    public static void register() {
        NeoForge.EVENT_BUS.addListener(SelfTest::tick);
    }

    private static void log(String s) {
        LOG.info("[LCS-SELFTEST] {}", s);
    }

    private static void shot(String name) {
        Minecraft mc = Minecraft.getInstance();
        Screenshot.grab(mc.gameDirectory, name + ".png", mc.gameRenderer.mainRenderTarget(), 1, c -> log("shot " + c.getString()));
    }

    private static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (++total > 20 * 300) {
            log("TIMEOUT at stage " + stage);
            mc.stop();
            return;
        }
        if (wait > 0) {
            wait--;
            return;
        }
        try {
            step(mc);
        } catch (Throwable t) {
            LOG.error("[LCS-SELFTEST] FAILED at stage " + stage, t);
            mc.stop();
        }
    }

    static PatternDraft demo(boolean big) {
        PatternDraft d = new PatternDraft();
        d.title = big ? "Rainbow" : "Heart";
        if (big) {
            List<Floss> all = FlossPalette.all();
            for (int y = 0; y < 128; y++) for (int x = 0; x < 128; x++) {
                if ((x / 16 + y / 16) % 2 == 0 || (x % 16 != 0 && y % 16 != 0)) d.stitch(x, y, all.get((x / 8 + (y / 8) * 16) % 200));
            }
            return d;
        }
        Floss red = FlossPalette.byCode("666"), green = FlossPalette.byCode("700"), black = FlossPalette.byCode("310"), gold = FlossPalette.byCode("E3821");
        String[] heart = { ".XX...XX.", "XXXX.XXXX", "XXXXXXXXX", "XXXXXXXXX", ".XXXXXXX.", "..XXXXX..", "...XXX...", "....X...." };
        for (int y = 0; y < heart.length; y++) for (int x = 0; x < 9; x++) if (heart[y].charAt(x) == 'X') d.stitch(59 + x, 56 + y, red);
        for (int x = 54; x < 74; x++) d.stitch(x, 70, green);
        for (int x = 54; x < 74; x++) for (int y = 72; y < 76; y++) d.stitch(x, y, gold);
        int[] stops = FlossPalette.variegatedStops("4210");
        long n = 0;
        for (int y = 48; y < 53; y++) for (int x = 54; x < 74; x++) d.stitch(x, y, FlossPalette.byCode("4210").withColor(FlossPalette.variegatedShade(stops, n++, 8)));
        d.lines.add(new StitchLine(54, 68, 73, 68, d.indexOf(black)));
        d.lines.add(new StitchLine(54, 68, 58, 62, d.indexOf(black)));
        d.lines.add(new StitchLine(73, 68, 69, 62, d.indexOf(black)));
        return d;
    }

    private static void mouse(Screen s, double x1, double y1, double x2, double y2, int button) {
        s.mouseClicked(new MouseButtonEvent(x1, y1, new MouseButtonInfo(button, 0)), false);
        if (x1 != x2 || y1 != y2) s.mouseDragged(new MouseButtonEvent(x2, y2, new MouseButtonInfo(button, 0)), x2 - x1, y2 - y1);
        s.mouseReleased(new MouseButtonEvent(x2, y2, new MouseButtonInfo(button, 0)));
    }

    /** Clicks the widget with this label. */
    private static boolean press(Screen s, String label) {
        for (var child : s.children()) {
            if (child instanceof AbstractWidget w && w.visible && w.getMessage().getString().equals(label)) {
                mouse(s, w.getX() + w.getWidth() / 2.0, w.getY() + w.getHeight() / 2.0, w.getX() + w.getWidth() / 2.0, w.getY() + w.getHeight() / 2.0, InputConstants.MOUSE_BUTTON_LEFT);
                return true;
            }
        }
        log("NO WIDGET " + label + " among " + s.children().stream().filter(c -> c instanceof AbstractWidget).map(c -> ((AbstractWidget) c).getMessage().getString()).toList());
        return false;
    }

    /** Clicks the n-th (from 0) visible widget with this label. */
    private static void pressNth(Screen s, String label, int n) {
        for (var child : s.children()) {
            if (child instanceof AbstractWidget w && w.visible && w.getMessage().getString().equals(label) && n-- == 0) {
                mouse(s, w.getX() + w.getWidth() / 2.0, w.getY() + w.getHeight() / 2.0, w.getX() + w.getWidth() / 2.0, w.getY() + w.getHeight() / 2.0, InputConstants.MOUSE_BUTTON_LEFT);
                return;
            }
        }
        log("NO WIDGET " + label + " #" + n);
    }

    private static DisplaySettings displayOf(PieceScreen p) throws Exception {
        var field = PieceScreen.class.getDeclaredField("display");
        field.setAccessible(true);
        return (DisplaySettings) field.get(p);
    }

    /** GUI position of the middle of a cell of the hoop's view. */
    private static double gx(HoopScreen h, int column) {
        return (h.originPxX + column * h.cellPx + h.cellPx / 2.0) / h.guiScale;
    }

    private static double gy(HoopScreen h, int row) {
        return (h.originPxY + row * h.cellPx + h.cellPx / 2.0) / h.guiScale;
    }

    private static void type(Screen s, String text) {
        for (char c : text.toCharArray()) s.charTyped(new CharacterEvent(c));
    }

    private static void key(Screen s, String name) {
        s.keyPressed(new KeyEvent(InputConstants.getKey(name).getValue(), 0, 0));
    }

    /** The same key with Shift held (whichever modifier bit means Shift on this version). */
    private static void shiftKey(Screen s, String name) {
        int code = InputConstants.getKey(name).getValue();
        for (int bit = 1; bit != 0; bit <<= 1) {
            KeyEvent event = new KeyEvent(code, 0, bit);
            if (event.hasShiftDown()) {
                s.keyPressed(event);
                return;
            }
        }
        log("no Shift modifier found");
    }

    private static net.igobyjake.lillianscrossstitch.pattern.PatternDraft draftOf(HoopScreen h) throws Exception {
        var field = HoopScreen.class.getDeclaredField("draft");
        field.setAccessible(true);
        return (net.igobyjake.lillianscrossstitch.pattern.PatternDraft) field.get(h);
    }

    private static String statusOf(HoopScreen h) throws Exception {
        var field = HoopScreen.class.getDeclaredField("status");
        field.setAccessible(true);
        return (String) field.get(h);
    }

    private static int fileButtons(Screen s, String name) {
        int count = 0;
        if (s != null) for (var child : s.children()) if (child instanceof AbstractWidget w && w.getMessage().getString().equals(name)) count++;
        return count;
    }

    private static int ctrlBit() {
        int code = InputConstants.getKey("key.keyboard.z").getValue();
        for (int bit = 1; bit != 0; bit <<= 1) if (new KeyEvent(code, 0, bit).hasControlDown()) return bit;
        return 0;
    }

    private static void step(Minecraft mc) throws Exception {
        Screen s = mc.gui.screen();
        HoopScreen h = s instanceof HoopScreen hs ? hs : null;
        int L = InputConstants.MOUSE_BUTTON_LEFT, R = InputConstants.MOUSE_BUTTON_RIGHT;
        switch (stage) {
            case 0 -> {
                if (mc.gui.overlay() != null || s == null) return;
                log("ready, window " + mc.getWindow().getWidth() + "x" + mc.getWindow().getHeight() + " gui " + s.width + "x" + s.height);
                // saved data: new format round trip, and a piece saved by the first version (64 cells, field by field)
                StitchPattern p = StitchPattern.fromDraft(demo(false));
                Tag saved = StitchPattern.CODEC.encodeStart(NbtOps.INSTANCE, p).getOrThrow();
                log("saved as " + saved.getClass().getSimpleName() + ", " + p.packedSize() + " bytes; read back equal: " + StitchPattern.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow().equals(p));
                CompoundTag old = new CompoundTag();
                old.putString("title", "Old piece");
                ListTag palette = new ListTag();
                CompoundTag floss = new CompoundTag();
                floss.putString("code", "310");
                floss.putInt("rgb", 0);
                palette.add(floss);
                old.put("palette", palette);
                byte[] cells = new byte[4096];
                cells[0] = 1;
                cells[4095] = 1;
                old.putByteArray("cells", cells);
                StitchPattern migrated = StitchPattern.CODEC.parse(NbtOps.INSTANCE, old).getOrThrow();
                log("old save -> " + migrated + " bounds " + java.util.Arrays.toString(migrated.toDraft().bounds()));
                wait = 40;
                stage = 1;
            }
            case 1 -> {
                mc.gui.setScreen(new HoopScreen(InteractionHand.MAIN_HAND, false, StitchPattern.fromDraft(demo(false))));
                wait = 10;
                stage = 2;
            }
            case 2 -> {
                log("layout: guiScale " + h.guiScale + " texel " + h.texel + " cellPx " + h.cellPx + " clothPx " + h.clothPx + " cells shown " + h.view + " at " + h.viewX + "," + h.viewY);
                // variegated thread by number
                press(s, "Color code");
                type(s, "4010");
                wait = 3;
                stage = 3;
            }
            case 3 -> {
                shot("1_typing_variegated");
                key(s, "key.keyboard.enter");
                log("colour now " + h.color);
                for (int row = 4; row < 9; row++) mouse(s, gx(h, 6), gy(h, row), gx(h, 56), gy(h, row), L);
                // metallic
                press(s, "Color code");
                type(s, "E168");
                key(s, "key.keyboard.enter");
                log("colour now " + h.color);
                for (int row = 11; row < 15; row++) mouse(s, gx(h, 6), gy(h, row), gx(h, 40), gy(h, row), L);
                mouse(s, gx(h, 20), gy(h, 12), gx(h, 24), gy(h, 12), R);
                wait = 12;
                stage = 4;
            }
            case 4 -> {
                h.setColor(FlossPalette.byCode("4010"));
                shot("2_stitched");
                wait = 6;
                stage = 5;
            }
            case 5 -> {
                shot("3_variegated_selected_twinkle");
                log("view before scrolling " + h.viewX + "," + h.viewY);
                press(s, ">");
                log("view after one > " + h.viewX + "," + h.viewY + " sliding " + h.sliding() + " slide " + h.viewSlideX);
                wait = 1;
                stage = 50;
            }
            case 50 -> {
                shot("3b_sliding_right");
                log("slide one tick later " + h.viewSlideX + " sliding " + h.sliding());
                press(s, "v");
                key(s, "key.keyboard.right");
                log("view after v and the right key " + h.viewX + "," + h.viewY);
                StringBuilder stops = new StringBuilder();
                for (int i = 0; i < 8; i++) {
                    key(s, "key.keyboard.right");
                    stops.append(h.viewX).append(' ');
                }
                log("stops going right " + stops);
                stops.setLength(0);
                for (int i = 0; i < 8; i++) {
                    key(s, "key.keyboard.left");
                    stops.append(h.viewX).append(' ');
                }
                log("stops going left " + stops);
                for (int i = 0; i < 8; i++) key(s, "key.keyboard.right");
                for (int i = 0; i < 8; i++) key(s, "key.keyboard.down");
                log("view at the far corner " + h.viewX + "," + h.viewY);
                log("thread 4010 before the corner stitches: " + HoopScreen.VARIEGATED_USED.get("4010"));
                mouse(s, gx(h, 60), gy(h, 60), gx(h, 63), gy(h, 63), L);
                log("thread 4010 after 4 stitches: " + HoopScreen.VARIEGATED_USED.get("4010"));
                mouse(s, gx(h, 61), gy(h, 61), gx(h, 61), gy(h, 61), R);
                log("thread 4010 after unpicking one: " + HoopScreen.VARIEGATED_USED.get("4010"));
                wait = 12;
                stage = 6;
            }
            case 6 -> {
                shot("4_scrolled_corner");
                press(s, "Reset");
                wait = 6;
                stage = 7;
            }
            case 7 -> {
                shot("5_reset_confirm");
                log("screen " + s.getClass().getSimpleName());
                press(s, "Yes");
                wait = 6;
                stage = 8;
            }
            case 8 -> {
                log("after yes: " + s.getClass().getSimpleName());
                shot("6_after_reset");
                log("thread 4010 after Reset: " + HoopScreen.VARIEGATED_USED.get("4010"));
                press(s, "Undo");
                log("thread 4010 after undoing the Reset: " + HoopScreen.VARIEGATED_USED.get("4010"));
                press(s, "Undo");
                log("thread 4010 after undoing the unpick: " + HoopScreen.VARIEGATED_USED.get("4010"));
                press(s, "Undo");
                log("thread 4010 after undoing the 4 stitches: " + HoopScreen.VARIEGATED_USED.get("4010"));
                for (int i = 0; i < 3; i++) key(s, "key.keyboard.left");
                for (int i = 0; i < 3; i++) key(s, "key.keyboard.up");
                wait = 10;
                stage = 9;
            }
            case 9 -> {
                shot("7_after_undo");
                log("view " + h.viewX + "," + h.viewY + " bounds before moving stitches " + java.util.Arrays.toString(draftOf(h).bounds()));
                shiftKey(s, "key.keyboard.right");
                log("after Shift+right: view " + h.viewX + "," + h.viewY + " bounds " + java.util.Arrays.toString(draftOf(h).bounds()) + " stitch slide " + h.stitchSlideX);
                wait = 1;
                stage = 90;
            }
            case 90 -> {
                shot("7b_stitches_sliding");
                wait = 10;
                stage = 91;
            }
            case 91 -> {
                shot("7c_stitches_moved");
                int moves = 0;
                for (int i = 0; i < 20; i++) {
                    int[] before = draftOf(h).bounds();
                    shiftKey(s, "key.keyboard.down");
                    if (java.util.Arrays.equals(before, draftOf(h).bounds())) break;
                    moves++;
                }
                log("Shift+down moved " + moves + " times, then refused; bounds " + java.util.Arrays.toString(draftOf(h).bounds()) + " status '" + statusOf(h) + "'");
                wait = 10;
                stage = 92;
            }
            case 92 -> {
                shot("7d_refused");
                s.keyPressed(new KeyEvent(InputConstants.getKey("key.keyboard.z").getValue(), 0, ctrlBit()));
                log("after one Ctrl+Z bounds " + java.util.Arrays.toString(draftOf(h).bounds()));
                pressNth(s, "-", 0);
                log("zoomed out: texel " + h.texel + " cells shown " + h.view + " at " + h.viewX + "," + h.viewY + " clothPx " + h.clothPx);
                wait = 10;
                stage = 93;
            }
            case 93 -> {
                shot("7e_zoomed_out");
                StringBuilder ups = new StringBuilder();
                for (int i = 0; i < 30; i++) {
                    key(s, "key.keyboard.up");
                    ups.append(h.viewY).append(' ');
                }
                log("going up: " + ups);
                wait = 80;   // let the status line fade so the strip is clear
                stage = 94;
            }
            case 94 -> {
                shot("7f_numbers_strip");
                pressNth(s, "+", 0);
                pressNth(mc.gui.screen(), "+", 0);
                log("zoomed in twice: texel " + h.texel + " cells shown " + h.view + " at " + h.viewX + "," + h.viewY);
                wait = 12;
                stage = 95;
            }
            case 95 -> {
                shot("7g_zoomed_in_numbers");
                for (int i = 0; i < 4; i++) pressNth(s, "+", 0);
                log("zoomed all the way in: texel " + h.texel + " cells shown " + h.view);
                press(s, "Square");
                log("after the shape button: round " + h.round);
                wait = 12;
                stage = 96;
            }
            case 96 -> {
                shot("7h_round_zoomed_in");
                for (int i = 0; i < 10; i++) pressNth(s, "-", 0);
                log("zoomed all the way out: texel " + h.texel + " cells shown " + h.view + " at " + h.viewX + "," + h.viewY);
                wait = 12;
                stage = 97;
            }
            case 97 -> {
                shot("7i_round_zoomed_out");
                // back to the normal zoom for the rest
                while (h.texel < 2) pressNth(s, "+", 0);
                while (h.texel > 2) pressNth(s, "-", 0);
                press(s, "Round");
                log("back to: texel " + h.texel + " cells shown " + h.view + " round " + h.round);
                press(s, "Load");
                wait = 10;
                stage = 98;
            }
            case 98 -> {
                log("file list open: " + (s == null ? "none" : s.getClass().getSimpleName()) + ", files listed " + fileButtons(s, "Live Test.oxs"));
                java.nio.file.Files.writeString(ModFolders.patterns().resolve("Live Test.oxs"), "<chart></chart>");
                wait = 10;
                stage = 99;
            }
            case 99 -> {
                log("after adding a file with the list open: 'Live Test.oxs' shown " + fileButtons(s, "Live Test.oxs"));
                shot("7j_file_list_updated");
                java.nio.file.Files.delete(ModFolders.patterns().resolve("Live Test.oxs"));
                wait = 10;
                stage = 100;
            }
            case 100 -> {
                log("after deleting it: 'Live Test.oxs' shown " + fileButtons(s, "Live Test.oxs"));
                s.onClose();
                mc.gui.setScreen(new HoopScreen(InteractionHand.MAIN_HAND, true, StitchPattern.fromDraft(demo(false))));
                wait = 10;
                stage = 10;
            }
            case 10 -> {
                shot("8_round");
                mc.gui.setScreen(new PieceScreen(InteractionHand.MAIN_HAND, false, StitchPattern.fromDraft(demo(false)), DisplaySettings.DEFAULT));
                wait = 8;
                stage = 11;
            }
            case 11 -> {
                shot("9_framing");
                PieceScreen p = (PieceScreen) s;
                StringBuilder sizes = new StringBuilder();
                for (int i = 0; i < 3; i++) {
                    pressNth(mc.gui.screen(), "-", 0);
                    DisplaySettings d = displayOf((PieceScreen) mc.gui.screen());
                    sizes.append(Math.round(d.stitchesPerBlock())).append(' ');
                }
                log("smaller sizes " + sizes);
                wait = 6;
                stage = 111;
            }
            case 111 -> {
                shot("9b_framing_256");
                StringBuilder sizes = new StringBuilder();
                for (int i = 0; i < 8; i++) {
                    pressNth(mc.gui.screen(), "+", 0);
                    sizes.append(Math.round(displayOf((PieceScreen) mc.gui.screen()).stitchesPerBlock())).append(' ');
                }
                log("bigger sizes " + sizes);
                for (int i = 0; i < 5; i++) pressNth(mc.gui.screen(), "-", 0);
                pressNth(mc.gui.screen(), "+", 1);
                pressNth(mc.gui.screen(), "+", 1);
                press(mc.gui.screen(), ">");
                log("framing now " + displayOf((PieceScreen) mc.gui.screen()));
                wait = 6;
                stage = 12;
            }
            case 12 -> {
                shot("10_framing_changed");
                mc.createWorldOpenFlows().createFreshLevel("lcs_test",
                        new net.minecraft.world.level.LevelSettings("lcs_test", GameType.CREATIVE, net.minecraft.world.level.LevelSettings.DifficultySettings.DEFAULT, true, net.minecraft.world.level.WorldDataConfiguration.DEFAULT),
                        new net.minecraft.world.level.levelgen.WorldOptions(1234L, false, false),
                        net.minecraft.world.level.levelgen.presets.WorldPresets::createNormalWorldDimensions, s);
                stage = 13;
            }
            case 13 -> {
                if (mc.player == null || mc.level == null || mc.getSingleplayerServer() == null) return;
                if (s != null) {
                    mc.gui.setScreen(null);
                    return;
                }
                log("in world");
                wait = 60;
                stage = 14;
            }
            case 14 -> {
                IntegratedServer server = mc.getSingleplayerServer();
                server.execute(() -> {
                    ServerLevel level = server.overworld();
                    ServerPlayer sp = server.getPlayerList().getPlayers().get(0);
                    for (int x = -6; x <= 6; x++) for (int z = -5; z <= 5; z++) level.setBlockAndUpdate(new BlockPos(BX + x, BY - 1, BZ + z), Blocks.SMOOTH_STONE.defaultBlockState());
                    for (int x = -6; x <= 6; x++) for (int y = 0; y < 5; y++) level.setBlockAndUpdate(new BlockPos(BX + x, BY + y, BZ + 5), Blocks.SMOOTH_STONE.defaultBlockState());
                    level.setBlockAndUpdate(new BlockPos(BX - 5, BY + 1, BZ + 5), Blocks.GLASS.defaultBlockState());
                    // hanging (rotation 8 = facing north, towards the player)
                    place(level, new BlockPos(BX - 5, BY + 1, BZ + 4), false, false, 8, demo(false), DisplaySettings.DEFAULT);
                    place(level, new BlockPos(BX - 4, BY + 1, BZ + 4), true, false, 8, demo(false), DisplaySettings.DEFAULT);
                    place(level, new BlockPos(BX - 2, BY + 1, BZ + 4), false, false, 8, demo(false), new DisplaySettings(2, 4, 0, 0));
                    place(level, new BlockPos(BX, BY + 2, BZ + 4), false, false, 8, demo(true), DisplaySettings.DEFAULT);
                    place(level, new BlockPos(BX + 3, BY + 2, BZ + 4), true, false, 8, demo(true), new DisplaySettings(2, 1, 0, 0));
                    // the small sizes: 256 and 171 stitches to a block
                    place(level, new BlockPos(BX + 1, BY + 1, BZ + 4), false, false, 8, demo(true), new DisplaySettings(5, 1, 0, 0));
                    place(level, new BlockPos(BX + 2, BY + 1, BZ + 4), true, false, 8, demo(true), new DisplaySettings(6, 1, 0, 0));
                    place(level, new BlockPos(BX + 5, BY, BZ + 1), false, true, 8, demo(false), new DisplaySettings(5, 1, 0, 0));
                    // standing on the floor
                    place(level, new BlockPos(BX - 3, BY, BZ + 1), false, true, 8, demo(false), new DisplaySettings(2, 2, 0, 0));
                    place(level, new BlockPos(BX - 1, BY, BZ + 1), true, true, 6, demo(false), new DisplaySettings(2, 2, 0, 0));
                    place(level, new BlockPos(BX + 1, BY, BZ + 1), false, true, 10, demo(true), DisplaySettings.DEFAULT);
                    place(level, new BlockPos(BX + 3, BY, BZ + 1), false, true, 9, demo(false), DisplaySettings.DEFAULT);
                    sp.setGameMode(GameType.SURVIVAL);
                    sp.teleportTo(level, BX + 0.5, BY, BZ - 3.5, Set.of(), 0F, 2F, false);
                    sp.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.HOOP.get()));
                    sp.getInventory().add(new ItemStack(Items.PAPER, 3));
                    log("scene built; glass-backed piece state " + level.getBlockState(new BlockPos(BX - 5, BY + 1, BZ + 4)));
                });
                wait = 160;
                stage = 15;
            }
            case 15 -> {
                shot("11_world_front");
                IntegratedServer server = mc.getSingleplayerServer();
                server.execute(() -> server.getPlayerList().getPlayers().get(0).teleportTo(server.overworld(), BX + 2.5, BY + 0.2, BZ - 1.0, Set.of(), 60F, 8F, false));
                wait = 40;
                stage = 16;
            }
            case 16 -> {
                shot("12_world_stands");
                IntegratedServer server = mc.getSingleplayerServer();
                server.execute(() -> server.getPlayerList().getPlayers().get(0).teleportTo(server.overworld(), BX - 0.5, BY + 0.2, BZ + 3.75, Set.of(), 79F, -4F, false));
                wait = 40;
                stage = 30;
            }
            case 30 -> {
                shot("12b_world_wall_edge_on");
                IntegratedServer server = mc.getSingleplayerServer();
                server.execute(() -> server.getPlayerList().getPlayers().get(0).teleportTo(server.overworld(), BX + 6.3, BY + 0.1, BZ + 1.5, Set.of(), 90F, 12F, false));
                wait = 40;
                stage = 31;
            }
            case 31 -> {
                shot("12c_stands_side_profile");
                IntegratedServer server = mc.getSingleplayerServer();
                server.execute(() -> server.getPlayerList().getPlayers().get(0).teleportTo(server.overworld(), BX + 3.5, BY + 0.2, BZ - 0.7, Set.of(), 0F, 25F, false));
                wait = 40;
                stage = 32;
            }
            case 32 -> {
                shot("12d_stand_close_front");
                IntegratedServer server = mc.getSingleplayerServer();
                server.execute(() -> server.getPlayerList().getPlayers().get(0).teleportTo(server.overworld(), BX - 2.6, BY + 0.0, BZ + 4.35, Set.of(), 70F, 2F, false));
                wait = 40;
                stage = 33;
            }
            case 33 -> {
                shot("12e_round_edge_close");
                IntegratedServer server = mc.getSingleplayerServer();
                server.execute(() -> server.getPlayerList().getPlayers().get(0).teleportTo(server.overworld(), BX - 1.5, BY + 0.3, BZ + 3.3, Set.of(), 168F, 18F, false));
                wait = 40;
                stage = 17;
            }
            case 17 -> {
                shot("13_world_behind_stands");
                log("use hoop -> " + mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND).getClass().getSimpleName());
                wait = 20;
                stage = 18;
            }
            case 18 -> {
                log("after use screen " + (s == null ? "none" : s.getClass().getSimpleName()));
                if (h != null) {
                    log("survival hoop starts round " + h.round);
                    mouse(s, gx(h, 20), gy(h, 20), gx(h, 40), gy(h, 20), L);
                    press(s, "Square");
                    press(s, "Take Off Hoop");
                }
                wait = 20;
                stage = 19;
            }
            case 19 -> {
                IntegratedServer server = mc.getSingleplayerServer();
                server.execute(() -> {
                    ServerPlayer sp = server.getPlayerList().getPlayers().get(0);
                    for (int i = 0; i < sp.getInventory().getContainerSize(); i++) {
                        ItemStack st = sp.getInventory().getItem(i);
                        if (!st.isEmpty()) log("inventory " + i + ": " + st + " pattern=" + st.get(ModComponents.PATTERN.get()) + " round=" + st.get(ModComponents.ROUND.get()));
                        if (st.is(ModItems.CROSS_STITCH.get())) {
                            sp.getInventory().setItem(i, ItemStack.EMPTY);
                            sp.setItemInHand(InteractionHand.MAIN_HAND, st);
                        }
                    }
                });
                wait = 20;
                stage = 20;
            }
            case 20 -> {
                log("use finished piece -> " + mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND).getClass().getSimpleName());
                wait = 10;
                stage = 21;
            }
            case 21 -> {
                log("after using the piece: " + (s == null ? "none" : s.getClass().getSimpleName()));
                if (s instanceof PieceScreen) {
                    var field = PieceScreen.class.getDeclaredField("round");
                    field.setAccessible(true);
                    log("framing screen opens with round " + field.get(s));
                    pressNth(s, "-", 0);
                    press(mc.gui.screen(), "Frame: Round");
                    log("after the frame button round " + field.get(mc.gui.screen()));
                    press(mc.gui.screen(), "Done");
                } else {
                    ClientPacketDistributor.sendToServer(new SetDisplayPayload(true, new DisplaySettings(1, 1, 0, 0), false));
                }
                wait = 20;
                stage = 22;
            }
            case 22 -> {
                IntegratedServer server = mc.getSingleplayerServer();
                server.execute(() -> {
                    ServerLevel level = server.overworld();
                    ServerPlayer sp = server.getPlayerList().getPlayers().get(0);
                    ItemStack held = sp.getItemInHand(InteractionHand.MAIN_HAND);
                    log("held " + held + " display=" + held.get(ModComponents.DISPLAY.get()) + " round=" + held.get(ModComponents.ROUND.get()));
                    AABB area = new AABB(BX - 8, BY - 30, BZ - 8, BX + 8, BY + 8, BZ + 8);
                    level.destroyBlock(new BlockPos(BX - 2, BY + 1, BZ + 4), true);
                    log("after breaking one: " + level.getEntitiesOfClass(ItemEntity.class, area).size() + " item(s)");
                    level.setBlockAndUpdate(new BlockPos(BX - 5, BY + 1, BZ + 5), Blocks.AIR.defaultBlockState());
                    log("after removing the glass: " + level.getEntitiesOfClass(ItemEntity.class, area).size() + " item(s)");
                    level.setBlockAndUpdate(new BlockPos(BX + 3, BY - 1, BZ + 1), Blocks.AIR.defaultBlockState());
                    log("after removing the floor under a stand: " + level.getEntitiesOfClass(ItemEntity.class, area).size() + " item(s)");
                    for (ItemEntity e : level.getEntitiesOfClass(ItemEntity.class, area)) {
                        log("dropped " + e.getItem() + " at " + e.blockPosition() + " pattern=" + e.getItem().get(ModComponents.PATTERN.get()) + " display=" + e.getItem().get(ModComponents.DISPLAY.get()));
                    }
                    log("glass-backed now " + level.getBlockState(new BlockPos(BX - 5, BY + 1, BZ + 4)) + "; stand over hole now " + level.getBlockState(new BlockPos(BX + 3, BY, BZ + 1)));
                });
                wait = 20;
                stage = 23;
            }
            default -> {
                log("DONE");
                mc.stop();
            }
        }
    }

    private static void place(ServerLevel level, BlockPos pos, boolean round, boolean standing, int rotation, PatternDraft draft, DisplaySettings display) {
        BlockState state = ModBlocks.FRAMED_CROSS_STITCH.get().defaultBlockState()
                .setValue(FramedCrossStitchBlock.STANDING, standing).setValue(FramedCrossStitchBlock.ROTATION, rotation);
        level.setBlockAndUpdate(pos, state);
        if (level.getBlockEntity(pos) instanceof CrossStitchBlockEntity be) {
            ItemStack stack = new ItemStack(ModItems.FRAMED_CROSS_STITCH.get());
            ModComponents.setRound(stack, round);
            stack.set(ModComponents.PATTERN.get(), StitchPattern.fromDraft(draft));
            if (!display.equals(DisplaySettings.DEFAULT)) stack.set(ModComponents.DISPLAY.get(), display);
            be.applyComponentsFromItemStack(stack);
            be.setChanged();
            level.sendBlockUpdated(pos, state, state, 3);
        }
    }
}
