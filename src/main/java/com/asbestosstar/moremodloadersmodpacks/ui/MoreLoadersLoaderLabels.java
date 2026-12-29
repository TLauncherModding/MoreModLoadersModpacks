package com.asbestosstar.moremodloadersmodpacks.ui;

import com.asbestosstar.moremodloadersmodpacks.osirus.OsirusProfiles;
import com.asbestosstar.moremodloadersmodpacks.m3l.M3LProfiles;
import com.asbestosstar.moremodloadersmodpacks.plexus.PlexusProfiles;
import com.asbestosstar.moremodloadersmodpacks.featurecreep.FeatureCreepProfiles;
import com.asbestosstar.moremodloadersmodpacks.rift.RiftVersions;
import com.asbestosstar.moremodloadersmodpacks.legacyjar.LegacyRecipes;
import com.asbestosstar.moremodloadersmodpacks.liteloader.LiteLoaderProfiles;
import com.asbestosstar.moremodloadersmodpacks.wloader.WLoaderProfiles;
import org.tlauncher.modpack.domain.client.share.NameIdDTO;
import com.asbestosstar.moremodloadersmodpacks.nilloader.NilLoaderProfiles;

public final class MoreLoadersLoaderLabels {
    private MoreLoadersLoaderLabels() {}

    public static String label(Object value) {
        if (!(value instanceof NameIdDTO loader)) return null;
        var provider = com.asbestosstar.moremodloadersmodpacks.api.LoaderRegistry.find(loader.getName());
        if (provider != null) return provider.label();
        var lite = LiteLoaderProfiles.loader(loader.getName());
        if (lite != null) return lite.label;
        var legacy = LegacyRecipes.loader(loader.getName());
        if (legacy != null && legacy != LegacyRecipes.Loader.FORGE) return legacy.label;
        if (FeatureCreepProfiles.LOADER_ID.equals(loader.getName())) return "FeatureCreep";
        if (M3LProfiles.LOADER_ID.equals(loader.getName())) return "M3L";
        if (PlexusProfiles.LOADER_ID.equals(loader.getName())) return "Plexus";
        if (RiftVersions.LOADER_ID.equals(loader.getName())) return "Rift";
        if (OsirusProfiles.LOADER_ID.equals(loader.getName())) return "Osirus";
        if (WLoaderProfiles.LOADER_ID.equals(loader.getName())) return "W Mod Loader";
        if (NilLoaderProfiles.LOADER_ID.equals(loader.getName())) return "NilLoader";
        return null;
    }
}
