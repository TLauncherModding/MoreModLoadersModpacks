package com.asbestosstar.moremodloadersmodpacks.wloader;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;
import java.util.jar.Manifest;

public final class WLoaderRuntimeTest {
    public static void main(String[] args) throws IOException {
        for (String game : List.of("26.1", "26.1.1", "26.1.2")) {
            check(WLoaderProfiles.supportsMinecraft(game), "compatible: " + game);
            var profile = WLoaderProfiles.profile("instance", game);
            check(profile.get("id").getAsString().equals("instance"), "profile ID");
            check(profile.get("inheritsFrom").getAsString().equals(game), "vanilla inheritance");
        }
        for (String game : List.of("1.21.11", "26.2", "26.1-pre1", "26.1.1-rc1", "26.1.0", "../26.1")) {
            check(!WLoaderProfiles.supportsMinecraft(game), "incompatible: " + game);
        }
        check(WLoaderRuntime.hasExplicitAgent(List.of("-javaagent:C:\\local test\\w_loader-1.2.jar=flag")), "existing agent");
        check(!WLoaderRuntime.hasExplicitAgent(List.of("-javaagent:/local/nilloader.jar")), "other agent");
        Path root = Files.createTempDirectory("wloader-test-");
        try {
            byte[] valid = fixture(true);
            String hash = WLoaderRuntime.sha256(valid);
            expectRejected(root, hash, () -> new byte[] {1, 2, 3});
            byte[] invalid = fixture(false);
            expectRejected(root, WLoaderRuntime.sha256(invalid), () -> invalid);
            Path agent = WLoaderRuntime.install(root, hash, () -> valid);
            check(Files.readAllBytes(agent).length == valid.length, "agent persisted");
            check(WLoaderRuntime.agentArgument(agent).equals("-javaagent:" + agent), "agent argument");
            check(WLoaderRuntime.install(root, hash, () -> { throw new AssertionError("cache should be reused"); }).equals(agent), "cache hit");
            Files.writeString(agent, "corrupt");
            check(WLoaderRuntime.install(root, hash, () -> valid).equals(agent), "corrupt cache replaced");
            try (var children = Files.list(agent.getParent())) {
                check(children.toList().equals(List.of(agent)), "temporary files cleaned up");
            }
        } finally {
            try (var paths = Files.walk(root)) {
                for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) Files.deleteIfExists(path);
            }
        }
    }

    private static byte[] fixture(boolean hasClass) throws IOException {
        var manifest = new Manifest();
        manifest.getMainAttributes().putValue("Manifest-Version", "1.0");
        manifest.getMainAttributes().putValue("Premain-Class", "fixture.TestAgent");
        var bytes = new ByteArrayOutputStream();
        try (var jar = new JarOutputStream(bytes, manifest)) {
            if (hasClass) {
                jar.putNextEntry(new JarEntry("fixture/TestAgent.class"));
                jar.closeEntry();
            }
        }
        return bytes.toByteArray();
    }

    private static void expectRejected(Path root, String hash, WLoaderRuntime.Fetcher fetcher) throws IOException {
        try {
            WLoaderRuntime.install(root, hash, fetcher);
            throw new AssertionError("invalid agent was accepted");
        } catch (IOException expected) {
            check(expected.getMessage().contains("Invalid W Mod Loader"), "expected verification failure");
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
