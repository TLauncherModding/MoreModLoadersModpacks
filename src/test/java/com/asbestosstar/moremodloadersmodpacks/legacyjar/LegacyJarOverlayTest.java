package com.asbestosstar.moremodloadersmodpacks.legacyjar;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;

public final class LegacyJarOverlayTest {
    public static void main(String[] args) throws IOException {
        checkRecipeSelection();
        Path folder = Files.createTempDirectory("legacy-overlay-test-");
        try {
            Path vanilla = archive(folder.resolve("vanilla.jar"), "Shared.class", "vanilla", "Vanilla.class", "keep", "META-INF/SIGN.SF", "signature");
            Path loader = archive(folder.resolve("loader.zip"), "Shared.class", "loader", "Loader.class", "keep");
            Path forge = archive(folder.resolve("forge.zip"), "Shared.class", "forge");
            Path result = folder.resolve("result.jar");
            byte[] original = Files.readAllBytes(vanilla);
            LegacyJarOverlay.install(vanilla, List.of(loader, forge), result);
            try (ZipFile jar = new ZipFile(result.toFile())) {
                require("forge".equals(new String(jar.getInputStream(jar.getEntry("Shared.class")).readAllBytes(), StandardCharsets.UTF_8)), "last overlay must win");
                require(jar.getEntry("Vanilla.class") != null && jar.getEntry("Loader.class") != null, "nonconflicting entries must survive");
                require(jar.getEntry("META-INF/SIGN.SF") == null, "legacy signatures must be removed");
            }
            byte[] installed = Files.readAllBytes(result);
            Path invalid = archive(folder.resolve("bad.zip"), "../Outside.class", "bad");
            expectFailure(() -> LegacyJarOverlay.install(vanilla, List.of(invalid), result));
            expectFailure(() -> LegacyJarOverlay.install(vanilla, List.of(loader), vanilla));
            require(java.util.Arrays.equals(installed, Files.readAllBytes(result)), "failed overlay replaced the existing client");
            require(java.util.Arrays.equals(original, Files.readAllBytes(vanilla)), "vanilla client was modified");
        } finally {
            try (var paths = Files.walk(folder)) {
                for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) Files.deleteIfExists(path);
            }
        }
    }

    private static void checkRecipeSelection() {
        var forge = LegacyRecipes.Loader.FORGE;
        var ml = LegacyRecipes.Loader.MODLOADER;
        var mp = LegacyRecipes.Loader.MODLOADER_MP;
        require(LegacyRecipes.games(ml, List.of("a1.2.3_04", "b1.3_01", "1.3.2", "1.6.2", "1.6.4"))
                .equals(List.of("a1.2.3_04", "b1.3_01", "1.3.2", "1.6.2")), "ModLoader must use exact archived releases");
        require(LegacyRecipes.games(mp, List.of("a1.2.3_04", "b1.3_01", "1.3.2", "1.6.2"))
                .equals(List.of("b1.3_01", "1.3.2")), "ModLoaderMP requires matching client archives for both loaders");
        require("forge".equals(forge.id), "new Forge metadata must use the stock loader ID");
        require("b1.7.3".equals(LegacyRecipes.sharedGame(forge, "forge-b1.7.3")), "new shared Forge profiles must resolve");
        require("b1.7.3".equals(LegacyRecipes.sharedGame(forge, "legacyforge-b1.7.3")), "existing shared Forge profiles must resolve");
        require(LegacyRecipes.instanceLoader("legacyforge", null) == forge, "existing Forge modpacks must resolve");
        require(LegacyRecipes.instanceLoader("forge", 1L, forge.dtoId, "b1.7.3") == forge, "overlay Forge builds must resolve under the stock type");
        require(LegacyRecipes.instanceLoader("forge", 1L, 2L, "1.2.5") == null, "native Forge builds must stay on the stock resolver");
    }

    private static Path archive(Path path, String... entries) throws IOException {
        try (var zip = new ZipOutputStream(Files.newOutputStream(path))) {
            for (int i = 0; i < entries.length; i += 2) {
                zip.putNextEntry(new ZipEntry(entries[i]));
                zip.write(entries[i + 1].getBytes(StandardCharsets.UTF_8));
                zip.closeEntry();
            }
        }
        return path;
    }

    private interface IoAction { void run() throws IOException; }

    private static void expectFailure(IoAction action) throws IOException {
        try {
            action.run();
        } catch (IOException expected) {
            return;
        }
        throw new AssertionError("Invalid overlay unexpectedly succeeded");
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
