package com.asbestosstar.moremodloadersmodpacks.plexus;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.zip.ZipFile;

/** The official release API selects the stable bundle; only its embedded index defines compatibility. */
final class PlexusReleases {
    private static final String PROJECT = "https://github.com/rigelx2b/Plexus-Mod-Loader/releases/download/v";
    private static final URI LATEST = URI.create("https://api.github.com/repos/rigelx2b/Plexus-Mod-Loader/releases/latest");
    private static final String INDEX = "META-INF/plexusmodloader/installer.json";
    private static final String LIBRARIES = "META-INF/plexusmodloader/libraries/";
    private static final Asset BASELINE = new Asset("3.0.0", "dc864205f22e352f422919597a9ab2f38a2d4454300519f0b3b9655862cb9b2c");
    private static long expires;
    private static Release cached;

    record Asset(String version, String sha256) {
        String filename() { return "PlexusModLoader-" + version + ".jar"; }
        URI uri() { return URI.create(PROJECT + version + "/" + filename()); }
    }
    record Library(String name, String path, String sha1, long size) {}
    record Release(String version, List<String> games, String main, List<Library> libraries, Library agent, Path bundle) {}

    static synchronized Release latest(Path root) throws IOException {
        Path cache = root.toAbsolutePath().normalize().resolve("libraries/dev/plexusmodloader/.installers");
        long now = System.nanoTime();
        if (cached != null && cached.bundle().getParent().equals(cache) && now - expires < 0 && Files.isRegularFile(cached.bundle())) {
            return cached;
        }
        Files.createDirectories(cache);
        Path metadata = cache.resolve("last-verified-release.json");
        Path partial = Files.createTempFile(cache, "release-", ".json");
        try {
            Release result;
            boolean online = false;
            try {
                PlexusFiles.download(LATEST, partial);
                result = load(cache, asset(VerifiedDownloads.parse(partial)), true);
                PlexusFiles.move(partial, metadata);
                online = true;
            } catch (IOException | RuntimeException unavailable) {
                try {
                    result = load(cache, asset(VerifiedDownloads.parse(metadata)), false);
                } catch (IOException | RuntimeException noCache) {
                    try { result = load(cache, BASELINE, true); }
                    catch (IOException fallback) { fallback.addSuppressed(unavailable); throw fallback; }
                }
            }
            cached = result;
            expires = now + java.util.concurrent.TimeUnit.MINUTES.toNanos(online ? 15 : 1);
            return result;
        } finally { Files.deleteIfExists(partial); }
    }

    static synchronized Release exact(Path root, String version) throws IOException {
        if (!version.matches("[0-9]+[.][0-9]+[.][0-9]+")) throw new IOException("Invalid saved Plexus build");
        Path cache = root.resolve("libraries/dev/plexusmodloader/.installers");
        Files.createDirectories(cache);
        if (BASELINE.version().equals(version)) return load(cache, BASELINE, true);
        Path metadata = cache.resolve("release-v" + version + ".json");
        for (Path candidate : List.of(metadata, cache.resolve("last-verified-release.json"))) {
            try {
                var saved = asset(VerifiedDownloads.parse(candidate));
                if (version.equals(saved.version())) return load(cache, saved, false);
            } catch (IOException | RuntimeException ignored) { /* Try the exact upstream tag. */ }
        }
        Path partial = Files.createTempFile(cache, "release-", ".json");
        try {
            PlexusFiles.download(LATEST.resolve("tags/v" + version), partial);
            var saved = asset(VerifiedDownloads.parse(partial));
            if (!version.equals(saved.version())) throw new IOException("Plexus backup release tag mismatch");
            var result = load(cache, saved, true);
            PlexusFiles.move(partial, metadata);
            return result;
        } catch (RuntimeException e) {
            throw new IOException("Invalid metadata for saved Plexus build " + version, e);
        } finally { Files.deleteIfExists(partial); }
    }

    static Asset asset(JsonObject release) throws IOException {
        String tag = release.get("tag_name").getAsString();
        if (!tag.matches("v[0-9]+\\.[0-9]+\\.[0-9]+") || release.get("prerelease").getAsBoolean()
                || release.get("draft").getAsBoolean()) throw new IOException("Not a stable Plexus release: " + tag);
        String version = tag.substring(1);
        for (var entry : release.getAsJsonArray("assets")) {
            var json = entry.getAsJsonObject();
            if (!("PlexusModLoader-" + version + ".jar").equals(json.get("name").getAsString())) continue;
            String digest = json.get("digest").getAsString();
            if (digest.matches("sha256:[0-9a-f]{64}")) return new Asset(version, digest.substring(7));
        }
        throw new IOException("No checksummed installer on Plexus " + version);
    }

    private static Release load(Path cache, Asset asset, boolean allowDownload) throws IOException {
        Path jar = cache.resolve(asset.filename());
        if (Files.isRegularFile(jar) && asset.sha256().equals(VerifiedDownloads.digest(jar, "SHA-256"))) {
            return read(jar, asset.version());
        }
        if (!allowDownload) throw new IOException("No verified Plexus installer in cache");
        Path partial = Files.createTempFile(cache, "installer-", ".jar");
        try {
            PlexusFiles.download(asset.uri(), partial);
            if (!asset.sha256().equals(VerifiedDownloads.digest(partial, "SHA-256"))) {
                throw new IOException("Plexus installer checksum mismatch");
            }
            var release = read(partial, asset.version());
            PlexusFiles.move(partial, jar);
            return new Release(release.version(), release.games(), release.main(), release.libraries(), release.agent(), jar);
        } finally { Files.deleteIfExists(partial); }
    }

