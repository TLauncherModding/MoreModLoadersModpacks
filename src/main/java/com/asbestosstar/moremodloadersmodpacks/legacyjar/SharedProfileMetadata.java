package com.asbestosstar.moremodloadersmodpacks.legacyjar;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;

/** Identifies legacy shared profiles after TLauncher saves resolved version metadata. */
public final class SharedProfileMetadata {
    private static final Set<String> FLATTENED_FIELDS = Set.of("id", "inheritsFrom", "jar", "legacyJarLoader", "libraries", "time", "releaseTime");

    private SharedProfileMetadata() {}

    public static boolean matches(Path metadata, JsonObject expected, Path vanillaMetadata) throws IOException {
        JsonObject saved = readObject(metadata);
        if (saved == null) return false;
        if (expected.equals(saved)) return true;
        // A resolved profile no longer has a parent. Do not relax validation of authored, inherited profiles.
        if (saved.has("inheritsFrom") || !same(saved, expected, "id") || !same(saved, expected, "type")) return false;
        for (String field : Set.of("jar", "legacyJarLoader")) {
            if (saved.has(field) && !same(saved, expected, field)) return false;
        }
        JsonObject vanilla = readObject(vanillaMetadata);
        if (vanilla == null && !Files.exists(vanillaMetadata, LinkOption.NOFOLLOW_LINKS)) {
            // TLauncher may save only the resolved child and never write the parent JSON.
            vanilla = mojangMetadata(expected.get("inheritsFrom").getAsString());
        }
        if (vanilla == null || !same(vanilla, expected.get("inheritsFrom"))) return false;
        JsonObject resolved = vanilla.deepCopy();
        for (var entry : expected.entrySet()) resolved.add(entry.getKey(), entry.getValue());
        for (var entry : saved.entrySet()) {
            String key = entry.getKey();
            if (!FLATTENED_FIELDS.contains(key) && !sameResolvedField(saved, resolved, key)) return false;
        }
        // These fields define the launch, unlike optional timestamps or download metadata.
        for (String field : Set.of("mainClass", "minecraftArguments", "arguments")) {
            if (!same(saved, resolved, field)) return false;
        }
        return librariesMatch(saved, expected, vanilla);
    }

    private static JsonObject mojangMetadata(String game) throws IOException {
        var manifest = readMojangJson(java.net.URI.create("https://piston-meta.mojang.com/mc/game/version_manifest_v2.json"));
        for (var entry : manifest.getAsJsonArray("versions")) {
            var version = entry.getAsJsonObject();
            if (!game.equals(version.get("id").getAsString())) continue;
            var uri = java.net.URI.create(version.get("url").getAsString());
            if (!"https".equals(uri.getScheme()) || !Set.of("piston-meta.mojang.com", "launchermeta.mojang.com").contains(uri.getHost())) {
                throw new IOException("Unexpected Mojang version metadata URL for " + game);
            }
            return readMojangJson(uri);
        }
        return null;
    }

    private static JsonObject readMojangJson(java.net.URI uri) throws IOException {
        var connection = (java.net.HttpURLConnection) uri.toURL().openConnection();
        connection.setInstanceFollowRedirects(false);
        connection.setConnectTimeout(5000);
        connection.setReadTimeout(5000);
        try {
            if (connection.getResponseCode() != 200) throw new IOException("Could not read Mojang metadata: " + uri);
            try (var reader = new java.io.InputStreamReader(connection.getInputStream(), java.nio.charset.StandardCharsets.UTF_8)) {
                return JsonParser.parseReader(reader).getAsJsonObject();
            }
        } catch (JsonParseException | IllegalStateException malformed) {
            throw new IOException("Invalid Mojang metadata: " + uri, malformed);
        } finally {
            connection.disconnect();
        }
    }

    private static boolean same(JsonObject left, JsonObject right, String key) {
        return java.util.Objects.equals(left.get(key), right.get(key));
    }

    private static boolean same(JsonObject vanilla, JsonElement game) {
        return game != null && game.equals(vanilla.get("id"));
    }

    private static JsonObject readObject(Path path) throws IOException {
        if (!Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)) return null;
        try {
            JsonElement parsed = JsonParser.parseString(Files.readString(path));
            return parsed.isJsonObject() ? parsed.getAsJsonObject() : null;
        } catch (JsonParseException malformed) {
            return null;
        }
    }

    private static boolean sameResolvedField(JsonObject saved, JsonObject resolved, String key) {
        if (same(saved, resolved, key)) return true;
        // TLauncher's asset-index DTO can omit the inherited SHA-1 on reserialization.
        if (!key.equals("assetIndex") || !saved.get(key).isJsonObject()
                || !resolved.has(key) || !resolved.get(key).isJsonObject()) return false;
        JsonObject actual = saved.getAsJsonObject(key);
        JsonObject inherited = resolved.getAsJsonObject(key).deepCopy();
        if (actual.has("sha1")) return false;
        inherited.remove("sha1");
        return actual.equals(inherited);
    }

    private static boolean librariesMatch(JsonObject saved, JsonObject expected, JsonObject vanilla) {
        var base = new HashSet<JsonObject>();
        var loader = new HashSet<JsonObject>();
        var actual = new HashSet<JsonObject>();
        if (!libraries(vanilla, base) || !libraries(expected, loader) || !libraries(saved, actual)) return false;
        if (!actual.containsAll(loader)) return false;
        base.addAll(loader);
        return base.containsAll(actual);
    }

    private static boolean libraries(JsonObject version, Set<JsonObject> output) {
        if (!version.has("libraries")) return true;
        if (!version.get("libraries").isJsonArray()) return false;
        for (JsonElement library : version.getAsJsonArray("libraries")) {
            if (!library.isJsonObject()) return false;
            JsonObject item = library.getAsJsonObject().deepCopy();
            JsonElement name = item.get("name");
            if (name == null || !name.isJsonPrimitive() || !name.getAsJsonPrimitive().isString()) return false;
            if (item.has("downloads")) {
                if (!item.get("downloads").isJsonObject()) return false;
                for (var entry : item.remove("downloads").getAsJsonObject().entrySet()) {
                    if (entry.getKey().equals("classifiers")) {
                        if (!entry.getValue().isJsonObject()) return false;
                        JsonObject classifiers = new JsonObject();
                        for (var classifier : entry.getValue().getAsJsonObject().entrySet()) {
                            String key = switch (classifier.getKey()) {
                                case "natives-linux", "natives-windows", "natives-osx",
                                        "natives-windows-32", "natives-windows-64" -> classifier.getKey().substring(8);
                                case "natives-macos" -> "osx";
                                default -> classifier.getKey();
                            };
                            if (!put(classifiers, key, classifier.getValue())) return false;
                        }
                        if (!put(item, "classifies", classifiers)) return false;
                    } else if (!put(item, entry.getKey(), entry.getValue())) return false;
                }
            }
            // Native and non-native entries can legitimately share one Maven coordinate.
            output.add(item);
        }
        return true;
    }

    private static boolean put(JsonObject object, String key, JsonElement value) {
        if (object.has(key) && !value.equals(object.get(key))) return false;
        object.add(key, value);
        return true;
    }
}
