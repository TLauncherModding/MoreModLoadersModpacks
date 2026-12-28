package com.asbestosstar.moremodloadersmodpacks.m3l;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.List;

/** Pinned runtime metadata. TLauncher downloads and verifies the libraries and vanilla client. */
public final class M3LProfiles {
    public static final String LOADER_ID = "m3l";
    public static final String GAME = "1.8.3";
    public static final String BUILD = "0.3b";
    public static final String SHARED_ID = "M3L-" + GAME;
    private static final String CUCHAZ = "https://maven.cuchazinteractive.com/";
    private static final String CENTRAL = "https://repo.maven.apache.org/maven2/";
    private static final List<Artifact> LIBRARIES = List.of(
            fromRepository("cuchaz:m3l:1.8.3-0.3b", CUCHAZ, 955278, "fd0c99887ead5d4833738b6c3d921c361d9bae85"),
            fromRepository("cuchaz:m3l-forge-api:1.8.3-0.2b-1334", CUCHAZ, 48688, "d52eb7fccea11f5cc847ab8e4dc473c6edf74698"),
            fromRepository("cuchaz:enigma-lib:0.10.4b", CUCHAZ, 453542, "988f38b9a1e99bec5cb56a49349cee08d1babdf7"),
            fromRepository("net.minecraft:launchwrapper:1.8", "https://libraries.minecraft.net/", 28927, "d4c0895977dd7f0b3f56281cee53a64d4c0c0322"),
            fromRepository("org.ow2.asm:asm-debug-all:4.1", CENTRAL, 342664, "dd6ba5c392d4102458494e29f54f70ac534ec2a2"),
            fromRepository("org.slf4j:slf4j-api:1.7.10", CENTRAL, 32119, "5b338f206827d88acd890739f400a9b7664e5984"),
            fromRepository("ch.qos.logback:logback-classic:1.1.2", CENTRAL, 270750, "b316e9737eea25e9ddd6d88eaeee76878045c6b2"),
            fromRepository("ch.qos.logback:logback-core:1.1.2", CENTRAL, 427729, "2d23694879c2c12f125dac5076bdfd5d771cc4cb"),
            fromRepository("org.javassist:javassist:3.19.0-GA", CENTRAL, 749499, "50120f69224dd8684b445a6f3a5b08fe9b5c60f6"));

    private M3LProfiles() {}

    public static boolean supportsMinecraft(String game) {
        return GAME.equals(game);
    }

    public static JsonObject profile(String id, String game) {
        if (!supportsMinecraft(game)) throw new IllegalArgumentException("Unsupported M3L Minecraft release: " + game);
        var json = new JsonObject();
        json.addProperty("id", id);
        json.addProperty("type", "modified");
        json.addProperty("inheritsFrom", game);
        json.addProperty("jar", game);
        json.addProperty("mainClass", "net.minecraft.launchwrapper.Launch");
        // TLauncher's legacy conversion replaces arguments.game when minecraftArguments is present.
        json.addProperty("minecraftArguments", "--username ${auth_player_name} --version ${version_name} "
                + "--gameDir ${game_directory} --assetsDir ${assets_root} --assetIndex ${assets_index_name} "
                + "--uuid ${auth_uuid} --accessToken ${auth_access_token} --userProperties ${user_properties} "
                + "--userType ${user_type} --tweakClass cuchaz.m3l.tweaker.TweakerClient");
        var libraries = new JsonArray();
        LIBRARIES.forEach(artifact -> libraries.add(artifact.library()));
        json.add("libraries", libraries);
        return json;
    }

    public static synchronized void ensureSharedProfile(Path root, String game) throws IOException {
        String id = SHARED_ID;
        Path directory = root.resolve("versions").resolve(id);
        if (Files.isSymbolicLink(directory)) {
            throw new IOException("Refusing to use a symlinked M3L profile directory: " + id);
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
            throw new IOException("Refusing to replace an existing M3L profile: " + id);
        }
        if (Files.exists(directory.resolve(id + ".jar"), LinkOption.NOFOLLOW_LINKS)) {
            throw new IOException("Refusing to replace an existing M3L profile JAR: " + id);
        }
        Files.createDirectories(directory);
        Path staged = Files.createTempFile(directory, ".m3l-", ".tmp");
        try {
            Files.writeString(staged, expected.toString());
            Files.move(staged, metadata);
        } finally {
            Files.deleteIfExists(staged);
        }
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
