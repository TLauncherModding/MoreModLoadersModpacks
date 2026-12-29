package com.asbestosstar.moremodloadersmodpacks.legacyjar;

import com.google.gson.JsonObject;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/** Legacy clients keep vanilla launch metadata and replace only the game classpath entry. */
public final class LegacyProfiles {
    private LegacyProfiles() {}

    public static JsonObject profile(String id, LegacyRecipes.Loader loader, String game) {
        if (!LegacyRecipes.supports(loader, game)) throw new IllegalArgumentException("Unsupported legacy client: " + game);
        var json = new JsonObject();
        json.addProperty("id", id);
        json.addProperty("type", "modified");
        json.addProperty("inheritsFrom", game);
        json.addProperty("jar", game);
        json.addProperty("legacyJarLoader", loader.id);
        return json;
    }

    public static synchronized void ensureSharedProfile(Path root, LegacyRecipes.Loader loader, String game) throws IOException {
        String id = LegacyRecipes.sharedId(loader, game);
        Path directory = root.resolve("versions").resolve(id);
        Path target = directory.resolve(id + ".json");
        if (Files.isSymbolicLink(directory) || Files.isSymbolicLink(target)) {
            throw new IOException("Refusing a symlinked legacy profile: " + id);
        }
        var expected = profile(id, loader, game);
        if (Files.exists(target, LinkOption.NOFOLLOW_LINKS)) {
            Path vanilla = root.resolve("versions").resolve(game).resolve(game + ".json");
            if (!SharedProfileMetadata.matches(target, expected, vanilla)) {
                throw new IOException("Refusing to overwrite an unmanaged legacy profile: " + id);
            }
            return;
        }
        Files.createDirectories(directory);
        Path temporary = Files.createTempFile(directory, ".legacy-profile-", ".json");
        try {
            Files.writeString(temporary, expected.toString());
            Files.move(temporary, target);
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    public static synchronized Path prepareClient(Path root, LegacyRecipes.Loader loader, String game, Path vanilla) throws IOException {
        if (!LegacyRecipes.supports(loader, game)) throw new IOException("Unsupported legacy client: " + game);
        Path cache = root.resolve("libraries").resolve("moremodloadersmodpacks").resolve("legacyjar");
        Path output = cache.resolve(LegacyRecipes.sharedId(loader, game) + ".jar");
        LegacyRuntime.install(cache.resolve("downloads"), LegacyRecipes.recipe(loader, game), vanilla, output);
        return output.toAbsolutePath().normalize();
    }
}
