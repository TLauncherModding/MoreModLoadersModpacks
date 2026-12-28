package com.asbestosstar.moremodloadersmodpacks.rift;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.List;

/** Pinned runtime metadata. TLauncher downloads and verifies the libraries and vanilla client. */
public final class RiftProfiles {
    private static final String ARCHIVE = "https://archive.org/download/rift-necessary-files-to-import-to-mojang-launcher/"
            + "Rift%20Necessary%20Files%20To%20Import%20To%20Mojang%20Launcher.zip/";
    private static final String CENTRAL = "https://repo.maven.apache.org/maven2/";
    private static final Artifact RIFT_113 = new Artifact("org.dimdev:rift:1.0.4-105",
            "https://github.com/DimensionalDevelopment/Rift/releases/download/v1.0.4-105/Rift-1.0.4-105.jar",
            160915, "0f84c50217505d3774a9ad4b0d25fdcbaa4282c2");
    private static final Artifact RIFT_1132 = archived("com.github.Chocohead:Rift:d4cd7b0",
            158673, "16a33ee7dcfe2e73e8f20d4f100ec38fc59accb9");
    private static final List<Artifact> COMMON = List.of(
            archived("org.dimdev:mixin:0.7.11-SNAPSHOT", 956409, "93a2cdb6dd711fd1609289ba0d982ff4464480d1"),
            fromRepository("org.ow2.asm:asm:6.2", CENTRAL, 111214, "1b6c4ff09ce03f3052429139c2a68e295cae6604"),
            fromRepository("org.ow2.asm:asm-commons:6.2", CENTRAL, 78919, "f0df1c69e34a0463679d7c8db36ddb4312836e76"),
            fromRepository("org.ow2.asm:asm-tree:6.2", CENTRAL, 50370, "61570e046111559f38d4e0e580c005f75988c0a6"),
            fromRepository("net.minecraft:launchwrapper:1.12", "https://libraries.minecraft.net/", 32999,
                    "111e7bea9c968cdb3d06ef4632bf7ff0824d0f36"));

    private RiftProfiles() {}

    public static String pinnedVersion(String game) {
        return rift(game).coordinate().split(":")[2];
    }

    public static JsonObject profile(String id, String game) {
        var loader = rift(game);
        var json = new JsonObject();
        json.addProperty("id", id);
        json.addProperty("type", "modified");
        json.addProperty("inheritsFrom", game);
        json.addProperty("jar", game);
        json.addProperty("mainClass", "net.minecraft.launchwrapper.Launch");
        var gameArgs = new JsonArray();
        gameArgs.add("--tweakClass");
        gameArgs.add("org.dimdev.riftloader.launch.RiftLoaderClientTweaker");
        var arguments = new JsonObject();
        arguments.add("game", gameArgs);
        json.add("arguments", arguments);
        var libraries = new JsonArray();
        libraries.add(loader.library());
        COMMON.forEach(artifact -> libraries.add(artifact.library()));
        json.add("libraries", libraries);
        return json;
    }

    public static synchronized void ensureSharedProfile(Path root, String game) throws IOException {
        String id = RiftVersions.sharedVersionId(game);
        Path directory = root.resolve("versions").resolve(id);
        if (Files.isSymbolicLink(directory)) {
            throw new IOException("Refusing to use a symlinked Rift profile directory: " + id);
        }
        Path metadata = directory.resolve(id + ".json");
        var expected = profile(id, game);
        if (Files.exists(metadata, LinkOption.NOFOLLOW_LINKS)) {
            if (Files.isRegularFile(metadata, LinkOption.NOFOLLOW_LINKS)) {
                try {
                    if (expected.equals(JsonParser.parseString(Files.readString(metadata)))) return;
                } catch (com.google.gson.JsonParseException ignored) {
                    // Treat unrecognized files as unmanaged.
                }
            }
            throw new IOException("Refusing to replace an existing Rift profile: " + id);
        }
        if (Files.exists(directory.resolve(id + ".jar"), LinkOption.NOFOLLOW_LINKS)) {
            throw new IOException("Refusing to replace an existing Rift profile JAR: " + id);
        }
        Files.createDirectories(directory);
        Path staged = Files.createTempFile(directory, ".rift-", ".tmp");
        try {
            Files.writeString(staged, expected.toString());
            Files.move(staged, metadata);
        } finally {
            Files.deleteIfExists(staged);
        }
    }

    private static Artifact rift(String game) {
        if ("1.13".equals(game)) return RIFT_113;
        if ("1.13.2".equals(game)) return RIFT_1132;
        throw new IllegalArgumentException("Unsupported Rift Minecraft release: " + game);
    }

    private static Artifact archived(String coordinate, int size, String sha1) {
        return new Artifact(coordinate, ARCHIVE + ("libraries/" + artifactPath(coordinate)).replace("/", "%2F"),
                size, sha1);
    }

    private static Artifact fromRepository(String coordinate, String base, int size, String sha1) {
        return new Artifact(coordinate, base + artifactPath(coordinate), size, sha1);
    }

    private static String artifactPath(String coordinate) {
        var parts = coordinate.split(":");
        return parts[0].replace('.', '/') + "/" + parts[1] + "/" + parts[2] + "/" + parts[1] + "-" + parts[2] + ".jar";
    }

    private record Artifact(String coordinate, String url, int size, String sha1) {
        JsonObject library() {
            var download = new JsonObject();
            download.addProperty("path", artifactPath(coordinate));
            download.addProperty("url", url);
            download.addProperty("size", size);
            download.addProperty("sha1", sha1);
            var downloads = new JsonObject();
            downloads.add("artifact", download);
            var library = new JsonObject();
            library.addProperty("name", coordinate);
            library.add("downloads", downloads);
            return library;
        }
    }
}
