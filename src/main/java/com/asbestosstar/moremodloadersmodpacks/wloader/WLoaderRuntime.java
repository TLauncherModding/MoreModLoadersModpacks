package com.asbestosstar.moremodloadersmodpacks.wloader;

import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.jar.JarFile;

public final class WLoaderRuntime {
    static final String FILE = "w_loader-" + WLoaderProfiles.BUILD + ".jar";
    private static final String SHA256 = "d6f17de3bfb39ba265e509ac4e7cfdbfbea656a54a481797e58dfd511fce6a8f";
    private static final URI DOWNLOAD = URI.create("https://github.com/WoZhiZhan/W-Mod-Loader/releases/download/v" + WLoaderProfiles.BUILD + "/" + FILE);
    private static final int MAX_BYTES = 1024 * 1024;
    private static final String AGENT = "-javaagent:";

    private WLoaderRuntime() {}

    public static boolean hasExplicitAgent(List<String> arguments) {
        return arguments.stream().anyMatch(argument -> {
            if (!argument.startsWith(AGENT)) return false;
            String path = argument.substring(AGENT.length()).split("=", 2)[0].replace('\\', '/');
            String file = path.substring(path.lastIndexOf('/') + 1);
            return file.matches("w_loader(?:-[^/]+)?\\.jar");
        });
    }

    public static String agentArgument(Path agent) throws IOException {
        String path = agent.toAbsolutePath().normalize().toString();
        if (path.indexOf('=') >= 0) throw new IOException("W Mod Loader agent path cannot contain an equals sign");
        return AGENT + path;
    }

    public static synchronized Path ensureAgent(Path root) throws IOException {
        return install(root, SHA256, () -> {
            var connection = DOWNLOAD.toURL().openConnection();
            connection.setConnectTimeout(10_000);
            connection.setReadTimeout(20_000);
            try (var input = connection.getInputStream()) {
                byte[] bytes = input.readNBytes(MAX_BYTES + 1);
                if (bytes.length > MAX_BYTES) throw new IOException("W Mod Loader download is too large");
                return bytes;
            }
        });
    }

    @FunctionalInterface
    interface Fetcher { byte[] fetch() throws IOException; }

    static Path install(Path root, String hash, Fetcher fetcher) throws IOException {
        Path directory = root.resolve("libraries").resolve("wloader").resolve(WLoaderProfiles.BUILD);
        Path target = directory.resolve(FILE);
        if (Files.isRegularFile(target) && Files.size(target) <= MAX_BYTES && verified(target, hash)) return target;
        Files.createDirectories(directory);
        Path temporary = Files.createTempFile(directory, ".agent-", ".jar");
        try {
            byte[] bytes = fetcher.fetch();
            if (bytes.length > MAX_BYTES) throw new IOException("W Mod Loader download is too large");
            Files.write(temporary, bytes);
            if (!verified(temporary, hash)) throw new IOException("Invalid W Mod Loader Java agent or SHA-256 mismatch");
            Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            return target;
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    private static boolean verified(Path file, String hash) throws IOException {
        if (!sha256(Files.readAllBytes(file)).equals(hash)) return false;
        try (var jar = new JarFile(file.toFile())) {
            var manifest = jar.getManifest();
            if (manifest == null) return false;
            String premain = manifest.getMainAttributes().getValue("Premain-Class");
            return premain != null && jar.getJarEntry(premain.replace('.', '/') + ".class") != null;
        }
    }

    static String sha256(byte[] bytes) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
