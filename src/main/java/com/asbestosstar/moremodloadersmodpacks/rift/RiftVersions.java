package com.asbestosstar.moremodloadersmodpacks.rift;

import java.util.Collection;
import java.util.List;

/** Exact Minecraft compatibility for pinned Rift releases; never fall back to another patch. */
public final class RiftVersions {
    public static final String LOADER_ID = "rift";
    public static final String PREFIX = "Rift-";
    private static final List<String> GAMES = List.of("1.13", "1.13.2");

    private RiftVersions() {}

    public static boolean supportsMinecraft(String game) {
        return game != null && GAMES.contains(game);
    }

    public static List<String> availableMinecraftVersions(Collection<String> launcherVersions) {
        return GAMES.stream().filter(launcherVersions::contains).toList();
    }

    public static String sharedVersionId(String game) {
        if (!supportsMinecraft(game)) throw new IllegalArgumentException("Unsupported Minecraft release: " + game);
        return PREFIX + game;
    }
}
