package com.asbestosstar.moremodloadersmodpacks.osirus;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Collection;
import java.util.HexFormat;
import java.util.List;
import java.util.zip.ZipInputStream;

public final class OsirusProfiles {
    public static final String UNOBFUSCATED = "1.21.11_unobfuscated";
    public static final String LOADER_ID = "osirus";
    public static final String PREFIX = "Osirus-";
    public static final long DTO_ID = -2111261L;
    private static final String MODERN = "26.1";
    private static final String MOJANG = "https://piston-data.mojang.com/v1/objects/82332dfb17146de34cb7a36d2b910e3b2009191a/1_21_11_unobfuscated.zip";
    private static final String DESCRIPTOR = "1_21_11_unobfuscated/1_21_11_unobfuscated/1_21_11_unobfuscated.json";
    private static final String RELEASES = "https://github.com/Partakithware/OsirusModLoader/releases/download/";
    private static final String CLASSGRAPH = "io/github/classgraph/classgraph/4.8.180/classgraph-4.8.180.jar";

    private record Release(String tag, String build, String archiveHash, String runtimeHash, String sha1, int size) {
        String filename() { return "osirus-installer-" + build + ".jar"; }
        String path() { return "com/osirus/osirus-loader/" + build + "/osirus-loader-" + build + ".jar"; }
    }

    private static final Release OLD = new Release("1.21.11-pre5", "1.0.0",
            "36610d13daf70da82c35cb1c66764051872ea35bc31a4cbfcf72638823986782",
            "2f9732575e9c9d835c7018af7370712f323adb4939095695fccfa7a8781a70ba",
            "15388d197f2e0337027d47602911db686e7f8e68", 5340);
    private static final Release NEW = new Release(MODERN, "1.0.1",
            "fd79f8654e362adb06f2d193a83cdb02ecaedc7611f9f73502f3389cdd8fd0e2",
            "264312f7b28ed02abc07e7eb3f6690668077ec4c111050724a8c9d6d6f0bf2e1",
            "1a8ccbb99655c2c970c96c97b7d1e366f68d7a4a", 5341);

    private OsirusProfiles() {}

    public static boolean supports(String game) { return UNOBFUSCATED.equals(game) || MODERN.equals(game); }
    public static List<String> catalog(Collection<String> vanilla) {
        return vanilla.contains(MODERN) ? List.of(UNOBFUSCATED, MODERN) : List.of(UNOBFUSCATED);
    }
    public static String build(String game) { return release(game).build(); }
    private static Release release(String game) {
        if (UNOBFUSCATED.equals(game)) return OLD;
        if (MODERN.equals(game)) return NEW;
        throw new IllegalArgumentException("Unsupported Minecraft version for Osirus: " + game);
    }

    public static synchronized void ensureSharedProfile(Path root, String game, boolean osirus) throws IOException {
        if (!osirus && !UNOBFUSCATED.equals(game)) throw new IllegalArgumentException("Not an alternate vanilla version: " + game);
        String id = osirus ? PREFIX + game : game;
        Path target = root.resolve("versions").resolve(id).resolve(id + ".json");
        JsonObject profile = osirus ? instanceProfile(root, game, id) : profile(game, id, vanilla(root), false);
        if (Files.exists(target)) {
            JsonObject installed = parse(Files.readAllBytes(target));
            if (installed.equals(profile)) return;
            if (UNOBFUSCATED.equals(game)) normalizeUnobfuscatedDates(installed);
            if (!installed.equals(profile)) throw new IOException("Refusing to replace a different profile at " + target);
        }
        store(target, profile.toString().getBytes(StandardCharsets.UTF_8));
    }

    public static synchronized JsonObject instanceProfile(Path root, String game, String id) throws IOException {
        stageRuntime(root, game);
        return profile(game, id, UNOBFUSCATED.equals(game) ? vanilla(root) : null, true);
    }

    static JsonObject profile(String game, String id, JsonObject vanilla, boolean osirus) {
        JsonObject json = vanilla == null ? new JsonObject() : vanilla.deepCopy();
        json.addProperty("id", id);
        json.addProperty("type", osirus ? "modified" : "release");
        if (UNOBFUSCATED.equals(game)) normalizeUnobfuscatedDates(json);
        if (!osirus) return json;
        Release release = release(game);
        if (vanilla == null) {
            json.addProperty("inheritsFrom", game);
            json.addProperty("jar", game);
        }
        json.addProperty("mainClass", "com.osirus.loader.Bootstrapper");
        var libraries = new com.google.gson.JsonArray();
        libraries.add(library("com.osirus:osirus-loader:" + release.build(), release.path(), "", release.sha1(), release.size()));
        libraries.add(library("io.github.classgraph:classgraph:4.8.180", CLASSGRAPH, "https://repo.maven.apache.org/maven2/" + CLASSGRAPH,
                "aaa09049cd621dfb742e844722c822a69d7f44bb", 589509));
        if (vanilla != null) libraries.addAll(json.getAsJsonArray("libraries"));
        json.add("libraries", libraries);
        return json;
    }

