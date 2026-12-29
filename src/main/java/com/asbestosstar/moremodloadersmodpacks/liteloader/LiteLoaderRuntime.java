package com.asbestosstar.moremodloadersmodpacks.liteloader;

import com.google.gson.JsonObject;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.zip.ZipFile;

final class LiteLoaderRuntime {
    private static final int MAX_ARCHIVE = 32 * 1024 * 1024;

    private LiteLoaderRuntime() {}

    @FunctionalInterface
    interface Source {
        InputStream open(String url) throws IOException;
    }

    static synchronized Path ensure(Path root, JsonObject pin) throws IOException {
        return ensure(root, pin, url -> {
            var connection = URI.create(url).toURL().openConnection();
            connection.setConnectTimeout(10_000);
            connection.setReadTimeout(15_000);
            connection.setRequestProperty("User-Agent", "MoreModLoadersModpacks/1.0");
            return connection.getInputStream();
        });
    }

    static Path ensure(Path root, JsonObject pin, Source source) throws IOException {
        var artifact = pin.getAsJsonObject("runtime").getAsJsonObject("downloads").getAsJsonObject("artifact");
        String sha1 = artifact.get("sha1").getAsString();
        int size = artifact.get("size").getAsInt();
        String url = pin.get("source").getAsString();
        if (size <= 0 || size > MAX_ARCHIVE) throw new IOException("Invalid LiteLoader runtime size");
        Path cache = root.resolve("libraries").resolve("moremodloaders-liteloader");
        Path target = cache.resolve(sha1 + ".jar");
        if (Files.isRegularFile(target, LinkOption.NOFOLLOW_LINKS) && Files.size(target) == size
                && sha1.equals(digest(Files.readAllBytes(target), "SHA-1"))) return target;
        Files.createDirectories(cache);
        // Read only the pinned archive and one expected member. Never execute the installer.
        byte[] archive;
        try (var in = source.open(url)) {
            archive = in.readNBytes(MAX_ARCHIVE + 1);
        }
        if (archive.length > MAX_ARCHIVE || !pin.get("archiveSha256").getAsString().equals(digest(archive, "SHA-256"))) {
            throw new IOException("LiteLoader archive checksum or size mismatch: " + url);
        }
        Path zip = Files.createTempFile(cache, ".installer-", ".zip");
        Path staged = Files.createTempFile(cache, ".liteloader-", ".tmp");
        try {
            Files.write(zip, archive);
            byte[] runtime;
            try (var contents = new ZipFile(zip.toFile())) {
                var member = contents.getEntry(pin.get("entry").getAsString());
                if (member == null || member.isDirectory() || member.getSize() != size) throw new IOException("Missing embedded LiteLoader runtime: " + url);
                try (var in = contents.getInputStream(member)) {
                    runtime = in.readNBytes(size + 1);
                }
            }
            if (runtime.length != size || !sha1.equals(digest(runtime, "SHA-1"))) throw new IOException("LiteLoader runtime checksum mismatch: " + url);
            Files.write(staged, runtime);
            Files.move(staged, target, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(staged);
            Files.deleteIfExists(zip);
        }
        return target;
    }

    private static String digest(byte[] bytes, String algorithm) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance(algorithm).digest(bytes));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
