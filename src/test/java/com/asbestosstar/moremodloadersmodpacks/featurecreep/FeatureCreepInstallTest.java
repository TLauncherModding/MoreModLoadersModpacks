package com.asbestosstar.moremodloadersmodpacks.featurecreep;

import com.google.gson.JsonParser;
import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;
import java.util.jar.Manifest;

final class FeatureCreepInstallTest {
    static void run() throws Exception {
        String game = "26.4.1", version = "12.4", id = "FeatureCreep-26.4.1";
        String github = "https://github.com/FeatureCreepEAP/";
        String bundleUrl = github + "FeatureCreep/releases/download/v12.4/featurecreep-12.4-26.4.1MC.fc12-vanilla-installer.jar";
        var firstParty = Map.of(
                "featurecreepmc-26.4.1", bundleUrl,
                "featurecreep-bootstrap", github + "FeatureCreep/releases/download/v12.4/featurecreep-bootstrap-12.4.jar",
                "featurecreep-loader", github + "featurecreep-loader/releases/download/v12.4/featurecreep-loader-12.4.jar",
                "featurecreep-api", github + "featurecreep-api/releases/download/v12.4/featurecreep-api-12.4.jar");
        var asset = new FeatureCreepVersions.Asset<>(game, version,
                new FeatureCreepReleases.Installer(URI.create(bundleUrl), null));
        byte[] bundle = fixtureJar(game), dependency = fixtureJar(null);
        var fetched = new HashSet<String>();
        Path root = Files.createTempDirectory("featurecreep-install-test-");
        try {
            var profile = FeatureCreepInstall.ensure(root, id, game, () -> List.of(asset),
                    (stage, profileId, minecraft, selected) -> FeatureCreepRuntime.prepare(stage, profileId, minecraft,
                            selected, (uri, target) -> {
                                fetched.add(uri.toString());
                                Files.write(target, uri.toString().equals(bundleUrl) ? bundle : dependency);
                            }));
            Path versionDir = root.resolve("versions").resolve(id);
            check(Arrays.equals(bundle, Files.readAllBytes(versionDir.resolve(id + ".jar"))), "published profile JAR");
            check(Arrays.equals(bundle, Files.readAllBytes(root.resolve(
                    "libraries/com/asbestosstar/featurecreepmc-26.4.1/12.4/featurecreepmc-26.4.1-12.4.jar"))),
                    "published bundle at exact library path");
            check(profile.equals(JsonParser.parseString(Files.readString(versionDir.resolve(id + ".json")))),
                    "published profile metadata");
            check(game.equals(FeatureCreepInstall.installedGame(root, id)), "published installation marker");
            var seen = new HashSet<String>();
            for (var entry : profile.getAsJsonArray("libraries")) {
                var library = entry.getAsJsonObject();
                var artifact = library.getAsJsonObject("downloads").getAsJsonObject("artifact");
                String coordinate = library.get("name").getAsString();
                String[] parts = coordinate.split(":");
                String path = artifact.get("path").getAsString();
                check(Files.isRegularFile(root.resolve("libraries").resolve(path)), "published " + coordinate);
                String expected = switch (parts[0]) {
                    case "com.asbestosstar" -> {
                        seen.add(parts[1]);
                        yield firstParty.get(parts[1]);
                    }
                    case "net.fabricmc" -> "https://maven.fabricmc.net/" + path;
                    default -> "https://repo.maven.apache.org/maven2/" + path;
                };
                check(expected != null && expected.equals(artifact.get("url").getAsString())
                        && expected.equals(library.get("exact_url").getAsString()) && fetched.contains(expected),
                        "exact download URL for " + coordinate);
            }
            check(seen.equals(firstParty.keySet()), "all first-party artifacts are present");
            try (var paths = Files.list(root)) {
                check(paths.noneMatch(path -> path.getFileName().toString().startsWith(".featurecreep-")),
                        "staging directory cleaned up");
            }
        } finally {
            try (var paths = Files.walk(root)) {
                for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) Files.deleteIfExists(path);
            }
        }
    }

    private static byte[] fixtureJar(String game) throws Exception {
        var manifest = new Manifest();
        var attributes = manifest.getMainAttributes();
        attributes.putValue("Manifest-Version", "1.0");
        if (game != null) {
            attributes.putValue("FeatureCreep-Bundle", "minecraft");
            attributes.putValue("FeatureCreep-Target-Version", game);
        }
        var bytes = new ByteArrayOutputStream();
        try (var jar = new JarOutputStream(bytes, manifest)) {
            jar.putNextEntry(new JarEntry("fixture.txt"));
            jar.write(1);
            jar.closeEntry();
        }
        return bytes.toByteArray();
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
