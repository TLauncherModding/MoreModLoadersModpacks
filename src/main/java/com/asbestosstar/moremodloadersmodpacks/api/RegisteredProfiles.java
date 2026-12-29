package com.asbestosstar.moremodloadersmodpacks.api;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;

/** Internal adapter between the public provider API and launcher profiles. */
public final class RegisteredProfiles {
    private static final String LEGACY_PREFIX = "moreloaders-ext-";
    private static final ConcurrentHashMap<String, java.util.Map<String, LoaderRegistry.GameVersion>> CATALOGS = new ConcurrentHashMap<>();

    private RegisteredProfiles() {}

    public record Selection(LoaderRegistry.Loader loader, String game) {}

    public static String sharedId(LoaderRegistry.Loader loader, String game) {
        return loader.id() + "_" + game;
    }

    public static Selection identify(String id) {
        if (id == null) return null;
        int start = id.startsWith(LEGACY_PREFIX) ? LEGACY_PREFIX.length() : 0;
        int separator = id.indexOf('_', start);
        if (separator < 0) return null;
        var loader = LoaderRegistry.find(id.substring(start, separator));
        String game = id.substring(separator + 1);
        return loader != null && LoaderRegistry.isGameId(game) ? new Selection(loader, game) : null;
    }

    public static List<LoaderRegistry.GameVersion> discover(LoaderRegistry.Loader loader, List<String> vanilla) throws IOException {
        var allowed = new HashSet<>(vanilla);
        var found = new LinkedHashMap<String, LoaderRegistry.GameVersion>();
        for (var game : List.copyOf(loader.catalog().discover(List.copyOf(vanilla)))) {
            if (!allowed.contains(game.minecraft())) continue;
            if (found.putIfAbsent(game.minecraft(), game) != null) {
                throw new IOException("Duplicate Minecraft version from " + loader.id() + ": " + game.minecraft());
            }
        }
        CATALOGS.put(loader.id(), java.util.Map.copyOf(found));
        return List.copyOf(found.values());
    }

    private static List<String> builds(LoaderRegistry.Loader loader, String game) throws IOException {
        if (!LoaderRegistry.isGameId(game)) throw new IOException("Invalid Minecraft version: " + game);
        var entry = CATALOGS.getOrDefault(loader.id(), java.util.Map.of()).get(game);
        if (entry == null) throw new IOException("No catalog entry for " + loader.id() + " on Minecraft " + game);
        return entry.builds();
    }

    public static JsonObject instanceProfile(Path root, String id, LoaderRegistry.Loader loader, String game, String build) throws IOException {
        if (!builds(loader, game).contains(build == null ? "" : build)) throw new IOException("Unsupported loader build: " + build);
        return profile(root, id, loader, game, build, LoaderRegistry.Target.MODPACK);
    }

    public static synchronized void ensureSharedProfile(Path root, Selection selection) throws IOException {
        ensureSharedProfile(root, selection, sharedId(selection.loader(), selection.game()));
    }

    public static synchronized void ensureSharedProfile(Path root, Selection selection, String id) throws IOException {
        var loader = selection.loader();
        String game = selection.game();
        if (!selection.equals(identify(id))) throw new IOException("Invalid shared profile ID: " + id);
        Path versions = root.resolve("versions");
        Path directory = versions.resolve(id);
        Path metadata = directory.resolve(id + ".json");
        if (Files.isSymbolicLink(versions) || Files.isSymbolicLink(directory)) throw new IOException("Symlinked profile path: " + id);
        if (Files.exists(metadata, LinkOption.NOFOLLOW_LINKS)) {
            if (Files.isRegularFile(metadata, LinkOption.NOFOLLOW_LINKS)) {
                try {
                    var existing = JsonParser.parseString(Files.readString(metadata)).getAsJsonObject();
                    if (matches(existing, "id", id) && matches(existing, "inheritsFrom", game)
                            && matches(existing, "moreModLoadersProvider", loader.id())) return;
                } catch (com.google.gson.JsonParseException | IllegalStateException ignored) {
                    // Never replace a profile we cannot identify.
                }
            }
            throw new IOException("Refusing to replace an existing profile: " + id);
        }
        if (Files.exists(directory.resolve(id + ".jar"), LinkOption.NOFOLLOW_LINKS)
                || Files.exists(directory.resolve("TLauncherAdditional.json"), LinkOption.NOFOLLOW_LINKS)) {
            throw new IOException("Refusing to reuse existing profile files: " + id);
        }
        var profile = profile(root, id, loader, game, builds(loader, game).get(0), LoaderRegistry.Target.SHARED);
        Files.createDirectories(directory);
        Path staged = Files.createTempFile(directory, ".moreloaders-", ".tmp");
        try {
            Files.writeString(staged, profile.toString());
            Files.move(staged, metadata);
        } finally {
            Files.deleteIfExists(staged);
        }
    }

    private static JsonObject profile(Path root, String id, LoaderRegistry.Loader loader, String game, String build,
                                      LoaderRegistry.Target target) throws IOException {
        JsonObject supplied = loader.profiles().create(new LoaderRegistry.ProfileRequest(root, id, game, build, target));
        if (supplied == null || supplied.has("modpack")) throw new IOException("Invalid profile from " + loader.id());
        JsonObject result = supplied.deepCopy();
        result.addProperty("id", id);
        result.addProperty("inheritsFrom", game);
        result.addProperty("jar", game);
        result.addProperty("type", "modified");
        if (target == LoaderRegistry.Target.SHARED) result.addProperty("moreModLoadersProvider", loader.id());
        else result.remove("moreModLoadersProvider");
        return result;
    }

    private static boolean matches(JsonObject object, String key, String value) {
        var element = object.get(key);
        return element != null && element.isJsonPrimitive() && value.equals(element.getAsString());
    }
}
