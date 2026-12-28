package com.asbestosstar.moremodloadersmodpacks.nilloader;

import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Locale;
import java.util.jar.JarFile;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import org.xml.sax.SAXException;

/** Resolve the stable release from Maven, then validate its versioned Prism component. */
public final class NilLoaderRuntime {
    private static final String REPO = "https://repo.sleeping.town";
    private static final String BASE = REPO + "/com/unascribed/nilloader/";
    private static final String UID = "com.unascribed.nilloader";
    private static final String BASELINE = "1.4.1";
    private static final String BASELINE_SHA256 = "14e2c902d6cf61fe8acad316859fc87b804c22cbc8be49f2deacbbdaa4926c61";
    private static final int MAX_JAR = 16 * 1024 * 1024;

    private NilLoaderRuntime() {}

    public static synchronized Path ensureAgent(Path gameRoot) throws IOException {
        return ensureAgent(gameRoot, NilLoaderRuntime::fetch);
    }

    static synchronized Path ensureAgent(Path gameRoot, Source source) throws IOException {
        Path cache = gameRoot.resolve("libraries/com/unascribed/nilloader");
        Path receipt = cache.resolve("tlauncher-agent-release");
        IOException updateFailure;
        try {
            String release;
            try (InputStream metadata = source.open(BASE + "maven-metadata.xml")) {
                release = parseRelease(new java.io.ByteArrayInputStream(readLimited(metadata, 65536)));
            }
            validateComponent(text(source, artifact(release, "-prism.json")), release);
            String hash = BASELINE.equals(release) ? BASELINE_SHA256 : text(source, artifact(release, ".jar.sha256")).strip();
            Path agent = install(cache, release, hash, source);
            try {
                store(receipt, (release + " " + hash).getBytes(StandardCharsets.UTF_8));
            } catch (IOException ignored) {
                // The verified agent can still launch if the optional offline receipt could not be written.
            }
            return agent;
        } catch (IOException e) {
            updateFailure = e;
        }
        try {
            if (Files.isRegularFile(receipt, LinkOption.NOFOLLOW_LINKS)) {
                String saved;
                try (var input = Files.newInputStream(receipt)) {
                    saved = new String(readLimited(input, 256), StandardCharsets.UTF_8);
                }
                var fields = saved.split(" ", -1);
                if (fields.length == 2 && validVersion(fields[0]) && validHash(fields[1])) {
                    Path cached = agentPath(cache, fields[0]);
                    if (verified(cached, fields[1])) return cached;
                }
            }
        } catch (IOException e) {
            updateFailure.addSuppressed(e);
        }
        try {
            return install(cache, BASELINE, BASELINE_SHA256, source);
        } catch (IOException e) {
            e.addSuppressed(updateFailure);
            throw e;
        }
    }

    static String parseRelease(InputStream metadata) throws IOException {
        try {
            var factory = DocumentBuilderFactory.newInstance();
            factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
            var releases = factory.newDocumentBuilder().parse(metadata).getElementsByTagName("release");
            if (releases.getLength() != 1) throw new IOException("No unique stable NilLoader release");
            String release = releases.item(0).getTextContent().strip();
            if (!validVersion(release)) throw new IOException("Invalid NilLoader release version");
            return release;
        } catch (ParserConfigurationException | SAXException e) {
            throw new IOException("Invalid NilLoader Maven metadata", e);
        }
    }

    static void validateComponent(String json, String version) throws IOException {
        try {
            var component = JsonParser.parseString(json).getAsJsonObject();
            var agents = component.getAsJsonArray("+agents");
            if (component.get("formatVersion").getAsInt() != 1 || !UID.equals(component.get("uid").getAsString())
                    || !version.equals(component.get("version").getAsString()) || agents.size() != 1) {
                throw new IOException("Unexpected NilLoader Prism component");
            }
            var agent = agents.get(0).getAsJsonObject();
            if (!("com.unascribed:nilloader:" + version).equals(agent.get("name").getAsString())
                    || !REPO.equals(agent.get("url").getAsString())) {
                throw new IOException("Unexpected NilLoader agent coordinate or repository");
            }
        } catch (RuntimeException e) {
            throw new IOException("Invalid NilLoader Prism component", e);
        }
    }

