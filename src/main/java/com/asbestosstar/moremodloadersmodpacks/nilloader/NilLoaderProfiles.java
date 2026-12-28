package com.asbestosstar.moremodloadersmodpacks.nilloader;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.regex.Pattern;
import net.minecraft.launcher.updater.VersionSyncInfo;

public final class NilLoaderProfiles {
    public static final String LOADER_ID = "nilloader";
    public static final String PREFIX = "NilLoader-";
    public static final long DTO_ID = -14101L;
    private static final Pattern SAFE_ID = Pattern.compile("[A-Za-z0-9][A-Za-z0-9._+\\-]*");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private NilLoaderProfiles() {}

    public static boolean supportsMinecraft(String game) {
        return game != null && SAFE_ID.matcher(game).matches() && !game.startsWith(PREFIX);
    }

    public static List<String> catalog(List<VersionSyncInfo> versions) {
        return versions.stream().filter(info -> {
            var candidate = info.getLatestVersion();
            if (candidate == null || candidate.getReleaseType() == null) return false;
            return switch (candidate.getReleaseType()) {
                case RELEASE, SNAPSHOT, OLD_ALPHA, OLD_BETA -> true;
                default -> false;
            };
        }).map(VersionSyncInfo::getID).filter(NilLoaderProfiles::supportsMinecraft).distinct().toList();
    }

    public static String sharedVersionId(String game) {
        if (!supportsMinecraft(game)) throw new IllegalArgumentException("Invalid Minecraft version: " + game);
        return PREFIX + game;
    }

    public static JsonObject profile(String id, String game) {
        if (!supportsMinecraft(game)) throw new IllegalArgumentException("Invalid Minecraft version: " + game);
        var json = new JsonObject();
        json.addProperty("id", id);
        json.addProperty("inheritsFrom", game);
        json.addProperty("type", "modified");
        return json;
    }

    public static void ensureSharedProfile(Path root, String game) throws IOException {
        String id = sharedVersionId(game);
        Path directory = root.resolve("versions").resolve(id);
        Files.createDirectories(directory);
        Path target = directory.resolve(id + ".json");
        if (Files.isRegularFile(target)) return;
        Path temporary = Files.createTempFile(directory, ".nilloader-", ".json");
        try {
            Files.writeString(temporary, GSON.toJson(profile(id, game)));
            Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temporary);
        }
    }
}
