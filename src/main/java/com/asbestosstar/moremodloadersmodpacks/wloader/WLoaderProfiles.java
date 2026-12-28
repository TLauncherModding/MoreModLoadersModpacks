package com.asbestosstar.moremodloadersmodpacks.wloader;

import com.asbestosstar.moremodloadersmodpacks.nilloader.NilLoaderProfiles;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import net.minecraft.launcher.updater.VersionSyncInfo;

public final class WLoaderProfiles {
    public static final String LOADER_ID = "wloader";
    public static final String PREFIX = "WLoader-";
    public static final String BUILD = "1.3";
    public static final long DTO_ID = -26113L;

    private WLoaderProfiles() {}

    public static boolean supportsMinecraft(String game) {
        return game != null && game.matches("26\\.1(?:\\.[1-9][0-9]*)?");
    }

    public static List<String> catalog(List<VersionSyncInfo> versions) {
        return NilLoaderProfiles.catalog(versions).stream().filter(WLoaderProfiles::supportsMinecraft).toList();
    }

    public static String sharedVersionId(String game) {
        if (!supportsMinecraft(game)) throw new IllegalArgumentException("Unsupported W Mod Loader Minecraft version: " + game);
        return PREFIX + game;
    }

    public static JsonObject profile(String id, String game) {
        sharedVersionId(game);
        return NilLoaderProfiles.profile(id, game);
    }

    public static void ensureSharedProfile(Path root, String game) throws IOException {
        String id = sharedVersionId(game);
        Path directory = root.resolve("versions").resolve(id);
        Files.createDirectories(directory);
        Path target = directory.resolve(id + ".json");
        if (Files.isRegularFile(target)) return;
        Path temporary = Files.createTempFile(directory, ".wloader-", ".json");
        try {
            Files.writeString(temporary, profile(id, game).toString());
            try {
                Files.move(temporary, target);
            } catch (FileAlreadyExistsException e) {
                if (!Files.isRegularFile(target)) throw e;
            }
        } finally {
            Files.deleteIfExists(temporary);
        }
    }
}
