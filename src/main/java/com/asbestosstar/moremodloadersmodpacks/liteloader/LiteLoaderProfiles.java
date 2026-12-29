package com.asbestosstar.moremodloadersmodpacks.liteloader;

import com.asbestosstar.moremodloadersmodpacks.legacyjar.LegacyProfiles;
import com.asbestosstar.moremodloadersmodpacks.legacyjar.LegacyRecipes;
import com.asbestosstar.moremodloadersmodpacks.legacyjar.SharedProfileMetadata;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;

/** Exact installer-era LiteLoader and Forge pairings, plus verified historical overlays. */
public final class LiteLoaderProfiles {
    public enum Loader {
        LITE("liteloader", "LiteLoader", -112201),
        FORGE_LITE("forgeliteloader", "ForgeLiteLoader", -112202);

        public final String id, label;
        public final long dtoId;
        Loader(String id, String label, long dtoId) {
            this.id = id;
            this.label = label;
            this.dtoId = dtoId;
        }
    }

    private static final JsonObject PINS = JsonParser.parseReader(new InputStreamReader(Objects.requireNonNull(
            LiteLoaderProfiles.class.getResourceAsStream("/liteloader/profiles.json")), StandardCharsets.UTF_8)).getAsJsonObject();

    private LiteLoaderProfiles() {}

    public static Loader loader(String id) {
        for (var loader : Loader.values()) if (loader.id.equals(id)) return loader;
        return null;
    }

    static JsonObject pin(String game) {
        return game == null ? null : PINS.getAsJsonObject(game);
    }

    public static boolean supports(Loader loader, String game) {
        if (loader == null || game == null) return false;
        var recipe = pin(game);
        return loader == Loader.LITE ? recipe != null || LegacyRecipes.supports(LegacyRecipes.Loader.LITELOADER, game)
                : recipe != null && recipe.has("forge");
    }

    public static List<String> catalog(Loader loader, List<String> vanilla) {
        return vanilla.stream().filter(game -> supports(loader, game)).distinct().toList();
    }

    public static String sharedId(Loader loader, String game) {
        if (!supports(loader, game)) throw new IllegalArgumentException("Unsupported LiteLoader profile: " + game);
        return loader.id + "-" + game;
    }

    public static Loader sharedLoader(String id) {
        if (id != null) for (var loader : Loader.values()) {
            if (id.startsWith(loader.id + "-") && supports(loader, sharedGame(loader, id))) return loader;
        }
        return null;
    }

    public static String sharedGame(Loader loader, String id) {
        return id.substring(loader.id.length() + 1);
    }

    public static String build(Loader loader, String game) {
        if (!supports(loader, game)) throw new IllegalArgumentException("Unsupported LiteLoader build: " + game);
        var recipe = pin(game);
        if (recipe == null) return LegacyRecipes.build(LegacyRecipes.Loader.LITELOADER, game);
        String lite = recipe.get("build").getAsString();
        return loader == Loader.LITE ? lite : "Forge " + recipe.getAsJsonObject("forge").get("build").getAsString() + " + LiteLoader " + lite;
    }

    public static JsonObject profile(String id, Loader loader, String game) {
        if (!supports(loader, game)) throw new IllegalArgumentException("Unsupported LiteLoader Minecraft release: " + game);
        var recipe = pin(game);
        if (recipe == null) return LegacyProfiles.profile(id, LegacyRecipes.Loader.LITELOADER, game);
        var json = recipe.getAsJsonObject(loader == Loader.LITE ? "standalone" : "forge").deepCopy();
        json.remove("build");
        json.addProperty("id", id);
        json.addProperty("type", "modified");
        json.addProperty("inheritsFrom", game);
        json.addProperty("jar", game);
        json.addProperty("mainClass", "net.minecraft.launchwrapper.Launch");
        // The launch hook adds the embedded LiteLoader JAR; it is not a downloadable Maven library.
        return json;
    }

    public static synchronized void ensureSharedProfile(Path root, Loader loader, String game) throws IOException {
        String id = sharedId(loader, game);
        Path directory = root.resolve("versions").resolve(id);
        Path metadata = directory.resolve(id + ".json");
        var expected = profile(id, loader, game);
        Path client = directory.resolve(id + ".jar");
        boolean hasClient = Files.exists(client, LinkOption.NOFOLLOW_LINKS);
        if (Files.isSymbolicLink(directory) || (hasClient && !Files.isRegularFile(client, LinkOption.NOFOLLOW_LINKS))) {
            throw new IOException("Refusing to reuse an unmanaged LiteLoader profile: " + id);
        }
        if (Files.exists(metadata, LinkOption.NOFOLLOW_LINKS)) {
            Path vanilla = root.resolve("versions").resolve(game).resolve(game + ".json");
            if (SharedProfileMetadata.matches(metadata, expected, vanilla)) return;
            throw new IOException("Refusing to replace an unmanaged LiteLoader profile: " + id);
        }
        // TLauncher may copy vanilla to the profile-named JAR on first launch.
        // Reuse it only alongside our exact metadata, never adopt an orphan JAR.
        if (hasClient) throw new IOException("Refusing to reuse an unmanaged LiteLoader profile: " + id);
        Files.createDirectories(directory);
        Path staged = Files.createTempFile(directory, ".liteloader-", ".tmp");
        try {
            Files.writeString(staged, expected.toString());
            Files.move(staged, metadata);
        } finally {
            Files.deleteIfExists(staged);
        }
    }
}
