package com.asbestosstar.moremodloadersmodpacks.osirus;

import com.google.gson.JsonParser;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

public final class OsirusProfilesTest {
    public static void main(String[] args) throws IOException {
        String unobfuscated = OsirusProfiles.UNOBFUSCATED;
        check(OsirusProfiles.catalog(List.of("1.21.11", "26.1.1")).equals(List.of(unobfuscated)));
        check(OsirusProfiles.catalog(List.of("26.1")).equals(List.of(unobfuscated, "26.1")));
        check(!OsirusProfiles.supports("1.21.11"));
        check(!OsirusProfiles.supports("26.1.1"));
        var mojang = JsonParser.parseString("""
                {"id":"source","mainClass":"net.minecraft.client.main.Main","downloads":{"client":{}},
                 "libraries":[{"name":"test:library:1"}],"arguments":{"game":[],"jvm":[]}}
                """).getAsJsonObject();
        var vanilla = OsirusProfiles.profile(unobfuscated, unobfuscated, mojang, false);
        check(vanilla.get("type").getAsString().equals("release"));
        check(vanilla.get("mainClass").equals(mojang.get("mainClass")));
        var old = OsirusProfiles.profile(unobfuscated, "instance", mojang, true);
        check(!old.has("inheritsFrom") && !old.has("jar"));
        check(old.get("downloads").equals(mojang.get("downloads")));
        check(old.get("arguments").equals(mojang.get("arguments")));
        check(old.getAsJsonArray("libraries").size() == 3);
        check(mojang.get("id").getAsString().equals("source"));
        var modern = OsirusProfiles.profile("26.1", "instance", null, true);
        check(modern.get("inheritsFrom").getAsString().equals("26.1"));
        check(modern.get("jar").getAsString().equals("26.1"));
        check(modern.get("mainClass").getAsString().equals("com.osirus.loader.Bootstrapper"));
        check(OsirusProfiles.build(unobfuscated).equals("1.0.0"));
        check(OsirusProfiles.build("26.1").equals("1.0.1"));
        var archive = new ByteArrayOutputStream();
        try (var zip = new ZipOutputStream(archive)) {
            zip.putNextEntry(new ZipEntry("runtime"));
            zip.write(new byte[] { 1, 2 });
        }
        check(OsirusProfiles.entry(archive.toByteArray(), "runtime", 2).length == 2);
        rejectsEntry(archive.toByteArray(), "runtime", 1);
        rejectsEntry(archive.toByteArray(), "missing", 2);
    }

    private static void rejectsEntry(byte[] archive, String name, int limit) throws IOException {
        try { OsirusProfiles.entry(archive, name, limit); }
        catch (IOException expected) { return; }
        throw new AssertionError("Expected archive entry rejection: " + name);
    }

    private static void check(boolean condition) {
        if (!condition) throw new AssertionError("Osirus profile contract failed");
    }
}
