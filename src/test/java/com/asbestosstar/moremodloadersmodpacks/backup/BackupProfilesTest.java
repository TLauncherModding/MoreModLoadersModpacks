package com.asbestosstar.moremodloadersmodpacks.backup;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;

public final class BackupProfilesTest {
    public static void main(String[] args) throws Exception {
        Path root = Files.createTempDirectory("modpack-backup-test");
        try {
            Path versions = root.resolve("versions");
            Path instance = Files.createDirectories(versions.resolve("restored"));
            Path metadata = instance.resolve("restored.json");
            Path config = Files.writeString(instance.resolve("options.txt"), "saved settings");
            for (String loader : List.of("quilt", "neoforge", "rift", "m3l", "nilloader", "wloader",
                    "liteloader", "forgeliteloader", "modloader", "legacyforge", "third-party")) {
                String original = profile("restored", loader);
                Files.writeString(metadata, original);
                if (!original.equals(BackupProfiles.restore(versions, metadata, original))
                        || !original.equals(Files.readString(metadata))) {
                    throw new AssertionError("Backup profile was changed: " + loader);
                }
            }
            reject(() -> BackupProfiles.profileId(versions, instance.resolve("wrong.json")));
            reject(() -> BackupProfiles.profileId(versions, instance.resolve("../restored/restored.json")));
            Path linked = Files.createSymbolicLink(instance.resolve("linked.json"), metadata);
            Path other = Files.createDirectories(versions.resolve("other"));
            Files.move(linked, other.resolve("other.json"));
            reject(() -> BackupProfiles.profileId(versions, other.resolve("other.json")));
            String mismatched = profile("different", "featurecreep");
            Files.writeString(metadata, mismatched);
            reject(() -> BackupProfiles.restore(versions, metadata, mismatched));
            if (!mismatched.equals(Files.readString(metadata)) || !"saved settings".equals(Files.readString(config))) {
                throw new AssertionError("Rejected backup changed existing instance files");
            }
        } finally {
            try (var paths = Files.walk(root)) {
                for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) Files.delete(path);
            }
        }
    }

    private static String profile(String id, String loader) {
        return """
                {
                  "id": "%s", "inheritsFrom": "1.12.2", "libraries": [],
                  "modpack": {"version": {"minecraftVersionTypes": [{"name": "%s"}],
                    "gameVersionDTO": {"name": "1.12.2"}, "minecraftVersionName": {"name": "saved-build"}}}
                }
                """.formatted(id, loader);
    }

    private static void reject(Checked action) throws Exception {
        try {
            action.run();
        } catch (IOException expected) {
            return;
        }
        throw new AssertionError("Invalid backup was accepted");
    }

    @FunctionalInterface
    private interface Checked { void run() throws Exception; }
}
