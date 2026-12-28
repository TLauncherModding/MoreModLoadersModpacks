package com.asbestosstar.moremodloadersmodpacks.plexus;

import java.io.IOException;
import java.net.URI;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

final class PlexusFiles {
    static final URI MOJANG_MANIFEST = URI.create("https://piston-meta.mojang.com/mc/game/version_manifest_v2.json");
    interface Downloader { void download(URI uri, Path target) throws IOException; }

    static void download(URI uri, Path target) throws IOException {
        if (!"https".equals(uri.getScheme())) throw new IOException("Expected an HTTPS Plexus download");
        var connection = (javax.net.ssl.HttpsURLConnection) uri.toURL().openConnection();
        connection.setConnectTimeout(10000);
        connection.setReadTimeout(20000);
        connection.setRequestProperty("User-Agent", "MoreModLoadersModpacks");
        try (var stream = connection.getInputStream()) {
            Files.copy(stream, target, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            connection.disconnect();
        }
    }

    static void move(Path from, Path target) throws IOException {
        try { Files.move(from, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING); }
        catch (AtomicMoveNotSupportedException e) { Files.move(from, target, StandardCopyOption.REPLACE_EXISTING); }
    }

    private PlexusFiles() {}
}
