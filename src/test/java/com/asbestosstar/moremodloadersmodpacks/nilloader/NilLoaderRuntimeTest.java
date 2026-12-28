package com.asbestosstar.moremodloadersmodpacks.nilloader;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;
import java.util.jar.JarOutputStream;
import java.util.jar.Manifest;

public final class NilLoaderRuntimeTest {
    private static final String RELEASE = "1.5.0";
    private static final String COMPONENT = """
            {"formatVersion":1,"uid":"com.unascribed.nilloader","version":"1.5.0",
             "+agents":[{"name":"com.unascribed:nilloader:1.5.0","url":"https://repo.sleeping.town"}]}
            """;

    public static void main(String[] args) throws Exception {
        check(NilLoaderRuntime.hasExplicitAgent(List.of("-javaagent:C:\\My Mods\\nilloader-1.4.1.jar=opts")));
        check(!NilLoaderRuntime.hasExplicitAgent(List.of("-javaagent:/tmp/unrelated.jar")));
        check(NilLoaderRuntime.agentArgument(Path.of("path with spaces", "nilloader.jar"))
                .equals("-javaagent:" + Path.of("path with spaces", "nilloader.jar").toAbsolutePath().normalize()));
        expectIo(() -> NilLoaderRuntime.agentArgument(Path.of("bad=path.jar")));
        expectIo(() -> NilLoaderRuntime.validateComponent(COMPONENT.replace("repo.sleeping.town", "invalid.example"), RELEASE));
        expectIo(() -> NilLoaderRuntime.parseRelease(stream("<metadata><release>../bad</release></metadata>")));

        var manifest = new Manifest();
        manifest.getMainAttributes().putValue("Manifest-Version", "1.0");
        manifest.getMainAttributes().putValue("Premain-Class", "test.Agent");
        var bytes = new ByteArrayOutputStream();
        new JarOutputStream(bytes, manifest).close();
        byte[] jar = bytes.toByteArray();
        String sha = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(jar));
        NilLoaderRuntime.Source source = url -> {
            if (url.endsWith("/maven-metadata.xml")) return stream("<metadata><versioning><release>" + RELEASE + "</release></versioning></metadata>");
            if (url.endsWith("/nilloader-" + RELEASE + "-prism.json")) return stream(COMPONENT);
            if (url.endsWith("/nilloader-" + RELEASE + ".jar.sha256")) return stream(sha + "\n");
            if (url.endsWith("/nilloader-" + RELEASE + ".jar")) return new ByteArrayInputStream(jar);
            throw new IOException("Unexpected URL: " + url);
        };
        var root = Files.createTempDirectory("nilloader-test-");
        try {
            Path agent = NilLoaderRuntime.ensureAgent(root, source);
            check(agent.equals(root.resolve("libraries/com/unascribed/nilloader/1.5.0/nilloader-1.5.0.jar")));
            NilLoaderRuntime.Source offline = url -> { throw new IOException("offline"); };
            check(agent.equals(NilLoaderRuntime.ensureAgent(root, offline)));
            Files.writeString(agent, "corrupt cache");
            expectIo(() -> NilLoaderRuntime.ensureAgent(root, offline));
            check(agent.equals(NilLoaderRuntime.ensureAgent(root, source)));
            check(java.util.Arrays.equals(jar, Files.readAllBytes(agent)));
        } finally {
            try (var paths = Files.walk(root)) {
                for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) Files.delete(path);
            }
        }
    }

    private static ByteArrayInputStream stream(String text) {
        return new ByteArrayInputStream(text.getBytes(StandardCharsets.UTF_8));
    }

    private static void check(boolean condition) {
        if (!condition) throw new AssertionError();
    }

    private static void expectIo(IoAction action) throws Exception {
        try {
            action.run();
        } catch (IOException expected) {
            return;
        }
        throw new AssertionError("Expected IOException");
    }

    @FunctionalInterface
    private interface IoAction { void run() throws IOException; }
}
