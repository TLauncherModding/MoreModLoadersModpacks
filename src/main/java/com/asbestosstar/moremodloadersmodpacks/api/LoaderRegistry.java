package com.asbestosstar.moremodloadersmodpacks.api;

import com.google.gson.JsonObject;
import java.io.IOException;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;

/** Public registration API for the shared Versions selector and TL Mods → New Modpack. */
public final class LoaderRegistry {
    private static final Pattern LOADER_ID = Pattern.compile("[a-z][a-z0-9-]*(?:\\.[a-z][a-z0-9-]*)*");
    private static final Set<String> BUILT_IN_IDS = Set.of("vanilla", "forge", "fabric", "quilt", "neoforge", "optifine",
            "featurecreep", "m3l", "rift", "nilloader", "wloader", "plexus", "osirus", "liteloader",
            "forgeliteloader", "risugamimodloader", "modloader", "modloadermp", "legacyforge");
    private static final Map<String, Loader> LOADERS = new LinkedHashMap<>();

    private LoaderRegistry() {}

    /** Registers one loader in both selectors. Register at launcher startup, before opening either selector. */
    public static synchronized void register(Loader loader) {
        Objects.requireNonNull(loader, "loader");
        if (BUILT_IN_IDS.contains(loader.id()) || loader.id().startsWith("moreloaders.")
                || loader.id().startsWith("moreloaders-")) {
            throw new IllegalArgumentException("Reserved loader ID: " + loader.id());
        }
        if (LOADERS.putIfAbsent(loader.id(), loader) != null) {
            throw new IllegalArgumentException("A loader is already registered as " + loader.id());
        }
    }

    /** Returns a read-only snapshot in registration order. */
    public static synchronized List<Loader> registeredLoaders() {
        return List.copyOf(LOADERS.values());
    }

    /** Looks up a public provider by its persisted loader ID, or returns null. */
    public static synchronized Loader find(String id) {
        return LOADERS.get(id);
    }

    /** Use the stable upstream ID, for example {@code my-loader}. Previously registered dotted IDs remain valid. Labels may change. */
    public record Loader(String id, String label, Catalog catalog, ProfileFactory profiles) {
        public Loader {
            if (id == null || id.length() > 48 || !LOADER_ID.matcher(id).matches()) {
                throw new IllegalArgumentException("Invalid loader ID: " + id);
            }
            if (label == null || label.isBlank()) throw new IllegalArgumentException("Missing loader label");
            Objects.requireNonNull(catalog, "catalog");
            Objects.requireNonNull(profiles, "profiles");
        }
    }

    /** One exact base Minecraft version and supported builds, in preference order. */
    public record GameVersion(String minecraft, List<String> builds) {
        public GameVersion {
            if (!isGameId(minecraft)) throw new IllegalArgumentException("Invalid Minecraft version ID: " + minecraft);
            builds = List.copyOf(builds);
            if (builds.isEmpty() || builds.stream().anyMatch(String::isBlank)
                    || builds.stream().distinct().count() != builds.size()) {
                throw new IllegalArgumentException("Expected distinct, non-blank builds for " + minecraft);
            }
        }
    }

    private static final Pattern GAME_ID = Pattern.compile("[A-Za-z0-9](?:[A-Za-z0-9_.+-]{0,94}[A-Za-z0-9_+-])?");

    /** Whether a game ID is a safe single profile path component. Compatibility must be checked separately. */
    public static boolean isGameId(String minecraft) {
        return minecraft != null && GAME_ID.matcher(minecraft).matches();
    }

    @FunctionalInterface
    public interface Catalog {
        /**
         * Receives a read-only snapshot of the launcher's vanilla version IDs. Return compatible
         * games in display order; the first build is the default. Called off the Swing EDT. Use
         * bounded I/O and do not access Swing; multiple selectors may invoke this concurrently.
         */
        List<GameVersion> discover(List<String> vanillaVersions) throws IOException;
    }

    @FunctionalInterface
    public interface ProfileFactory {
        /**
         * Supplies an inherited client profile (for example, {@code mainClass}, {@code libraries},
         * and {@code arguments}). This mod assigns the ID, Minecraft parent, client JAR and profile
         * type and handles saving. Do not write the profile JSON or modify the vanilla client.
         * Called off the Swing EDT; use bounded I/O and allow concurrent calls.
         */
        JsonObject create(ProfileRequest request) throws IOException;
    }

    public enum Target { SHARED, MODPACK }

    /** The launcher's working directory, destination profile ID, and exact selected game/build. */
    public record ProfileRequest(Path workingDirectory, String profileId, String minecraft, String build, Target target) {}
}
