package com.asbestosstar.moremodloadersmodpacks.ui;

import com.asbestosstar.moremodloadersmodpacks.featurecreep.FeatureCreepInstall;
import com.asbestosstar.moremodloadersmodpacks.legacyjar.LegacyRecipes;
import com.asbestosstar.moremodloadersmodpacks.liteloader.LiteLoaderProfiles;
import com.asbestosstar.moremodloadersmodpacks.m3l.M3LProfiles;
import com.asbestosstar.moremodloadersmodpacks.nilloader.NilLoaderProfiles;
import com.asbestosstar.moremodloadersmodpacks.osirus.OsirusProfiles;
import com.asbestosstar.moremodloadersmodpacks.plexus.PlexusProfiles;
import com.asbestosstar.moremodloadersmodpacks.rift.RiftVersions;
import com.asbestosstar.moremodloadersmodpacks.wloader.WLoaderProfiles;
import java.util.List;
import com.asbestosstar.moremodloadersmodpacks.modern.ModernLoaderProfiles;
import com.asbestosstar.moremodloadersmodpacks.api.RegisteredProfiles;

/** Presentation of shared profiles; the profile IDs themselves are never rewritten. */
public final class SharedVersionNames {
    private SharedVersionNames() {}

    public record Name(String loader, String minecraft) {
        public String label() {
            String game = OsirusProfiles.UNOBFUSCATED.equals(minecraft) ? "1.21.11 (Unobfuscated)" : minecraft;
            return loader.isEmpty() ? game : loader + " " + game;
        }
    }

    private record Prefix(String id, String label) {}
    private static final List<Prefix> PREFIXES = List.of(
            new Prefix(RiftVersions.PREFIX, "Rift"), new Prefix(NilLoaderProfiles.PREFIX, "NilLoader"),
            new Prefix(WLoaderProfiles.PREFIX, "W Mod Loader"), new Prefix(PlexusProfiles.PREFIX, "Plexus"),
            new Prefix(OsirusProfiles.PREFIX, "Osirus"), new Prefix(FeatureCreepInstall.PREFIX, "FeatureCreep"));

    public static Name identify(String id) {
        if (id == null) return null;
        var external = RegisteredProfiles.identify(id);
        if (external != null) return new Name(external.loader().label(), external.game());
        for (var loader : ModernLoaderProfiles.Loader.values()) {
            String game = loader.sharedGame(id);
            if (game != null) return new Name(loader.label(), game);
        }
        if (OsirusProfiles.UNOBFUSCATED.equals(id)) return new Name("", id);
        if (M3LProfiles.SHARED_ID.equals(id)) return new Name("M3L", M3LProfiles.GAME);
        var lite = LiteLoaderProfiles.sharedLoader(id);
        if (lite != null) return new Name(lite.label, LiteLoaderProfiles.sharedGame(lite, id));
        var legacy = LegacyRecipes.sharedLoader(id);
        if (legacy != null) {
            String label = switch (legacy) {
                case FORGE, LITELOADER -> legacy.label;
                case MODLOADER -> "Risugami’s ModLoader";
                case MODLOADER_MP -> "ModLoader + ModLoaderMP";
            };
            return new Name(label, LegacyRecipes.sharedGame(legacy, id));
        }
        for (var prefix : PREFIXES) {
            if (id.startsWith(prefix.id()) && id.length() > prefix.id().length()) {
                return new Name(prefix.label(), id.substring(prefix.id().length()));
            }
        }
        return null;
    }

    public static String group(String game) {
        return OsirusProfiles.UNOBFUSCATED.equals(game) ? "1.21.11" : game;
    }
}
