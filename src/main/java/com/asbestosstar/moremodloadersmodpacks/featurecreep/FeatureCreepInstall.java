package com.asbestosstar.moremodloadersmodpacks.featurecreep;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.*;
import java.util.*;

public final class FeatureCreepInstall {
    public static final String PREFIX = "FeatureCreep-";
    public static final String MAIN = "asbestosstar.bootstrap.minecraft.VanillaMinecraftLauncher";
    private FeatureCreepInstall() {}

    public static synchronized JsonObject ensure(Path root, String id, String game) throws IOException {
        return ensure(root, id, game, FeatureCreepReleases::list, FeatureCreepRuntime::prepare);
    }

    @FunctionalInterface
    interface ReleaseSource {
        List<FeatureCreepVersions.Asset<FeatureCreepReleases.Installer>> list() throws IOException, InterruptedException;
    }

    @FunctionalInterface
    interface RuntimePreparer {
        FeatureCreepRuntime.Prepared prepare(Path stage, String id, String game,
                FeatureCreepVersions.Asset<FeatureCreepReleases.Installer> asset) throws IOException, InterruptedException;
    }

    static JsonObject ensure(Path root, String id, String game, ReleaseSource releases, RuntimePreparer preparer)
            throws IOException {
        if (!FeatureCreepVersions.supportsMinecraft(game) || id.isBlank() || id.equals(".") || id.equals("..")
                || !Path.of(id).getFileName().toString().equals(id) || id.indexOf('\\') >= 0) {
            throw new IOException("Invalid FeatureCreep profile: " + id);
        }
        root = root.toAbsolutePath();
        Path dest = root.resolve("versions").resolve(id);
        Path metadata = dest.resolve(id + ".json");
        Path marker = dest.resolve("featurecreep.properties");
        Path jar = dest.resolve(id + ".jar");
        Properties installed = new Properties();
        if (Files.isRegularFile(marker)) {
            try (var in = Files.newInputStream(marker)) { installed.load(in); }
        }
        String markedGame = installed.getProperty("minecraft");
        if ((Files.exists(metadata) || Files.exists(jar)) && !game.equals(markedGame)) {
            throw new IOException("Refusing to replace an existing unmanaged FeatureCreep profile: " + id);
        }
        String previous = game.equals(markedGame) && Files.isRegularFile(jar)
                && Files.isRegularFile(metadata) ? installed.getProperty("esr") : null;
        try {
            Optional<FeatureCreepVersions.Asset<FeatureCreepReleases.Installer>> candidate;
            try {
                candidate = FeatureCreepVersions.select(game, releases.list(), previous);
            } catch (IOException e) {
                if (previous != null) return read(metadata);
                throw e;
            }
            if (candidate.isEmpty()) {
                if (previous != null) return read(metadata);
                throw new IOException("No compatible FeatureCreep ESR installer for Minecraft " + game);
            }
            var asset = candidate.orElseThrow();
            Files.createDirectories(root);
            Path stage = Files.createTempDirectory(root, ".featurecreep-");
            try {
                var runtime = preparer.prepare(stage, id, game, asset);
                var json = runtime.profile();
                if (previous != null) {
                    var existing = read(metadata);
                    if (existing.has("modpack")) json.add("modpack", existing.get("modpack"));
                }
                // Copy the launch JAR before publishing libraries: its source may be one of them.
                Files.copy(runtime.bundle(), stage.resolve("profile.jar"));
                for (var file : runtime.libraries()) {
                    publish(file, root.resolve(stage.relativize(file)));
                }
                Files.writeString(stage.resolve("version.json"), json.toString());
                installed.setProperty("minecraft", game);
                installed.setProperty("esr", asset.loaderVersion());
                installed.setProperty("bundleMinecraft", asset.minecraftVersion());
                try (var out = Files.newOutputStream(stage.resolve("profile.properties"))) { installed.store(out, null); }
                publish(stage.resolve("profile.jar"), jar);
                publish(stage.resolve("version.json"), metadata);
                publish(stage.resolve("profile.properties"), marker);
                return json;
            } finally {
                try (var paths = Files.walk(stage)) {
                    for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) Files.deleteIfExists(path);
                } catch (IOException ignored) { /* Installation result is independent of stage cleanup. */ }
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("FeatureCreep installation interrupted", e);
        } catch (Exception e) {
            if (e instanceof IOException io) throw io;
            throw new IOException("Could not install FeatureCreep", e);
        }
    }

    public static String installedGame(Path root, String id) throws IOException {
        Path marker = root.resolve("versions").resolve(id).resolve("featurecreep.properties");
        if (!Files.isRegularFile(marker)) return null;
        var properties = new Properties();
        try (var in = Files.newInputStream(marker)) { properties.load(in); }
        return properties.getProperty("minecraft");
    }

    private static JsonObject read(Path path) throws IOException {
        return JsonParser.parseString(Files.readString(path)).getAsJsonObject();
    }

    private static void publish(Path from, Path to) throws IOException {
        Files.createDirectories(to.getParent());
        try { Files.move(from, to, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING); }
        catch (AtomicMoveNotSupportedException e) { Files.move(from, to, StandardCopyOption.REPLACE_EXISTING); }
    }
}
