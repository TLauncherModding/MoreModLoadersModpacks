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

    /** Restore the launch JAR omitted by a native TL Mods backup without changing its saved profile. */
    public static synchronized void restoreBackup(Path root, String id, String game) throws IOException {
        ensure(root, id, game, FeatureCreepReleases::list, FeatureCreepRuntime::prepare, true);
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
        return ensure(root, id, game, releases, preparer, false);
    }

    static JsonObject ensure(Path root, String id, String game, ReleaseSource releases, RuntimePreparer preparer,
                             boolean restoring) throws IOException {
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
        if (!restoring && (Files.exists(metadata) || Files.exists(jar)) && !game.equals(markedGame)) {
            throw new IOException("Refusing to replace an existing unmanaged FeatureCreep profile: " + id);
        }
        String previous = !restoring && game.equals(markedGame) && Files.isRegularFile(jar)
                && Files.isRegularFile(metadata) ? installed.getProperty("esr") : null;
        JsonObject savedProfile = restoring ? read(metadata) : null;
        String[] saved = restoring ? savedBundle(savedProfile) : null;
        if (restoring && Files.exists(marker) && (!game.equals(markedGame)
                || !saved[1].equals(installed.getProperty("esr"))
                || !saved[0].equals(installed.getProperty("bundleMinecraft")))) {
            throw new IOException("Conflicting FeatureCreep backup version information for " + id);
        }
        try {
            Optional<FeatureCreepVersions.Asset<FeatureCreepReleases.Installer>> candidate;
            try {
                var available = releases.list();
                if (restoring) {
                    available = available.stream().filter(asset -> saved[1].equals(asset.loaderVersion())
                            && saved[0].equals(asset.minecraftVersion())).toList();
                }
                candidate = FeatureCreepVersions.select(game, available, restoring ? null : previous);
            } catch (IOException e) {
                if (!restoring && previous != null) return read(metadata);
                throw e;
            }
            if (candidate.isEmpty()) {
                if (!restoring && previous != null) return read(metadata);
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
                if (restoring) {
                    for (var file : runtime.libraries()) checkExisting(file, root.resolve(stage.relativize(file)));
                    checkExisting(stage.resolve("profile.jar"), jar);
                }
                for (var file : runtime.libraries()) {
                    Path target = root.resolve(stage.relativize(file));
                    if (!restoring || !Files.exists(target)) publish(file, target);
                }
                Files.writeString(stage.resolve("version.json"), json.toString());
                installed.setProperty("minecraft", game);
                installed.setProperty("esr", asset.loaderVersion());
                installed.setProperty("bundleMinecraft", asset.minecraftVersion());
                try (var out = Files.newOutputStream(stage.resolve("profile.properties"))) { installed.store(out, null); }
                if (!restoring || !Files.exists(jar)) publish(stage.resolve("profile.jar"), jar);
                if (restoring) return savedProfile;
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

    static String[] savedBundle(JsonObject profile) throws IOException {
        String[] result = null;
        var libraries = profile.get("libraries");
        if (libraries != null && libraries.isJsonArray()) for (var library : libraries.getAsJsonArray()) {
            if (!library.isJsonObject()) continue;
            var name = library.getAsJsonObject().get("name");
            if (name == null || !name.isJsonPrimitive() || !name.getAsString().startsWith("com.asbestosstar:featurecreepmc-")) continue;
            var parts = name.getAsString().substring("com.asbestosstar:featurecreepmc-".length()).split(":", -1);
            if (result != null || parts.length != 2 || !FeatureCreepVersions.supportsMinecraft(parts[0])
                    || !FeatureCreepVersions.isEsr(parts[1])) throw new IOException("Invalid FeatureCreep backup bundle");
            result = parts;
        }
        if (result == null) throw new IOException("Missing FeatureCreep backup bundle");
        return result;
    }

    private static void checkExisting(Path source, Path target) throws IOException {
        if (Files.exists(target, LinkOption.NOFOLLOW_LINKS) && (Files.isSymbolicLink(target)
                || !Files.isRegularFile(target) || Files.mismatch(source, target) != -1)) {
            throw new IOException("Conflicting FeatureCreep runtime: " + target);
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
