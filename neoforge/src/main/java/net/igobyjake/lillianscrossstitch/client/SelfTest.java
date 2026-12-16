package net.igobyjake.lillianscrossstitch.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.logging.LogUtils;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import javax.imageio.ImageIO;
import net.igobyjake.lillianscrossstitch.ModComponents;
import net.igobyjake.lillianscrossstitch.block.CrossStitchBlockEntity;
import net.igobyjake.lillianscrossstitch.block.FramedCrossStitchBlock;
import net.igobyjake.lillianscrossstitch.block.ModBlocks;
import net.igobyjake.lillianscrossstitch.item.ModItems;
import net.igobyjake.lillianscrossstitch.pattern.Floss;
import net.igobyjake.lillianscrossstitch.pattern.FlossPalette;
import net.igobyjake.lillianscrossstitch.pattern.PatternDraft;
import net.igobyjake.lillianscrossstitch.pattern.StitchLine;
import net.igobyjake.lillianscrossstitch.pattern.StitchPattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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
            for (int y = 0; y < 64; y++) for (int x = 0; x < 64; x++) {
                if ((x / 8 + y / 8) % 2 == 0 || (x % 8 != 0 && y % 8 != 0)) d.stitch(x, y, all.get((x / 4 + (y / 4) * 16) % 200));
            }
            return d;
        }
        Floss red = FlossPalette.byCode("666"), green = FlossPalette.byCode("700"), black = FlossPalette.byCode("310");
        String[] heart = { ".XX...XX.", "XXXX.XXXX", "XXXXXXXXX", "XXXXXXXXX", ".XXXXXXX.", "..XXXXX..", "...XXX...", "....X...." };
        for (int y = 0; y < heart.length; y++) for (int x = 0; x < 9; x++) if (heart[y].charAt(x) == 'X') d.stitch(27 + x, 24 + y, red);
        for (int x = 22; x < 42; x++) d.stitch(x, 38, green);
        d.lines.add(new StitchLine(22, 36, 41, 36, d.indexOf(black)));
        d.lines.add(new StitchLine(22, 36, 26, 30, d.indexOf(black)));
        d.lines.add(new StitchLine(41, 36, 37, 30, d.indexOf(black)));
        return d;
    }

    private static int real(int button) {
        return button == 0 ? InputConstants.MOUSE_BUTTON_LEFT : button == 1 ? InputConstants.MOUSE_BUTTON_RIGHT : InputConstants.MOUSE_BUTTON_MIDDLE;
    }

    private static void click(Screen s, double x, double y, int b) {
        int button = real(b);
        s.mouseClicked(new MouseButtonEvent(x, y, new MouseButtonInfo(button, 0)), false);
        s.mouseReleased(new MouseButtonEvent(x, y, new MouseButtonInfo(button, 0)));
    }

    private static void drag(Screen s, double x1, double y1, double x2, double y2, int b) {
        int button = real(b);
        s.mouseClicked(new MouseButtonEvent(x1, y1, new MouseButtonInfo(button, 0)), false);
        s.mouseDragged(new MouseButtonEvent(x2, y2, new MouseButtonInfo(button, 0)), x2 - x1, y2 - y1);
        s.mouseReleased(new MouseButtonEvent(x2, y2, new MouseButtonInfo(button, 0)));
    }

    // same sums as HoopScreen.init()
    private static int cell(Screen s) {
        return Math.max(1, Math.min(s.height - 6 - 26 - 12, s.width / 2 - 12 - 6) / 64);
    }

    private static int clothY(Screen s) {
        return 26 + 6 + Math.max(0, (s.height - 6 - 26 - 12 - cell(s) * 64) / 2);
    }

    private static int panelX(Screen s) {
        return 12 + cell(s) * 64 + 14;
    }

    private static int buttonsY(Screen s) {
        int panelW = Math.max(60, s.width - panelX(s) - 6);
        int cols = Math.max(1, Math.min(16, panelW / 12));
        return 26 + 22 + 5 * 12 + 12 + ((16 + cols - 1) / cols) * 12 + 4;
    }

    private static void step(Minecraft mc) throws Exception {
        Screen s = mc.gui.screen();
        switch (stage) {
            case 0 -> {
                if (mc.gui.overlay() != null || s == null) return;
                log("mouse buttons L/R/M = " + InputConstants.MOUSE_BUTTON_LEFT + "/" + InputConstants.MOUSE_BUTTON_RIGHT + "/" + InputConstants.MOUSE_BUTTON_MIDDLE);
                log("ready, screen " + s.getClass().getSimpleName() + " window " + mc.getWindow().getWidth() + "x" + mc.getWindow().getHeight() + " gui " + s.width + "x" + s.height);
                wait = 40;
                stage = 1;
            }
            case 1 -> {
                mc.gui.setScreen(new HoopScreen(InteractionHand.MAIN_HAND, false, StitchPattern.fromDraft(demo(false))));
                wait = 10;
                stage = 2;
            }
            case 2 -> {
                // type a colour, take the first match, stitch a row; screenshot mid-animation
                click(s, panelX(s) + 5, 31, 0);
                for (char c : "blue".toCharArray()) s.charTyped(new CharacterEvent(c));
                wait = 3;
                stage = 3;
            }
            case 3 -> {
                shot("1_square_typing");
                wait = 3;
                stage = 4;
            }
            case 4 -> {
                s.keyPressed(new KeyEvent(InputConstants.getKey("key.keyboard.enter").getValue(), 0, 0));
                int c = cell(s), cy = clothY(s);
                drag(s, 12 + 10 * c + 1, cy + 10 * c + 1, 12 + 30 * c + 1, cy + 14 * c + 1, 0);
                drag(s, 12 + 27 * c + 1, cy + 27 * c + 1, 12 + 29 * c + 1, cy + 27 * c + 1, 1);
                wait = 2;
                stage = 5;
            }
            case 5 -> {
                shot("2_square_stitching");
                // a reference picture
                Path file = ModFolders.reference().resolve("selftest_chart.png");
                BufferedImage img = new BufferedImage(1200, 900, BufferedImage.TYPE_INT_RGB);
                Graphics2D g = img.createGraphics();
                g.setColor(Color.WHITE);
                g.fillRect(0, 0, 1200, 900);
                for (int i = 0; i < 60; i++) for (int j = 0; j < 45; j++) {
                    g.setColor(new Color((i * 37) % 256, (j * 53) % 256, ((i + j) * 29) % 256));
                    if ((i + j) % 3 != 0) g.fillRect(i * 20 + 2, j * 20 + 2, 17, 17);
                }
                g.setColor(Color.BLACK);
                g.drawString("TEST CHART", 500, 450);
                g.dispose();
                ImageIO.write(img, "png", file.toFile());
                s.onFilesDrop(List.of(file));
                wait = 40;
                stage = 6;
            }
            case 6 -> {
                shot("3_reference");
                Path pdf = ModFolders.reference().resolve("selftest.pdf");
                try (org.apache.pdfbox.pdmodel.PDDocument doc = new org.apache.pdfbox.pdmodel.PDDocument()) {
                    for (int n = 0; n < 2; n++) {
                        org.apache.pdfbox.pdmodel.PDPage page = new org.apache.pdfbox.pdmodel.PDPage(org.apache.pdfbox.pdmodel.common.PDRectangle.A4);
                        doc.addPage(page);
                        try (org.apache.pdfbox.pdmodel.PDPageContentStream cs = new org.apache.pdfbox.pdmodel.PDPageContentStream(doc, page)) {
                            for (int i = 0; i < 25; i++) for (int j = 0; j < 35; j++) {
                                cs.setNonStrokingColor((i * 10) / 255F, (j * 7) / 255F, n == 0 ? 0.3F : 0.9F);
                                if ((i * j + n) % 4 != 0) cs.addRect(50 + i * 20, 80 + j * 20, 17, 17);
                                cs.fill();
                            }
                            cs.beginText();
                            cs.setNonStrokingColor(0F, 0F, 0F);
                            cs.setFont(new org.apache.pdfbox.pdmodel.font.PDType1Font(org.apache.pdfbox.pdmodel.font.Standard14Fonts.FontName.HELVETICA_BOLD), 28);
                            cs.newLineAtOffset(60, 800);
                            cs.showText("PDF test chart page " + (n + 1));
                            cs.endText();
                        }
                    }
                    doc.save(pdf.toFile());
                }
                s.onFilesDrop(List.of(pdf));
                wait = 160;
                stage = 30;
            }
            case 30 -> {
                shot("3b_pdf");
                wait = 2;
                stage = 31;
            }
            case 31 -> {
                int px = panelX(s), by = buttonsY(s);
                s.mouseScrolled(px + 60, by + 60, 0, 3);
                // line mode: mode button, then a line
                click(s, px + 10, by + 10, 0);
                wait = 5;
                stage = 7;
            }
            case 7 -> {
                int c = cell(s), cy = clothY(s);
                drag(s, 12 + 5 * c, cy + 50 * c, 12 + 58 * c, cy + 56 * c, 0);
                // bigger viewer
                click(s, panelX(s) + 52 + 2 + 58 + 2 + 18 + 18 + 26 + 8, buttonsY(s) + 10, 0);
                wait = 10;
                stage = 8;
            }
            case 8 -> {
                shot("4_lines_bigview");
                for (var child : s.children()) {
                    if (child instanceof net.minecraft.client.gui.components.AbstractWidget w) log("widget " + w.getMessage().getString() + " at " + w.getX() + "," + w.getY() + " " + w.getWidth() + "x" + w.getHeight() + " active=" + w.active);
                }
                // save file via Save button
                click(s, 114 + 20, 13, 0);
                wait = 5;
                stage = 9;
            }
            case 9 -> {
                shot("5_saved");
                log("pattern files: " + java.nio.file.Files.list(ModFolders.patterns()).map(p -> p.getFileName().toString()).toList());
                // file list
                click(s, 156 + 20, 13, 0);
                wait = 10;
                stage = 10;
            }
            case 10 -> {
                shot("6_filelist");
                log("screen now " + s.getClass().getSimpleName());
                // pick the first file
                click(s, s.width / 2.0, 44 + 10, 0);
                wait = 10;
                stage = 11;
            }
            case 11 -> {
                log("after pick screen " + (s == null ? "none" : s.getClass().getSimpleName()));
                mc.gui.setScreen(new HoopScreen(InteractionHand.MAIN_HAND, true, StitchPattern.fromDraft(demo(false))));
                wait = 10;
                stage = 12;
            }
            case 12 -> {
                shot("7_round");
                mc.createWorldOpenFlows().createFreshLevel("lcs_test",
                        new net.minecraft.world.level.LevelSettings("lcs_test", GameType.CREATIVE, net.minecraft.world.level.LevelSettings.DifficultySettings.DEFAULT, true, net.minecraft.world.level.WorldDataConfiguration.DEFAULT),
                        new net.minecraft.world.level.levelgen.WorldOptions(1234L, false, false),
                        net.minecraft.world.level.levelgen.presets.WorldPresets::createNormalWorldDimensions, s);
                stage = 13;
            }
            case 13 -> {
                if (total % 100 == 0) {
                    log("waiting for world: screen=" + (s == null ? "none" : s.getClass().getSimpleName()) + " player=" + (mc.player != null) + " level=" + (mc.level != null));
                    if (total % 1000 == 0) shot("7b_waiting_" + total);
                }
                if (mc.player == null || mc.level == null || mc.getSingleplayerServer() == null) return;
                if (s != null) {
                    log("closing " + s.getClass().getSimpleName());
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
                    for (int x = -4; x <= 4; x++) for (int z = -3; z <= 4; z++) level.setBlockAndUpdate(new BlockPos(BX + x, BY - 1, BZ + z), Blocks.SMOOTH_STONE.defaultBlockState());
                    for (int x = -4; x <= 4; x++) for (int y = 0; y < 4; y++) level.setBlockAndUpdate(new BlockPos(BX + x, BY + y, BZ + 4), Blocks.SMOOTH_STONE.defaultBlockState());
                    place(level, new BlockPos(BX - 2, BY + 1, BZ + 3), false, demo(false));
                    place(level, new BlockPos(BX - 1, BY + 1, BZ + 3), true, demo(false));
                    place(level, new BlockPos(BX, BY + 1, BZ + 3), false, demo(true));
                    place(level, new BlockPos(BX + 1, BY + 1, BZ + 3), true, demo(true));
                    place(level, new BlockPos(BX + 2, BY + 1, BZ + 3), true, new PatternDraft());
                    place(level, new BlockPos(BX - 2, BY + 2, BZ + 3), false, new PatternDraft());
                    sp.setGameMode(GameType.SURVIVAL);
                    sp.teleportTo(level, BX + 0.5, BY, BZ + 0.2, Set.of(), 0F, -12F, false);
                    sp.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.HOOP.get()));
                    sp.getInventory().add(new ItemStack(Items.PAPER, 3));
                    log("scene built, be=" + level.getBlockEntity(new BlockPos(BX, BY + 1, BZ + 3)));
                });
                wait = 80;
                stage = 15;
            }
            case 15 -> {
                shot("8_wall");
                log("use item -> " + mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND));
                wait = 20;
                stage = 16;
            }
            case 16 -> {
                log("after use screen " + (s == null ? "none" : s.getClass().getSimpleName()));
                if (s instanceof HoopScreen) {
                    int c = cell(s), cy = clothY(s);
                    drag(s, 12 + 20 * c + 1, cy + 20 * c + 1, 12 + 40 * c + 1, cy + 20 * c + 1, 0);
                    drag(s, 12 + 20 * c + 1, cy + 22 * c + 1, 12 + 20 * c + 1, cy + 40 * c + 1, 0);
                }
                wait = 12;
                stage = 17;
            }
            case 17 -> {
                shot("9_inworld_hoop");
                if (s instanceof HoopScreen) click(s, 282 + 30, 13, 0);
                wait = 20;
                stage = 18;
            }
            case 18 -> {
                log("after take off screen " + (s == null ? "none" : s.getClass().getSimpleName()));
                IntegratedServer server = mc.getSingleplayerServer();
                server.execute(() -> {
                    ServerLevel level = server.overworld();
                    ServerPlayer sp = server.getPlayerList().getPlayers().get(0);
                    for (int i = 0; i < sp.getInventory().getContainerSize(); i++) {
                        ItemStack st = sp.getInventory().getItem(i);
                        if (!st.isEmpty()) log("inventory " + i + ": " + st + " pattern=" + st.get(ModComponents.PATTERN.get()) + " name=" + st.getHoverName().getString());
                    }
                    BlockPos pos = new BlockPos(BX, BY + 1, BZ + 3);
                    level.destroyBlock(pos, true);
                    // break the wall behind another one: it should pop off
                    level.setBlockAndUpdate(new BlockPos(BX - 2, BY + 1, BZ + 4), Blocks.AIR.defaultBlockState());
                    for (ItemEntity e : level.getEntitiesOfClass(ItemEntity.class, new AABB(BX - 6, BY - 2, BZ - 6, BX + 6, BY + 6, BZ + 6))) {
                        log("dropped " + e.getItem() + " pattern=" + e.getItem().get(ModComponents.PATTERN.get()));
                    }
                    log("left state " + level.getBlockState(new BlockPos(BX - 2, BY + 1, BZ + 3)));
                    log("recipes: " + server.getRecipeManager().getRecipes().stream().map(r -> r.id().identifier().toString()).filter(id -> id.startsWith("lillianscrossstitch")).sorted().toList());
                });
                wait = 30;
                stage = 19;
            }
            case 19 -> {
                shot("10_after_break");
                wait = 5;
                stage = 20;
            }
            default -> {
                log("DONE");
                mc.stop();
            }
        }
    }

    private static void place(ServerLevel level, BlockPos pos, boolean round, PatternDraft draft) {
        BlockState state = (round ? ModBlocks.ROUND_FRAMED_CROSS_STITCH : ModBlocks.SQUARE_FRAMED_CROSS_STITCH).get().defaultBlockState().setValue(FramedCrossStitchBlock.FACING, Direction.NORTH);
        level.setBlockAndUpdate(pos, state);
        if (level.getBlockEntity(pos) instanceof CrossStitchBlockEntity be) {
            ItemStack stack = new ItemStack(round ? ModItems.ROUND_FRAMED_CROSS_STITCH.get() : ModItems.SQUARE_FRAMED_CROSS_STITCH.get());
            stack.set(ModComponents.PATTERN.get(), StitchPattern.fromDraft(draft));
            be.applyComponentsFromItemStack(stack);
            be.setChanged();
            level.sendBlockUpdated(pos, state, state, 3);
        }
    }
}
