package net.igobyjake.lillianscrossstitch.client;

import com.mojang.blaze3d.Blaze3D;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardWatchEventKinds;
import java.nio.file.WatchKey;
import java.nio.file.WatchService;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.stream.Stream;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/**
 * A plain list of the files in one of the mod's folders. Clicking one hands it back to the hoop screen.
 * Like Minecraft's resource pack screen, it watches the folder while it is open, so files added,
 * removed or renamed there (from Open Folder, say) show up straight away.
 */
public class FilePickerScreen extends Screen {
    private static final int ROW_HEIGHT = 22;

    private final Screen parent;
    private final Path folder;
    private final List<String> extensions;
    private final Consumer<Path> onPick;
    private List<Path> files = List.of();
    private int page;
    /** Tells us when the folder changes; null if the system can't watch it (then the folder is checked once a second). */
    private @Nullable WatchService watcher;
    private boolean watching;
    private int ticksSinceCheck;

    public FilePickerScreen(Screen parent, Component title, Path folder, List<String> extensions, Consumer<Path> onPick) {
        super(title);
        this.parent = parent;
        this.folder = folder;
        this.extensions = extensions;
        this.onPick = onPick;
    }

    private int rowsPerPage() {
        return Math.max(1, (this.height - 96) / ROW_HEIGHT);
    }

    @Override
    protected void init() {
        startWatching();
        files = listFiles();
        int rows = rowsPerPage();
        int pages = Math.max(1, (files.size() + rows - 1) / rows);
        page = Math.max(0, Math.min(page, pages - 1));
        int rowWidth = Math.min(320, this.width - 40);
        int left = (this.width - rowWidth) / 2;
        for (int i = 0; i < rows; i++) {
            int index = page * rows + i;
            if (index >= files.size()) break;
            Path file = files.get(index);
            String label = this.font.plainSubstrByWidth(file.getFileName().toString(), rowWidth - 10);
            this.addRenderableWidget(Button.builder(Component.literal(label), _ -> {
                this.minecraft.gui.setScreen(parent);
                onPick.accept(file);
            }).bounds(left, 44 + i * ROW_HEIGHT, rowWidth, 20).build());
        }
        int y = this.height - 28;
        int buttonWidth = Math.min(76, (rowWidth - 12) / 4);
        Button previous = this.addRenderableWidget(Button.builder(Component.literal("<"), _ -> {
            page--;
            this.rebuildWidgets();
        }).bounds(left, y, buttonWidth, 20).build());
        previous.active = page > 0;
        Button next = this.addRenderableWidget(Button.builder(Component.literal(">"), _ -> {
            page++;
            this.rebuildWidgets();
        }).bounds(left + buttonWidth + 4, y, buttonWidth, 20).build());
        next.active = page < pages - 1;
        this.addRenderableWidget(Button.builder(Component.translatable("gui.lillianscrossstitch.files.open_folder"), _ -> Blaze3D.openPath(folder))
                .bounds(left + 2 * (buttonWidth + 4), y, buttonWidth, 20).build());
        this.addRenderableWidget(Button.builder(CommonComponents.GUI_CANCEL, _ -> this.onClose())
                .bounds(left + 3 * (buttonWidth + 4), y, buttonWidth, 20).build());
    }

    private void startWatching() {
        if (watching) return;
        watching = true;
        try {
            WatchService service = folder.getFileSystem().newWatchService();
            folder.register(service, StandardWatchEventKinds.ENTRY_CREATE, StandardWatchEventKinds.ENTRY_DELETE, StandardWatchEventKinds.ENTRY_MODIFY);
            watcher = service;
        } catch (IOException | UnsupportedOperationException e) {
            watcher = null;   // fall back to looking at the folder every second
        }
    }

    @Override
    public void tick() {
        super.tick();
        boolean changed = false;
        if (watcher != null) {
            WatchKey key;
            while ((key = watcher.poll()) != null) {
                if (!key.pollEvents().isEmpty()) changed = true;
                key.reset();
            }
        } else if (++ticksSinceCheck >= 20) {
            ticksSinceCheck = 0;
            changed = true;
        }
        // only rebuild when the list of files really is different (a file still being copied sends many events)
        if (changed && !listFiles().equals(files)) this.rebuildWidgets();
    }

    @Override
    public void removed() {
        super.removed();
        if (watcher != null) {
            try {
                watcher.close();
            } catch (IOException ignored) {
                // nothing to do
            }
            watcher = null;
        }
    }

    private List<Path> listFiles() {
        List<Path> found = new ArrayList<>();
        try (Stream<Path> stream = Files.list(folder)) {
            stream.filter(Files::isRegularFile).filter(path -> {
                String name = path.getFileName().toString().toLowerCase(Locale.ROOT);
                return extensions.stream().anyMatch(name::endsWith);
            }).forEach(found::add);
        } catch (IOException ignored) {
            // an unreadable folder just shows as empty
        }
        found.sort((a, b) -> a.getFileName().toString().compareToIgnoreCase(b.getFileName().toString()));
        return found;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTicks) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTicks);
        graphics.centeredText(this.font, this.title, this.width / 2, 10, 0xFFFFFFFF);
        String where = this.font.plainSubstrByWidth(folder.toString(), this.width - 20, true);
        graphics.centeredText(this.font, where, this.width / 2, 24, 0xFFA0A0A0);
        if (files.isEmpty()) {
            graphics.centeredText(this.font, Component.translatable("gui.lillianscrossstitch.files.empty"), this.width / 2, 60, 0xFFD0D0D0);
        }
    }

    @Override
    public void onClose() {
        this.minecraft.gui.setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
