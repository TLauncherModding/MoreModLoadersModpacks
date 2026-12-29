package com.asbestosstar.moremodloadersmodpacks.liteloader;

import static com.asbestosstar.moremodloadersmodpacks.liteloader.LiteLoaderProfiles.Loader.*;

import com.asbestosstar.moremodloadersmodpacks.ui.SharedVersionNames;
import com.google.gson.JsonObject;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

public final class LiteLoaderProfilesTest {
    public static void main(String[] args) throws Exception {
        var supported = List.of("1.12.2", "1.12.1", "1.12", "1.11.2", "1.11", "1.10.2", "1.10", "1.9.4",
                "1.9", "1.8.9", "1.8", "1.7.10", "1.7.2", "1.6.4", "1.6.2", "1.5.2", "1.4.7", "1.3.2");
        var catalog = new ArrayList<>(supported);
        catalog.addAll(List.of("1.8.8", "1.13", "1.5", "1.12.2"));
        check(LiteLoaderProfiles.catalog(LITE, catalog).equals(supported), "standalone exact catalog and order");
        check(LiteLoaderProfiles.catalog(FORGE_LITE, catalog).equals(supported.subList(0, 15)), "Forge exact catalog and order");
        for (var loader : LiteLoaderProfiles.Loader.values()) for (String game : LiteLoaderProfiles.catalog(loader, catalog)) {
            String id = LiteLoaderProfiles.sharedId(loader, game);
            check(LiteLoaderProfiles.sharedLoader(id) == loader, "stable profile ID");
            check(SharedVersionNames.identify(id).label().equals(loader.label + " " + game), "friendly grouped name");
            var profile = LiteLoaderProfiles.profile("test instance", loader, game);
            check(profile.get("id").getAsString().equals("test instance"), "isolated instance ID");
            check(profile.get("inheritsFrom").getAsString().equals(game) && profile.get("jar").getAsString().equals(game), "exact vanilla inheritance");
            if (game.equals("1.3.2") || game.equals("1.4.7")) {
                check(profile.get("legacyJarLoader").getAsString().equals(LITE.id), "historical overlay");
                continue;
            }
            String argsLine = profile.get("minecraftArguments").getAsString();
            String lite = "com.mumfrey.liteloader.launch.LiteLoaderTweaker";
            check(argsLine.indexOf(lite) >= 0 && argsLine.indexOf(lite) == argsLine.lastIndexOf(lite), "one LiteLoader tweaker");
            int wrapper = 0, asm = 0, forge = 0;
            for (var element : profile.getAsJsonArray("libraries")) {
                var library = element.getAsJsonObject();
                String name = library.get("name").getAsString();
                check(!name.startsWith("com.mumfrey:liteloader:"), "no Maven LiteLoader dependency");
                if (name.startsWith("net.minecraft:launchwrapper:")) wrapper++;
                if (name.startsWith("org.ow2.asm:")) asm++;
                if (name.startsWith("net.minecraftforge:forge:")) {
                    forge++;
                    check(name.startsWith("net.minecraftforge:forge:" + game + "-") && name.endsWith(":universal"), "exact Forge universal");
                    check(library.getAsJsonObject("downloads").getAsJsonObject("artifact").get("url").getAsString().startsWith("https://maven.minecraftforge.net/"), "Forge repository");
                }
            }
            check(wrapper == 1 && asm <= 1, "no duplicate wrapper or ASM");
            int fml = argsLine.indexOf("FMLTweaker");
            if (loader == FORGE_LITE) check(forge == 1 && fml >= 0 && fml < argsLine.indexOf(lite), "Forge loads before LiteLoader");
            else check(forge == 0 && fml < 0, "standalone does not use Forge");
        }
        check(LiteLoaderProfiles.build(FORGE_LITE, "1.12.2").equals("Forge 14.23.5.2859 + LiteLoader 1.12.2 b4"), "pinned 1.12.2 build label");
        Path root = Files.createTempDirectory("liteloader-test-");
        try {
            runCacheTest(root);
            for (var loader : List.of(LITE, FORGE_LITE)) {
                String id = LiteLoaderProfiles.sharedId(loader, "1.12.2");
                var directory = root.resolve("versions").resolve(id);
                var target = directory.resolve(id + ".json");
                var client = directory.resolve(id + ".jar");
                // The classpath test can leave a profile-named client in this root.
                Files.deleteIfExists(client);
                LiteLoaderProfiles.ensureSharedProfile(root, loader, "1.12.2");
                Files.writeString(client, "launcher client copy");
                LiteLoaderProfiles.ensureSharedProfile(root, loader, "1.12.2");
                check(Files.readString(client).equals("launcher client copy"), "launcher client copy preserved");
                Files.writeString(target, "{}");
                expectIo(() -> LiteLoaderProfiles.ensureSharedProfile(root, loader, "1.12.2"));
                check(Files.readString(target).equals("{}"), "unmanaged metadata preserved");
                Files.delete(target);
                expectIo(() -> LiteLoaderProfiles.ensureSharedProfile(root, loader, "1.12.2"));
                check(!Files.exists(target) && Files.readString(client).equals("launcher client copy"), "orphan client not adopted");
            }
        } finally {
            try (var paths = Files.walk(root)) {
                for (var path : paths.sorted(java.util.Comparator.reverseOrder()).toList()) Files.deleteIfExists(path);
            }
        }
    }

