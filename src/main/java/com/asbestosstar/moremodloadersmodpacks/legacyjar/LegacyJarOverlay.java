package com.asbestosstar.moremodloadersmodpacks.legacyjar;

import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;

/** Builds an isolated client JAR. Later components win duplicate entries. */
final class LegacyJarOverlay {
    private record Source(ZipFile archive, ZipEntry entry) {}

    private LegacyJarOverlay() {}

    static void install(Path vanilla, List<Path> overlays, Path target) throws IOException {
        Path output = target.toAbsolutePath().normalize();
        List<Path> inputs = new ArrayList<>();
        inputs.add(vanilla);
        inputs.addAll(overlays);
        for (Path input : inputs) {
            if (output.equals(input.toAbsolutePath().normalize())
                    || (Files.exists(output) && Files.isSameFile(output, input))) {
                throw new IOException("Legacy client output must not replace an input archive: " + input);
            }
        }
        Files.createDirectories(output.getParent());
        Path staging = Files.createTempFile(output.getParent(), "legacy-client-", ".jar");
        try {
            merge(inputs, staging);
            try {
                Files.move(staging, output, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(staging, output, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(staging);
        }
    }

    private static void merge(List<Path> inputs, Path staging) throws IOException {
        List<ZipFile> opened = new ArrayList<>();
        try {
            Map<String, Source> entries = new LinkedHashMap<>();
            for (Path input : inputs) {
                ZipFile archive = new ZipFile(input.toFile());
                opened.add(archive);
                var members = archive.entries();
                boolean hasClasses = false;
                var names = new java.util.HashSet<String>();
                while (members.hasMoreElements()) {
                    ZipEntry member = members.nextElement();
                    String name = member.getName();
                    if (member.isDirectory() || name.toUpperCase(Locale.ROOT).startsWith("META-INF/")) continue;
                    if (name.startsWith("/") || name.indexOf('\\') >= 0 || name.indexOf(':') >= 0
                            || Arrays.stream(name.split("/", -1)).anyMatch(part -> part.isEmpty() || part.equals(".") || part.equals(".."))) {
                        throw new IOException("Invalid legacy archive entry: " + name);
                    }
                    if (!names.add(name)) throw new IOException("Duplicate legacy archive entry: " + name);
                    if (name.endsWith(".class")) hasClasses = true;
                    entries.put(name, new Source(archive, member));
                }
                if (!hasClasses) throw new IOException("Legacy archive contains no classes: " + input);
            }
            try (ZipOutputStream jar = new ZipOutputStream(Files.newOutputStream(staging))) {
                for (var entry : entries.entrySet()) {
                    ZipEntry member = new ZipEntry(entry.getKey());
                    member.setTime(315532800000L);
                    jar.putNextEntry(member);
                    Source source = entry.getValue();
                    try (var data = source.archive().getInputStream(source.entry())) {
                        data.transferTo(jar);
                    }
                    jar.closeEntry();
                }
            }
        } finally {
            IOException failure = null;
            for (ZipFile archive : opened) {
                try {
                    archive.close();
                } catch (IOException e) {
                    if (failure == null) failure = e;
                    else failure.addSuppressed(e);
                }
            }
            if (failure != null) throw failure;
        }
    }
}
