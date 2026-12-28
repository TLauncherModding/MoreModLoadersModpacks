package com.asbestosstar.moremodloadersmodpacks.rift;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;

public final class RiftProfilesTest {
    public static void main(String[] args) throws IOException {
        check(RiftVersions.availableMinecraftVersions(List.of("1.13.2", "1.13.1", "1.13", "1.14"))
                .equals(List.of("1.13", "1.13.2")), "only supported releases, in stable order");
        check(RiftVersions.availableMinecraftVersions(List.of("1.13.1")).isEmpty(), "no patch fallback");
        check(RiftProfiles.pinnedVersion("1.13").equals("1.0.4-105"), "1.13 pin");
        check(RiftProfiles.pinnedVersion("1.13.2").equals("d4cd7b0"), "1.13.2 pin");
        for (String game : List.of("1.13", "1.13.2")) {
            var profile = RiftProfiles.profile("test-instance", game);
            check(profile.get("id").getAsString().equals("test-instance"), "instance ID");
            check(profile.get("inheritsFrom").getAsString().equals(game), "exact vanilla parent");
            check(profile.get("jar").getAsString().equals(game), "reuse vanilla client");
            check(profile.get("mainClass").getAsString().equals("net.minecraft.launchwrapper.Launch"), "launcher entry point");
            var arguments = profile.getAsJsonObject("arguments").getAsJsonArray("game");
            check(arguments.get(0).getAsString().equals("--tweakClass") && arguments.get(1).getAsString()
                    .equals("org.dimdev.riftloader.launch.RiftLoaderClientTweaker"), "Rift tweaker");
            int archived = 0;
            for (var library : profile.getAsJsonArray("libraries")) {
                var artifact = library.getAsJsonObject().getAsJsonObject("downloads").getAsJsonObject("artifact");
                check(artifact.get("size").getAsInt() > 0, "pinned artifact size");
                check(artifact.get("sha1").getAsString().matches("[a-f0-9]{40}"), "pinned artifact digest");
                if (artifact.get("url").getAsString().startsWith("https://archive.org/")) {
                    archived++;
                    check(artifact.get("url").getAsString().endsWith("/libraries%2F"
                            + artifact.get("path").getAsString().replace("/", "%2F")), "individual archive entry");
                }
            }
            check(archived == (game.equals("1.13") ? 1 : 2), "only unavailable artifacts use the archive");
        }
        Path root = Files.createTempDirectory("rift-profile-test");
        try {
            RiftProfiles.ensureSharedProfile(root, "1.13");
            RiftProfiles.ensureSharedProfile(root, "1.13");
            Path metadata = root.resolve("versions/Rift-1.13/Rift-1.13.json");
            check(Files.readString(metadata).equals(RiftProfiles.profile("Rift-1.13", "1.13").toString()), "shared profile");
            Files.writeString(metadata, "unmanaged");
            try {
                RiftProfiles.ensureSharedProfile(root, "1.13");
                throw new AssertionError("unmanaged profile was accepted");
            } catch (IOException expected) {
                check(Files.readString(metadata).equals("unmanaged"), "preserve unmanaged profile");
            }
        } finally {
            try (var paths = Files.walk(root)) {
                for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) Files.delete(path);
            }
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