    private static void normalizeUnobfuscatedDates(JsonObject json) {
        // Some published descriptors lack one or both dates. TLauncher needs releaseTime to classify the entry.
        var release = json.get("releaseTime");
        var updated = json.get("time");
        if (release == null || release.isJsonNull()) {
            release = updated == null || updated.isJsonNull()
                    ? new com.google.gson.JsonPrimitive("2025-12-09T00:00:00Z") : updated;
            json.add("releaseTime", release);
        }
        if (updated == null || updated.isJsonNull()) json.add("time", release);
    }

    public static synchronized void stageRuntime(Path root, String game) throws IOException {
        Release release = release(game);
        Path target = root.resolve("libraries").resolve(release.path());
        if (verified(target, release.runtimeHash(), release.size()) != null) return;
        byte[] archive = download(RELEASES + release.tag() + "/" + release.filename(), 64 * 1024, release.archiveHash());
        byte[] runtime = entry(entry(archive, "osirus-files.zip", 64 * 1024), "libraries/" + release.path(), release.size());
        if (runtime.length != release.size() || !matches(runtime, release.runtimeHash())) throw new IOException("Unexpected Osirus runtime digest");
        store(target, runtime);
    }

    private static JsonObject vanilla(Path root) throws IOException {
        Path cache = root.resolve("libraries/.more-mod-loaders/1.21.11_unobfuscated.json");
        String hash = "da7c4271d8f2454b478238bc279e5fd6e9a0ef7a5cd489da4f65c2f6170a5568";
        byte[] bytes = verified(cache, hash, 41813);
        if (bytes == null) {
            byte[] archive = download(MOJANG, 2 * 1024 * 1024, "2ed97e2a7a3f3e719c6cd84ab26368a9bef4839d40f137adaf03b5c4f17be83d");
            bytes = entry(archive, DESCRIPTOR, 41813);
            if (!matches(bytes, hash)) throw new IOException("Unexpected Mojang version descriptor digest");
            store(cache, bytes);
        }
        return parse(bytes);
    }

    private static JsonObject library(String name, String path, String url, String sha1, int size) {
        JsonObject library = new JsonObject(), downloads = new JsonObject(), artifact = new JsonObject();
        library.addProperty("name", name);
        artifact.addProperty("url", url);
        artifact.addProperty("path", path);
        artifact.addProperty("sha1", sha1);
        artifact.addProperty("size", size);
        downloads.add("artifact", artifact);
        library.add("downloads", downloads);
        return library;
    }

    private static JsonObject parse(byte[] data) throws IOException {
        try { return JsonParser.parseString(new String(data, StandardCharsets.UTF_8)).getAsJsonObject(); }
        catch (RuntimeException e) { throw new IOException("Invalid version descriptor", e); }
    }

    private static byte[] verified(Path file, String hash, int size) throws IOException {
        if (!Files.isRegularFile(file) || Files.size(file) != size) return null;
        try (var in = Files.newInputStream(file)) {
            byte[] bytes = in.readNBytes(size + 1);
            return bytes.length == size && matches(bytes, hash) ? bytes : null;
        }
    }

    private static byte[] download(String url, int limit, String hash) throws IOException {
        var connection = URI.create(url).toURL().openConnection();
        connection.setConnectTimeout(15000);
        connection.setReadTimeout(30000);
        connection.setRequestProperty("User-Agent", "MoreModLoadersModpacks");
        try (var in = connection.getInputStream()) {
            byte[] bytes = in.readNBytes(limit + 1);
            if (bytes.length > limit || !matches(bytes, hash)) throw new IOException("Unexpected archive digest or size: " + url);
            return bytes;
        }
    }

    static byte[] entry(byte[] archive, String name, int limit) throws IOException {
        try (var zip = new ZipInputStream(new ByteArrayInputStream(archive))) {
            for (var entry = zip.getNextEntry(); entry != null; entry = zip.getNextEntry()) {
                if (!entry.isDirectory() && name.equals(entry.getName())) {
                    byte[] bytes = zip.readNBytes(limit + 1);
                    if (bytes.length > limit) throw new IOException("Oversized archive entry: " + name);
                    return bytes;
                }
            }
        }
        throw new IOException("Missing archive entry: " + name);
    }

    private static boolean matches(byte[] bytes, String hash) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes)).equals(hash); }
        catch (NoSuchAlgorithmException e) { throw new AssertionError(e); }
    }

    private static void store(Path path, byte[] bytes) throws IOException {
        Files.createDirectories(path.getParent());
        Path tmp = Files.createTempFile(path.getParent(), ".osirus-", ".tmp");
        try {
            Files.write(tmp, bytes);
            Files.move(tmp, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } finally { Files.deleteIfExists(tmp); }
    }
}
