package net.igobyjake.lillianscrossstitch.client;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import net.igobyjake.lillianscrossstitch.LilliansCrossStitch;
import net.neoforged.fml.loading.FMLPaths;

/** Where the mod keeps the player's files: {@code config/lillianscrossstitch/}. */
public final class ModFolders {
    private ModFolders() {}

    /** Saved patterns (.oxs files). */
    public static Path patterns() {
        return folder("patterns");
    }

    /** Pictures and PDFs of patterns to look at while stitching. */
    public static Path reference() {
        return folder("reference");
    }

    private static Path folder(String name) {
        Path path = FMLPaths.CONFIGDIR.get().resolve(LilliansCrossStitch.MOD_ID).resolve(name);
        try {
            Files.createDirectories(path);
        } catch (IOException ignored) {
            // listing or saving will report the problem
        }
        return path;
    }
}