    public static boolean hasExplicitAgent(Iterable<String> commands) {
        for (String command : commands) {
            if (!command.startsWith("-javaagent:")) continue;
            String path = command.substring("-javaagent:".length()).split("=", 2)[0].replace('\\', '/');
            String name = path.substring(path.lastIndexOf('/') + 1).replace("\"", "").toLowerCase(Locale.ROOT);
            if (name.equals("nilloader.jar") || name.startsWith("nilloader-") && name.endsWith(".jar")) return true;
        }
        return false;
    }

    public static String agentArgument(Path agent) throws IOException {
        String path = agent.toAbsolutePath().normalize().toString();
        if (path.indexOf('=') >= 0) throw new IOException("NilLoader agent path cannot contain an equals sign");
        return "-javaagent:" + path;
    }

    private static boolean validVersion(String version) { return version.matches("[0-9]+(?:\\.[0-9]+){1,3}"); }
    private static boolean validHash(String hash) { return hash.matches("[0-9a-f]{64}"); }
    private static String artifact(String version, String suffix) {
        return BASE + version + "/nilloader-" + version + suffix;
    }
    private static Path agentPath(Path cache, String release) {
        return cache.resolve(release).resolve("nilloader-" + release + ".jar");
    }

    private static Path install(Path cache, String release, String hash, Source source) throws IOException {
        if (!validHash(hash)) throw new IOException("Invalid NilLoader SHA-256");
        Path agent = agentPath(cache, release);
        if (verified(agent, hash)) return agent;
        byte[] bytes;
        try (InputStream input = source.open(artifact(release, ".jar"))) {
            bytes = readLimited(input, MAX_JAR);
        }
        if (!hash.equals(sha256(bytes))) throw new IOException("NilLoader download SHA-256 mismatch");
        Files.createDirectories(agent.getParent());
        Path temp = Files.createTempFile(agent.getParent(), ".nil-agent-", ".jar");
        try {
            Files.write(temp, bytes);
            if (!verified(temp, hash)) throw new IOException("NilLoader download is not a JVM agent");
            Files.move(temp, agent, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temp);
        }
        return agent;
    }

    private static boolean verified(Path path, String hash) throws IOException {
        if (!Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS) || Files.size(path) > MAX_JAR) return false;
        try (var input = Files.newInputStream(path)) {
            if (!hash.equals(sha256(readLimited(input, MAX_JAR)))) return false;
        }
        try (var jar = new JarFile(path.toFile())) {
            var manifest = jar.getManifest();
            return manifest != null && manifest.getMainAttributes().getValue("Premain-Class") != null;
        } catch (java.util.zip.ZipException e) {
            return false;
        }
    }

    private static String sha256(byte[] bytes) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (NoSuchAlgorithmException e) {
            throw new AssertionError(e);
        }
    }

    private static void store(Path path, byte[] bytes) throws IOException {
        Path temp = Files.createTempFile(path.getParent(), ".nil-release-", ".tmp");
        try {
            Files.write(temp, bytes);
            Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    private static String text(Source source, String url) throws IOException {
        try (InputStream input = source.open(url)) {
            return new String(readLimited(input, 65536), StandardCharsets.UTF_8);
        }
    }

    private static byte[] readLimited(InputStream input, int limit) throws IOException {
        byte[] bytes = input.readNBytes(limit + 1);
        if (bytes.length > limit) throw new IOException("NilLoader repository response is too large");
        return bytes;
    }

    private static InputStream fetch(String url) throws IOException {
        var connection = (HttpURLConnection) URI.create(url).toURL().openConnection();
        connection.setConnectTimeout(4000);
        connection.setReadTimeout(5000);
        connection.setInstanceFollowRedirects(false);
        try {
            if (connection.getResponseCode() != 200) throw new IOException("NilLoader repository HTTP " + connection.getResponseCode());
            return new java.io.FilterInputStream(connection.getInputStream()) {
                @Override public void close() throws IOException {
                    try { super.close(); } finally { connection.disconnect(); }
                }
            };
        } catch (IOException e) {
            connection.disconnect();
            throw e;
        }
    }

    @FunctionalInterface
    interface Source { InputStream open(String url) throws IOException; }
}
