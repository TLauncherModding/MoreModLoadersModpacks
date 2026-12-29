package com.asbestosstar.moremodloadersmodpacks.legacyjar;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import net.minecraft.launcher.versions.CompleteVersion;
import org.tlauncher.modpack.domain.client.version.ModpackVersionDTO;

/** Replaces only the game JAR on the launch classpath, leaving vanilla and libraries untouched. */
public final class LegacyLaunch {
    private LegacyLaunch() {}

    public static Collection<File> classPath(CompleteVersion version, Path root, Collection<File> original)
            throws IOException {
        LegacyRecipes.Loader loader = null;
        String savedGame = null;
        if (version.isModpack()) {
            if (version.getModpack().getVersion() instanceof ModpackVersionDTO metadata
                    && metadata.getMinecraftVersionTypes() != null) {
                var build = metadata.getMinecraftVersionName();
                var game = metadata.getGameVersionDTO();
                savedGame = game == null ? null : game.getName();
                for (var type : metadata.getMinecraftVersionTypes()) {
                    if (type == null) continue;
                    var candidate = LegacyRecipes.instanceLoader(type.getName(), type.getId(),
                            build == null ? null : build.getId(), game == null ? null : game.getName());
                    if (candidate == null || (candidate == LegacyRecipes.Loader.LITELOADER
                            && (game == null || !LegacyRecipes.supports(candidate, game.getName())))) continue;
                    if (loader != null && loader != candidate) {
                        throw new IOException("Multiple legacy loaders specified for " + version.getID());
                    }
                    loader = candidate;
                }
            }
        } else {
            loader = LegacyRecipes.sharedLoader(version.getID());
        }
        if (loader == null) return original;

        // CompleteVersion appends the inherited Minecraft client after its libraries.
        var entries = new ArrayList<>(original);
        if (entries.isEmpty()) throw new IOException("Missing game JAR for " + version.getID());
        int client = entries.size() - 1;
        Path vanilla = entries.get(client).toPath();
        String fileName = vanilla.getFileName().toString();
        String game = version.isModpack()
                ? savedGame
                : LegacyRecipes.sharedGame(loader, version.getID());
        boolean expectedName = expectedClient(fileName, game, version.getID());
        if (!LegacyRecipes.supports(loader, game) || !expectedName || !Files.isRegularFile(vanilla)) {
            throw new IOException("Missing or unsupported inherited game JAR for " + version.getID() + ": " + vanilla);
        }
        var recipe = LegacyRecipes.recipe(loader, game);
        Path cache = root.resolve("libraries").resolve("moremodloaders-legacy");
        Path output = cache.resolve("clients").resolve(loader.id).resolve(game).resolve(game + ".jar");
        Files.createDirectories(output.getParent());
        LegacyRuntime.install(cache.resolve("archives"), recipe, vanilla, output);
        entries.set(client, output.toFile());
        return entries;
    }
    static boolean expectedClient(String fileName, String game, String id) {
        return game != null && (fileName.equals(game + ".jar") || fileName.equals(id + ".jar"));
    }
}
