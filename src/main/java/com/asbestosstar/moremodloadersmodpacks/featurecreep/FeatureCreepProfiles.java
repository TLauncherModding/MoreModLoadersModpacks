package com.asbestosstar.moremodloadersmodpacks.featurecreep;

import com.google.gson.JsonObject;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Collection;
import java.util.List;

/** Common profile policy for the shared Versions menu and TL Mods instances. */
public final class FeatureCreepProfiles {
    public static final String LOADER_ID = "featurecreep";
    public static final String DISPLAY_NAME = "FeatureCreep";

    private FeatureCreepProfiles() {}

    public static List<String> availableMinecraftVersions(Collection<String> gameVersions) throws IOException {
        var assets = releases();
        return gameVersions.stream()
                .filter(FeatureCreepVersions::supportsMinecraft)
                .filter(game -> FeatureCreepVersions.select(game, assets, null).isPresent())
                .distinct()
                .toList();
    }

    public static List<FeatureCreepVersions.Asset<FeatureCreepReleases.Installer>> releases() throws IOException {
        try {
            return FeatureCreepReleases.list();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("Interrupted while reading FeatureCreep releases", e);
        }
    }

    public static String sharedVersionId(String minecraftVersion) {
        if (!FeatureCreepVersions.supportsMinecraft(minecraftVersion)) {
            throw new IllegalArgumentException("Unsupported FeatureCreep Minecraft version: " + minecraftVersion);
        }
        return FeatureCreepInstall.PREFIX + minecraftVersion;
    }

    public static JsonObject ensureSharedProfile(Path minecraftDirectory, String minecraftVersion) throws IOException {
        return FeatureCreepInstall.ensure(minecraftDirectory, sharedVersionId(minecraftVersion), minecraftVersion);
    }

    public static JsonObject ensureInstanceProfile(Path launcherVersionRoot, String instanceId, String minecraftVersion)
            throws IOException {
        return FeatureCreepInstall.ensure(launcherVersionRoot, instanceId, minecraftVersion);
    }
}
