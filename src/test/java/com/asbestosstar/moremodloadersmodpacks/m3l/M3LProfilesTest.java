package com.asbestosstar.moremodloadersmodpacks.m3l;

import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.HashSet;

public final class M3LProfilesTest {
    public static void main(String[] args) throws IOException {
        check(M3LProfiles.supportsMinecraft("1.8.3"), "exact supported release");
        check(!M3LProfiles.supportsMinecraft("1.8.4"), "no patch fallback");
        var profile = M3LProfiles.profile("test-instance", "1.8.3");
        check(profile.get("id").getAsString().equals("test-instance"), "instance ID");
        check(profile.get("inheritsFrom").getAsString().equals("1.8.3"), "vanilla parent");
        check(profile.get("jar").getAsString().equals("1.8.3"), "reuse vanilla client");
        check(profile.get("mainClass").getAsString().equals("net.minecraft.launchwrapper.Launch"), "LaunchWrapper entry point");
        check(profile.get("minecraftArguments").getAsString().endsWith("--tweakClass cuchaz.m3l.tweaker.TweakerClient"), "legacy tweaker argument");
        var coordinates = new HashSet<String>();
        for (var entry : profile.getAsJsonArray("libraries")) {
            var library = entry.getAsJsonObject();
            check(coordinates.add(library.get("name").getAsString()), "unique library");
            var artifact = library.getAsJsonObject("downloads").getAsJsonObject("artifact");
            check(artifact.get("size").getAsInt() > 0, "pinned artifact size");
            check(artifact.get("sha1").getAsString().matches("[a-f0-9]{40}"), "pinned artifact digest");
            String url = artifact.get("url").getAsString();
            check(url.startsWith("https://") && url.endsWith("/" + artifact.get("path").getAsString()), "repository artifact URL");
        }
        check(coordinates.contains("cuchaz:m3l:1.8.3-0.3b"), "M3L pin");
        check(coordinates.contains("cuchaz:m3l-forge-api:1.8.3-0.2b-1334"), "M3L Forge API pin");
        check(coordinates.contains("cuchaz:enigma-lib:0.10.4b"), "runtime mapping library pin");
        check(coordinates.stream().noneMatch(name -> name.startsWith("net.minecraftforge:")), "no separate Forge runtime");
        Path root = Files.createTempDirectory("m3l-profile-test");
        try {
            String id = M3LProfiles.SHARED_ID;
            Path metadata = root.resolve("versions").resolve(id).resolve(id + ".json");
            M3LProfiles.ensureSharedProfile(root, "1.8.3");
            M3LProfiles.ensureSharedProfile(root, "1.8.3");
            check(M3LProfiles.profile(id, "1.8.3").equals(JsonParser.parseString(Files.readString(metadata))), "shared profile");
            Files.writeString(metadata, "unmanaged");
            try {
                M3LProfiles.ensureSharedProfile(root, "1.8.3");
                throw new AssertionError("unmanaged profile was accepted");
            } catch (IOException expected) {
                check(Files.readString(metadata).equals("unmanaged"), "preserve unmanaged profile");
            }
        } finally {
            try (var paths = Files.walk(root)) {
                for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) Files.delete(path);
            }
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