    static Release read(Path jar, String version) throws IOException {
        try (var zip = new ZipFile(jar.toFile())) {
            var index = zip.getEntry(INDEX);
            if (index == null || index.getSize() < 0 || index.getSize() > 512 * 1024) throw new IOException("Invalid Plexus index");
            JsonObject json;
            try (var reader = new InputStreamReader(zip.getInputStream(index), StandardCharsets.UTF_8)) {
                json = JsonParser.parseReader(reader).getAsJsonObject();
            }
            if (!version.equals(json.get("plexusVersion").getAsString())) throw new IOException("Plexus release/index version mismatch");
            var games = new ArrayList<String>();
            for (var item : json.getAsJsonArray("minecraftVersions")) {
                String game = item.getAsString();
                if (!PlexusProfiles.validGame(game)) throw new IOException("Invalid Minecraft version in Plexus index");
                if (!games.contains(game)) games.add(game);
            }
            String main = json.get("mainClass").getAsString();
            if (games.isEmpty() || !main.matches("[a-zA-Z0-9_.$]+")) throw new IOException("Invalid Plexus launch metadata");
            var libraries = new ArrayList<Library>();
            var paths = new HashSet<String>();
            for (var item : json.getAsJsonArray("libraries")) {
                var library = item.getAsJsonObject();
                String name = library.get("name").getAsString();
                String path = library.get("path").getAsString();
                String sha1 = library.get("sha1").getAsString().toLowerCase(java.util.Locale.ROOT);
                long size = library.get("size").getAsLong();
                if (!name.matches("[\\w-]+(?:\\.[\\w-]+)*:[\\w.-]+:[\\w.+-]+") || !sha1.matches("[0-9a-f]{40}")
                        || size <= 0 || size > 128L * 1024 * 1024) throw new IOException("Invalid Plexus library metadata: " + name);
                var parts = name.split(":");
                String expected = parts[0].replace('.', '/') + "/" + parts[1] + "/" + parts[2] + "/" + parts[1] + "-" + parts[2] + ".jar";
                var entry = zip.getEntry(LIBRARIES + path);
                if (!expected.equals(path) || java.util.Arrays.stream(path.split("/")).anyMatch(p -> p.equals("..") || p.equals("."))
                        || !paths.add(path) || entry == null || entry.getSize() != size) throw new IOException("Invalid Plexus library: " + name);
                libraries.add(new Library(name, path, sha1, size));
            }
            String agentName = json.getAsJsonObject("agent").get("library").getAsString();
            var agent = libraries.stream().filter(l -> l.name().equals(agentName)).findFirst()
                    .orElseThrow(() -> new IOException("Missing Plexus agent library"));
            return new Release(version, List.copyOf(games), main, List.copyOf(libraries), agent, jar);
        } catch (RuntimeException e) { throw new IOException("Invalid Plexus installer index", e); }
    }

    static void extract(Release release, Path libraryRoot) throws IOException {
        extract(release, libraryRoot, false);
    }

    static void extract(Release release, Path libraryRoot, boolean restoring) throws IOException {
        if (restoring) for (var library : release.libraries()) {
            Path target = libraryRoot.resolve(library.path());
            if (Files.exists(target, java.nio.file.LinkOption.NOFOLLOW_LINKS)
                    && (Files.isSymbolicLink(target) || !matches(library, target))) {
                throw new IOException("Conflicting Plexus library: " + target);
            }
        }
        try (var zip = new ZipFile(release.bundle().toFile())) {
            for (var library : release.libraries()) {
                Path target = libraryRoot.resolve(library.path());
                if (matches(library, target)) continue;
                Files.createDirectories(target.getParent());
                Path partial = Files.createTempFile(target.getParent(), "plexus-", ".partial");
                try {
                    var entry = zip.getEntry(LIBRARIES + library.path());
                    if (entry == null) throw new IOException("Missing Plexus library " + library.name());
                    try (var in = zip.getInputStream(entry)) {
                        try (var out = Files.newOutputStream(partial)) {
                            long remaining = library.size();
                            byte[] buffer = new byte[65536];
                            while (remaining > 0) {
                                int count = in.read(buffer, 0, (int) Math.min(buffer.length, remaining));
                                if (count < 0) break;
                                out.write(buffer, 0, count);
                                remaining -= count;
                            }
                            if (remaining != 0 || in.read() != -1) throw new IOException("Incorrect Plexus library size");
                        }
                    }
                    if (!matches(library, partial)) throw new IOException("Plexus library checksum mismatch: " + library.name());
                    PlexusFiles.move(partial, target);
                } finally { Files.deleteIfExists(partial); }
            }
        }
    }

    private static boolean matches(Library library, Path file) throws IOException {
        return Files.isRegularFile(file) && Files.size(file) == library.size() && library.sha1().equals(VerifiedDownloads.sha1(file));
    }
}
