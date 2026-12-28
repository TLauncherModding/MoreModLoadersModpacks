package com.asbestosstar.moremodloadersmodpacks.legacyjar;

import java.io.IOException;
import java.net.URI;
import java.net.URLConnection;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.regex.Pattern;

/** Downloads pinned client overlays and combines them without running third-party code. */
final class LegacyRuntime {
    private static final int MAX_PAGE = 2 * 1024 * 1024;
    private static final int MAX_ARCHIVE = 32 * 1024 * 1024;
    private static final Pattern MEDIAFIRE_DOWNLOAD = Pattern.compile(
            "https://download[0-9]*\\.mediafire\\.com/[^\\s\"'<>]+", Pattern.CASE_INSENSITIVE);

    private LegacyRuntime() {}

    static void install(Path cache, LegacyRecipes.Recipe recipe, Path vanilla, Path output) throws IOException {
        Files.createDirectories(cache);
        var layers = new ArrayList<Path>();
        for (var archive : recipe.layers()) layers.add(ensure(cache, archive));
        LegacyJarOverlay.install(vanilla, layers, output);
    }

    private static Path ensure(Path cache, LegacyRecipes.Archive archive) throws IOException {
        Path target = cache.resolve(archive.sha256() + ".zip");
        if (Files.isRegularFile(target) && Files.size(target) <= MAX_ARCHIVE
                && archive.sha256().equals(sha256(target))) return target;

        URI url = URI.create(archive.url());
        if (archive.mediaFire()) {
            try (var in = connect(url).getInputStream()) {
                byte[] page = in.readNBytes(MAX_PAGE + 1);
                if (page.length > MAX_PAGE) throw new IOException("MediaFire page exceeds size limit: " + url);
                var match = MEDIAFIRE_DOWNLOAD.matcher(new String(page, StandardCharsets.UTF_8));
                if (!match.find()) throw new IOException("MediaFire download link not found: " + url);
                url = URI.create(match.group().replace("&amp;", "&"));
            } catch (IllegalArgumentException e) {
                throw new IOException("Invalid MediaFire download link: " + url, e);
            }
        }

        Path staging = Files.createTempFile(cache, "legacy-overlay-", ".part");
        try {
            try (var in = connect(url).getInputStream(); var out = Files.newOutputStream(staging)) {
                byte[] buffer = new byte[8192];
                int count, total = 0;
                while ((count = in.read(buffer)) != -1) {
                    total += count;
                    if (total > MAX_ARCHIVE) throw new IOException("Legacy archive exceeds size limit: " + url);
                    out.write(buffer, 0, count);
                }
            }
            if (!archive.sha256().equals(sha256(staging))) {
                throw new IOException("Legacy archive checksum mismatch: " + archive.url());
            }
            Files.move(staging, target, StandardCopyOption.REPLACE_EXISTING);
            return target;
        } finally {
            Files.deleteIfExists(staging);
        }
    }

    private static URLConnection connect(URI url) throws IOException {
        URLConnection connection = url.toURL().openConnection();
        connection.setConnectTimeout(10_000);
        connection.setReadTimeout(15_000);
        connection.setRequestProperty("User-Agent", "MoreModLoadersModpacks/1.0");
        return connection;
    }

    private static String sha256(Path path) throws IOException {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            try (var in = new DigestInputStream(Files.newInputStream(path), digest)) {
                in.transferTo(java.io.OutputStream.nullOutputStream());
            }
            return HexFormat.of().formatHex(digest.digest());
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("Missing SHA-256 support", e);
        }
    }
}
