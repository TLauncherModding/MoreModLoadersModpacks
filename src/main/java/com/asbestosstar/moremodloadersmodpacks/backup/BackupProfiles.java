package com.asbestosstar.moremodloadersmodpacks.backup;

import com.asbestosstar.moremodloadersmodpacks.featurecreep.FeatureCreepInstall;
import com.asbestosstar.moremodloadersmodpacks.featurecreep.FeatureCreepProfiles;
import com.asbestosstar.moremodloadersmodpacks.osirus.OsirusProfiles;
import com.asbestosstar.moremodloadersmodpacks.plexus.PlexusProfiles;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/** Rehydrate only runtime artifacts not carried by the native TL Mods backup. */
public final class BackupProfiles {
    private BackupProfiles() {}

    public static String restore(Path versions, Path metadata, String original) throws IOException {
        String id = profileId(versions, metadata);
        Path root = versions.toAbsolutePath().normalize().getParent();
        try {
            var profile = JsonParser.parseString(original).getAsJsonObject();
            var saved = object(object(profile, "modpack"), "version");
            String loader = managedLoader(saved);
            if (loader == null) return original;
            String game = text(object(saved, "gameVersionDTO"), "name");
            if (!id.equals(text(profile, "id")) || game == null) {
                throw new IOException("Missing or inconsistent profile identity in backup: " + id);
            }
            switch (loader) {
                case FeatureCreepProfiles.LOADER_ID -> {
                    if (!FeatureCreepInstall.MAIN.equals(text(profile, "mainClass"))) {
                        throw new IOException("Unexpected FeatureCreep backup main class: " + id);
                    }
                    FeatureCreepInstall.restoreBackup(root, id, game);
                }
                case PlexusProfiles.LOADER_ID -> {
                    if (PlexusProfiles.restoreBackup(root, game, profile)) {
                        String relocated = profile.toString();
                        publish(metadata, relocated);
                        return relocated;
                    }
                }
                case OsirusProfiles.LOADER_ID -> {
                    validateOsirus(profile, game);
                    OsirusProfiles.stageRuntime(root, game);
                }
                default -> throw new AssertionError(loader);
            }
            return original;
        } catch (RuntimeException e) {
            throw new IOException("Invalid modpack backup profile: " + id, e);
        }
    }

    public static String profileId(Path versions, Path metadata) throws IOException {
        Path directory = versions.toAbsolutePath().normalize();
        Path file = metadata.toAbsolutePath();
        Path parent = file.getParent();
        if (!file.equals(file.normalize()) || parent == null || !directory.equals(parent.getParent())
                || !file.getFileName().toString().equals(parent.getFileName() + ".json")
                || Files.isSymbolicLink(parent) || Files.isSymbolicLink(file)) {
            throw new IOException("Unexpected backup profile path: " + metadata);
        }
        return parent.getFileName().toString();
    }

    static void validateOsirus(JsonObject profile, String game) throws IOException {
        if (!OsirusProfiles.supports(game) || !"com.osirus.loader.Bootstrapper".equals(text(profile, "mainClass"))) {
            throw new IOException("Invalid Osirus backup for Minecraft " + game);
        }
        var libraries = profile.get("libraries");
        int builds = 0;
        String expected = "com.osirus:osirus-loader:" + OsirusProfiles.build(game);
        if (libraries != null && libraries.isJsonArray()) for (var library : libraries.getAsJsonArray()) {
            String name = library.isJsonObject() ? text(library.getAsJsonObject(), "name") : null;
            if (name == null || !name.startsWith("com.osirus:osirus-loader:")) continue;
            if (!expected.equals(name)) throw new IOException("Incompatible Osirus backup build: " + name);
            builds++;
        }
        if (builds != 1) throw new IOException("Missing or duplicate Osirus backup build");
    }

    private static String managedLoader(JsonObject saved) throws IOException {
        var types = saved.get("minecraftVersionTypes");
        String loader = null;
        if (types != null && types.isJsonArray()) for (var entry : types.getAsJsonArray()) {
            String name = entry.isJsonObject() ? text(entry.getAsJsonObject(), "name") : null;
            if (!FeatureCreepProfiles.LOADER_ID.equals(name) && !PlexusProfiles.LOADER_ID.equals(name)
                    && !OsirusProfiles.LOADER_ID.equals(name)) continue;
            if (loader != null && !loader.equals(name)) throw new IOException("Conflicting loaders in modpack backup");
            loader = name;
        }
        return loader;
    }

    private static JsonObject object(JsonObject parent, String key) {
        JsonElement value = parent.get(key);
        return value != null && value.isJsonObject() ? value.getAsJsonObject() : new JsonObject();
    }

    private static String text(JsonObject parent, String key) {
        JsonElement value = parent.get(key);
        return value != null && value.isJsonPrimitive() && value.getAsJsonPrimitive().isString() ? value.getAsString() : null;
    }

    private static void publish(Path metadata, String json) throws IOException {
        Path partial = Files.createTempFile(metadata.getParent(), ".restore-", ".json");
        try {
            Files.writeString(partial, json);
            Files.move(partial, metadata, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } finally { Files.deleteIfExists(partial); }
    }
}