    private static void runCacheTest(Path root) throws Exception {
        byte[] runtime = {1, 2, 3};
        var buffer = new ByteArrayOutputStream();
        try (var zip = new ZipOutputStream(buffer)) {
            zip.putNextEntry(new ZipEntry("embedded.jar"));
            zip.write(runtime);
            zip.closeEntry();
        }
        byte[] archive = buffer.toByteArray();
        var pin = LiteLoaderProfiles.pin("1.12.2").deepCopy();
        pin.addProperty("archiveSha256", digest(archive, "SHA-256"));
        pin.addProperty("entry", "embedded.jar");
        JsonObject artifact = pin.getAsJsonObject("runtime").getAsJsonObject("downloads").getAsJsonObject("artifact");
        artifact.addProperty("sha1", digest(runtime, "SHA-1"));
        artifact.addProperty("size", runtime.length);
        expectIo(() -> LiteLoaderRuntime.ensure(root, pin, ignored -> new ByteArrayInputStream(runtime)));
        Path stored = LiteLoaderRuntime.ensure(root, pin, ignored -> new ByteArrayInputStream(archive));
        check(java.util.Arrays.equals(Files.readAllBytes(stored), runtime), "verified extraction");
        check(stored.equals(LiteLoaderRuntime.ensure(root, pin, ignored -> { throw new AssertionError("cache miss"); })), "offline cache reuse");
        Files.write(stored, new byte[]{3, 2, 1});
        expectIo(() -> LiteLoaderRuntime.ensure(root, pin, ignored -> new ByteArrayInputStream(runtime)));
        LiteLoaderRuntime.ensure(root, pin, ignored -> new ByteArrayInputStream(archive));
        check(java.util.Arrays.equals(Files.readAllBytes(stored), runtime), "corrupt cache replaced");
        runClasspathTest(root, stored);
        var missing = pin.deepCopy();
        missing.addProperty("entry", "missing.jar");
        Files.delete(stored);
        expectIo(() -> LiteLoaderRuntime.ensure(root, missing, ignored -> new ByteArrayInputStream(archive)));
    }

    private static void runClasspathTest(Path root, Path runtime) throws IOException {
        String game = "1.12.2";
        var library = root.resolve("forge.jar").toFile();
        for (String profile : List.of("forgeliteloader-1.12.2", "My LiteLoader Pack")) {
            for (String clientId : List.of(game, profile)) {
                Path client = root.resolve("versions").resolve(clientId).resolve(clientId + ".jar");
                Files.createDirectories(client.getParent());
                Files.writeString(client, "client");
                var original = List.of(library, client.toFile());
                check(LiteLoaderLaunch.withRuntime(profile, game, original, () -> runtime)
                                .equals(List.of(library, runtime.toFile(), client.toFile())),
                        "runtime before the existing client: " + clientId);
                check(Files.readString(client).equals("client"), "existing client is untouched");
            }
        }
        LiteLoaderLaunch.RuntimeJar unexpected = () -> { throw new AssertionError("resolved runtime without a client"); };
        expectIo(() -> LiteLoaderLaunch.withRuntime("missing", game,
                List.of(root.resolve("missing.jar").toFile()), unexpected));
        expectIo(() -> LiteLoaderLaunch.withRuntime("missing", game, List.of(), unexpected));
        var wrong = Files.writeString(root.resolve("1.12.1.jar"), "wrong client").toFile();
        expectIo(() -> LiteLoaderLaunch.withRuntime("missing", game, List.of(wrong), unexpected));
    }

    private static String digest(byte[] data, String algorithm) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance(algorithm).digest(data));
    }

    @FunctionalInterface
    private interface Operation { void run() throws IOException; }

    private static void expectIo(Operation operation) throws IOException {
        try { operation.run(); } catch (IOException expected) { return; }
        throw new AssertionError("Expected IOException");
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
