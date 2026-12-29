package com.asbestosstar.moremodloadersmodpacks.liteloader;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import net.minecraft.launcher.versions.CompleteVersion;
import org.tlauncher.modpack.domain.client.version.ModpackVersionDTO;

public final class LiteLoaderLaunch {
    private LiteLoaderLaunch() {}

    public static Collection<File> classPath(CompleteVersion version, Path root, Collection<File> original) throws IOException {
        LiteLoaderProfiles.Loader loader = null;
        String game = null;
        if (version.isModpack()) {
            if (version.getModpack().getVersion() instanceof ModpackVersionDTO metadata
                    && metadata.getMinecraftVersionTypes() != null) {
                for (var type : metadata.getMinecraftVersionTypes()) {
                    var candidate = type == null ? null : LiteLoaderProfiles.loader(type.getName());
                    if (candidate == null) continue;
                    if (loader != null && loader != candidate) throw new IOException("Multiple LiteLoader types in " + version.getID());
                    loader = candidate;
                }
                if (metadata.getGameVersionDTO() != null) game = metadata.getGameVersionDTO().getName();
            }
        } else {
            loader = LiteLoaderProfiles.sharedLoader(version.getID());
            if (loader != null) game = LiteLoaderProfiles.sharedGame(loader, version.getID());
        }
        if (loader == null) return original;
        if (!LiteLoaderProfiles.supports(loader, game)) throw new IOException("Unsupported LiteLoader Minecraft version: " + game);
        var pin = LiteLoaderProfiles.pin(game);
        if (pin == null) return original; // Old releases were overlaid by LegacyLaunch.
        return withRuntime(version.getID(), game, original, () -> LiteLoaderRuntime.ensure(root, pin));
    }

    static Collection<File> withRuntime(String profileId, String game, Collection<File> original,
                                        RuntimeJar runtime) throws IOException {
        var files = new ArrayList<>(original);
        if (files.isEmpty()) throw new IOException("Missing Minecraft client JAR for " + profileId);
        // TLauncher can copy the inherited client to versions/<profileId>/<profileId>.jar.
        var client = files.getLast();
        String name = client.getName();
        if (!(name.equals(game + ".jar") || name.equals(profileId + ".jar"))
                || !Files.isRegularFile(client.toPath())) {
            throw new IOException("Missing or unexpected Minecraft client JAR for " + profileId + ": " + client);
        }
        files.add(files.size() - 1, runtime.resolve().toFile());
        return files;
    }

    @FunctionalInterface
    interface RuntimeJar {
        Path resolve() throws IOException;
    }
}
