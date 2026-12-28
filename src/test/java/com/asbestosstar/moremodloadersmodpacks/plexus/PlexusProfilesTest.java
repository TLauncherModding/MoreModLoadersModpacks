package com.asbestosstar.moremodloadersmodpacks.plexus;

import java.io.IOException;
import java.nio.file.Files;
import java.util.Comparator;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;

public final class PlexusProfilesTest {
    public static void main(String[] args) throws IOException {
        var root = Files.createTempDirectory("plexus-profile-test");
        try {
            acceptsPublishedCoordinate(root.resolve("bundle.jar"));
            reject(() -> PlexusProfiles.instanceProfile(root, "test", "../1.21"), "Invalid Minecraft version");
            reject(() -> PlexusProfiles.ensureSharedProfile(root, "1.21-pre1"), "Invalid Minecraft version");
            var directory = Files.createDirectories(root.resolve("versions/Plexus-1.21.11"));
            var profile = directory.resolve("Plexus-1.21.11.json");
            String unmanaged = "{\"id\":\"Plexus-1.21.11\",\"inheritsFrom\":\"1.21.11\"}";
            Files.writeString(profile, unmanaged);
            reject(() -> PlexusProfiles.ensureSharedProfile(root, "1.21.11"), "unmanaged Plexus profile");
            if (!unmanaged.equals(Files.readString(profile))) throw new AssertionError("Unmanaged profile changed");
            Files.delete(profile);
            var jar = directory.resolve("Plexus-1.21.11.jar");
            Files.writeString(jar, "existing jar");
            reject(() -> PlexusProfiles.ensureSharedProfile(root, "1.21.11"), "unmanaged Plexus JAR");
            if (!"existing jar".equals(Files.readString(jar))) throw new AssertionError("Unmanaged JAR changed");
        } finally {
            try (var paths = Files.walk(root)) {
                for (var path : paths.sorted(Comparator.reverseOrder()).toList()) Files.delete(path);
            }
        }
    }

    private static void acceptsPublishedCoordinate(Path archive) throws IOException {
        String version = "0.17.4+mixin.0.8.7";
        String name = "net.fabricmc:sponge-mixin:" + version;
        String path = "net/fabricmc/sponge-mixin/" + version + "/sponge-mixin-" + version + ".jar";
        String index = """
                {"plexusVersion":"3.0.0", "minecraftVersions":["1.21.11","26.1"], "mainClass":"example.Main",
                 "libraries":[{"name":"%s","path":"%s","sha1":"%s","size":1}], "agent":{"library":"%s"}}
                """.formatted(name, path, "a".repeat(40), name);
        try (var zip = new ZipOutputStream(Files.newOutputStream(archive))) {
            zip.putNextEntry(new ZipEntry("META-INF/plexusmodloader/installer.json"));
            zip.write(index.getBytes(StandardCharsets.UTF_8));
            zip.closeEntry();
            zip.putNextEntry(new ZipEntry("META-INF/plexusmodloader/libraries/" + path));
            zip.write(1);
            zip.closeEntry();
        }
        var release = PlexusReleases.read(archive, "3.0.0");
        if (!release.games().equals(List.of("1.21.11", "26.1")) || !release.agent().name().equals(name)) {
            throw new AssertionError("Published coordinate or compatibility was not preserved");
        }
    }

    private static void reject(IoAction action, String expected) throws IOException {
        try {
            action.run();
        } catch (IOException e) {
            if (e.getMessage().contains(expected)) return;
            throw e;
        }
        throw new AssertionError("Expected IOException containing: " + expected);
    }

    private interface IoAction {
        void run() throws IOException;
    }
}
