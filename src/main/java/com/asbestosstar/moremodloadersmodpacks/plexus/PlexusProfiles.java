package com.asbestosstar.moremodloadersmodpacks.plexus;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.Set;

/** Native installation shared by the Versions dropdown and TL Mods. */
public final class PlexusProfiles {
    public static final String LOADER_ID = "plexus";
    public static final String PREFIX = "Plexus-";
    public static final long DTO_ID = -2603L;

    private PlexusProfiles() {}

    public record Catalog(String version, Set<String> games) {}

    public static Catalog catalog(Path root) throws IOException {
        var release = PlexusReleases.latest(root);
        return new Catalog(release.version(), Set.copyOf(release.games()));
    }

    public static boolean validGame(String game) {
        return game != null && game.matches("[0-9]+(?:\\.[0-9]+){1,3}");
    }

    public static synchronized JsonObject instanceProfile(Path root, String id, String game) throws IOException {
        return prepare(root, id, game);
    }

    public static synchronized void ensureSharedProfile(Path root, String game) throws IOException {
        if (!validGame(game)) throw new IOException("Invalid Minecraft version for Plexus: " + game);
        String id = PREFIX + game;
        Path directory = root.resolve("versions").resolve(id);
        Path metadata = directory.resolve(id + ".json");
        if (Files.isSymbolicLink(directory) || Files.isSymbolicLink(metadata)) {
            throw new IOException("Refusing a symlinked Plexus profile: " + id);
        }
        if (Files.exists(metadata, LinkOption.NOFOLLOW_LINKS)) {
            var existing = VerifiedDownloads.parse(metadata);
            if (!id.equals(VerifiedDownloads.string(existing, "id"))
                    || !game.equals(VerifiedDownloads.string(existing, "inheritsFrom"))
                    || !existing.has("plexusManaged")) throw new IOException("Refusing to overwrite an unmanaged Plexus profile: " + id);
        } else if (Files.exists(directory.resolve(id + ".jar"), LinkOption.NOFOLLOW_LINKS)) {
            throw new IOException("Refusing to overwrite an unmanaged Plexus JAR: " + id);
        }
        var profile = prepare(root, id, game);
        Files.createDirectories(directory);
        Path partial = Files.createTempFile(directory, ".plexus-", ".tmp");
        try {
            Files.writeString(partial, profile.toString());
            PlexusFiles.move(partial, metadata);
        } finally { Files.deleteIfExists(partial); }
    }

    private static JsonObject prepare(Path root, String id, String game) throws IOException {
        if (!validGame(game)) throw new IOException("Invalid Minecraft version for Plexus: " + game);
        root = root.toAbsolutePath().normalize();
        var release = PlexusReleases.latest(root);
        if (!release.games().contains(game)) throw new IOException("Plexus " + release.version() + " does not support Minecraft " + game);
        Path libraries = root.resolve("libraries");
        PlexusReleases.extract(release, libraries);
        var remapped = ClientGameRemap.isObfuscated(game)
                ? ClientGameRemap.prepare(new VerifiedDownloads(PlexusFiles::download), root, game, ignored -> {}) : null;
        return profile(libraries, id, game, release, remapped);
    }

    static JsonObject profile(Path libraryRoot, String id, String game, PlexusReleases.Release release, ClientGameRemap.Prepared remapped) {
        var json = new JsonObject();
        json.addProperty("id", id);
        json.addProperty("type", "modified");
        json.addProperty("inheritsFrom", game);
        json.addProperty("jar", game);
        json.addProperty("mainClass", release.main());
        json.addProperty("plexusManaged", release.version());
        var java = new JsonObject();
        java.addProperty("component", "java-runtime-epsilon");
        java.addProperty("majorVersion", ClientGameRemap.RUNTIME_JAVA);
        json.add("javaVersion", java);
        var libraries = new JsonArray();
        for (var library : release.libraries()) libraries.add(library(library.name(), library.path(), library.sha1(), library.size()));
        var jvm = new JsonArray();
        jvm.add("-javaagent:" + libraryRoot.resolve(release.agent().path()));
        if (remapped != null) {
            libraries.add(library(remapped.libraryName(), remapped.libraryPath(), remapped.jar().sha1(), remapped.jar().size()));
            jvm.add("-Dplexus.gameJar=" + libraryRoot.resolve(remapped.libraryPath()));
        }
        var arguments = new JsonObject();
        arguments.add("jvm", jvm);
        json.add("arguments", arguments);
        json.add("libraries", libraries);
        return json;
    }

    private static JsonObject library(String name, String path, String sha1, long size) {
        var artifact = new JsonObject();
        artifact.addProperty("path", path);
        artifact.addProperty("sha1", sha1);
        artifact.addProperty("size", size);
        artifact.addProperty("url", "");
        var downloads = new JsonObject();
        downloads.add("artifact", artifact);
        var result = new JsonObject();
        result.addProperty("name", name);
        result.add("downloads", downloads);
        return result;
    }
}
