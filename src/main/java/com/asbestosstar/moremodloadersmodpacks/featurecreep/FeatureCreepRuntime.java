package com.asbestosstar.moremodloadersmodpacks.featurecreep;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.jar.JarFile;

/** Builds a client profile using the published Minecraft bundle as data, never running its installer. */
final class FeatureCreepRuntime {
    private static final String RELEASES = "https://github.com/FeatureCreepEAP/";
    private static final String CENTRAL = "https://repo.maven.apache.org/maven2/";
    private static final String FABRIC = "https://maven.fabricmc.net/";
    private static final String FIRST_PARTY = "com.asbestosstar";
    private static final HttpClient HTTP = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NORMAL)
            .connectTimeout(Duration.ofSeconds(15)).build();

    private FeatureCreepRuntime() {}

    record Prepared(JsonObject profile, Path bundle, List<Path> libraries) {}

    @FunctionalInterface
    interface Download {
        void fetch(URI uri, Path target) throws IOException, InterruptedException;
    }

    private record Library(String group, String artifact, String version, String url) {
        String filename() { return artifact + "-" + version + ".jar"; }
        String path() { return group.replace('.', '/') + "/" + artifact + "/" + version + "/" + filename(); }
        String coordinate() { return group + ":" + artifact + ":" + version; }
    }

    static Prepared prepare(Path stage, String id, String game,
                            FeatureCreepVersions.Asset<FeatureCreepReleases.Installer> asset)
            throws IOException, InterruptedException {
        return prepare(stage, id, game, asset, FeatureCreepRuntime::download);
    }

    static Prepared prepare(Path stage, String id, String game,
                            FeatureCreepVersions.Asset<FeatureCreepReleases.Installer> asset, Download download)
            throws IOException, InterruptedException {
        var bundleLibrary = new Library(FIRST_PARTY, "featurecreepmc-" + asset.minecraftVersion(),
                asset.loaderVersion(), asset.value().url().toString());
        Path bundle = stage.resolve("libraries").resolve(bundleLibrary.path());
        Files.createDirectories(bundle.getParent());
        download.fetch(asset.value().url(), bundle);
        if (asset.value().sha256() != null && !asset.value().sha256().equalsIgnoreCase(hash(bundle, "SHA-256"))) {
            throw new IOException("FeatureCreep bundle checksum mismatch");
        }

        var files = new ArrayList<Path>();
        var libraries = new JsonArray();
        var bootstrap = firstParty("featurecreep-bootstrap", "FeatureCreep", asset.loaderVersion());
        try (var archive = new JarFile(bundle.toFile())) {
            var manifest = archive.getManifest();
            var attributes = manifest == null ? null : manifest.getMainAttributes();
            if (attributes == null || !"minecraft".equalsIgnoreCase(attributes.getValue("FeatureCreep-Bundle"))
                    || !asset.minecraftVersion().equals(attributes.getValue("FeatureCreep-Target-Version"))) {
                throw new IOException("Unexpected FeatureCreep Minecraft bundle: " + asset.value().url());
            }
            for (var library : dependencies(asset.loaderVersion(), bootstrap)) {
                Path target = stage.resolve("libraries").resolve(library.path());
                Files.createDirectories(target.getParent());
                var entry = archive.getJarEntry("META-INF/featurecreep/artifacts/" + library.filename());
                if (entry == null) entry = archive.getJarEntry("jars/" + library.filename());
                if (entry != null && !entry.isDirectory()) {
                    try (var input = archive.getInputStream(entry)) { Files.copy(input, target); }
                } else {
                    download.fetch(URI.create(library.url()), target);
                }
                try (var jar = new JarFile(target.toFile())) {
                    if (jar.size() == 0) throw new IOException("Empty FeatureCreep runtime JAR: " + library.coordinate());
                }
                files.add(target);
                libraries.add(libraryJson(library, target));
            }
        }
        files.add(bundle);
        libraries.add(libraryJson(bundleLibrary, bundle));

        var jvm = new JsonArray();
        jvm.add("-Dfeaturecreep.minecraft.host=vanilla");
        jvm.add("-Dfeaturecreep.launch.managed=true");
        jvm.add("-javaagent:${library_directory}/" + bootstrap.path());
        var arguments = new JsonObject();
        arguments.add("jvm", jvm);
        arguments.add("game", new JsonArray());
        var profile = new JsonObject();
        profile.addProperty("id", id);
        profile.addProperty("inheritsFrom", game);
        profile.addProperty("type", "modified");
        String now = Instant.now().toString();
        profile.addProperty("time", now);
        profile.addProperty("releaseTime", now);
        profile.addProperty("mainClass", FeatureCreepInstall.MAIN);
        profile.add("arguments", arguments);
        profile.add("libraries", libraries);
        return new Prepared(profile, bundle, List.copyOf(files));
    }

    private static List<Library> dependencies(String esr, Library bootstrap) {
        // Launcher version JSON does not resolve Maven transitive dependencies.
        var libraries = new ArrayList<>(List.of(
                firstParty("featurecreep-loader", "featurecreep-loader", esr),
                firstParty("featurecreep-api", "featurecreep-api", esr),
                bootstrap,
                maven("org.jboss.modules", "jboss-modules", "2.3.0", CENTRAL),
                maven("net.fabricmc", "sponge-mixin", "0.17.4+mixin.0.8.7", FABRIC),
                maven("io.github.llamalad7", "mixinextras-common", "0.5.5", CENTRAL)));
        for (String module : List.of("asm", "asm-analysis", "asm-commons", "asm-tree", "asm-util")) {
            libraries.add(maven("org.ow2.asm", module, "9.8", CENTRAL));
        }
        return libraries;
    }

    private static Library firstParty(String artifact, String repository, String version) {
        return new Library(FIRST_PARTY, artifact, version,
                RELEASES + repository + "/releases/download/v" + version + "/" + artifact + "-" + version + ".jar");
    }

    private static Library maven(String group, String artifact, String version, String repository) {
        var coordinate = new Library(group, artifact, version, null);
        return new Library(group, artifact, version, repository + coordinate.path());
    }

    private static JsonObject libraryJson(Library library, Path file) throws IOException {
        var artifact = new JsonObject();
        artifact.addProperty("path", library.path());
        artifact.addProperty("url", library.url());
        artifact.addProperty("sha1", hash(file, "SHA-1"));
        artifact.addProperty("size", Files.size(file));
        var downloads = new JsonObject();
        downloads.add("artifact", artifact);
        var result = new JsonObject();
        result.addProperty("name", library.coordinate());
        // TLauncher's downloader also needs the exact URL at the library level:
        // release asset names and paths need not match the Maven coordinate.
        result.addProperty("exact_url", library.url());
        result.add("downloads", downloads);
        return result;
    }

    private static String hash(Path file, String algorithm) throws IOException {
        try {
            var digest = MessageDigest.getInstance(algorithm);
            try (var input = new DigestInputStream(Files.newInputStream(file), digest)) {
                input.transferTo(java.io.OutputStream.nullOutputStream());
            }
            return HexFormat.of().formatHex(digest.digest());
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void download(URI uri, Path target) throws IOException, InterruptedException {
        var request = HttpRequest.newBuilder(uri).timeout(Duration.ofMinutes(3)).build();
        var response = HTTP.send(request, HttpResponse.BodyHandlers.ofInputStream());
        try (InputStream body = response.body()) {
            if (response.statusCode() != 200) {
                throw new IOException("FeatureCreep download: HTTP " + response.statusCode() + " for " + uri);
            }
            Files.copy(body, target);
        }
    }
}
