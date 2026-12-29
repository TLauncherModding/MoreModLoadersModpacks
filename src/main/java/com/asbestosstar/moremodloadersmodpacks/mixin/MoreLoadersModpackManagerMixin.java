package com.asbestosstar.moremodloadersmodpacks.mixin;

import com.asbestosstar.moremodloadersmodpacks.liteloader.LiteLoaderProfiles;
import com.asbestosstar.moremodloadersmodpacks.osirus.OsirusProfiles;
import com.asbestosstar.moremodloadersmodpacks.legacyjar.LegacyRecipes;
import com.asbestosstar.moremodloadersmodpacks.legacyjar.LegacyProfiles;
import com.asbestosstar.moremodloadersmodpacks.wloader.WLoaderProfiles;
import com.asbestosstar.moremodloadersmodpacks.m3l.M3LProfiles;
import com.asbestosstar.moremodloadersmodpacks.plexus.PlexusProfiles;
import com.asbestosstar.moremodloadersmodpacks.featurecreep.FeatureCreepProfiles;
import com.asbestosstar.moremodloadersmodpacks.rift.RiftProfiles;
import com.asbestosstar.moremodloadersmodpacks.rift.RiftVersions;
import com.asbestosstar.moremodloadersmodpacks.nilloader.NilLoaderProfiles;
import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import java.io.IOException;
import net.minecraft.launcher.updater.VersionSyncInfo;
import net.minecraft.launcher.versions.CompleteVersion;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.tlauncher.tlauncher.managers.ModpackManager;

@Mixin(value = ModpackManager.class, remap = false)
public abstract class MoreLoadersModpackManagerMixin {
    @Shadow private Gson gson;

    @Redirect(method = "lambda$installModPack$5", at = @At(value = "INVOKE", target =
            "Lorg/tlauncher/util/FileUtil;readFile(Ljava/io/File;)Ljava/lang/String;"), require = 1)
    private String moreloaders$restoreBackup(java.io.File metadata) throws IOException {
        var versions = org.tlauncher.util.FileUtil.getRelative("versions");
        var path = metadata.toPath();
        String id = com.asbestosstar.moremodloadersmodpacks.backup.BackupProfiles.profileId(versions, path);
        String original = org.tlauncher.util.FileUtil.readFile(metadata);
        var version = gson.fromJson(original, CompleteVersion.class);
        if (version == null || version.getModpack() == null || !id.equals(version.getID())) {
            throw new IOException("Invalid modpack backup profile: " + id);
        }
        return com.asbestosstar.moremodloadersmodpacks.backup.BackupProfiles.restore(versions, path, original);
    }

    @Redirect(method = "createModpack", at = @At(value = "INVOKE", target =
            "Lorg/tlauncher/tlauncher/managers/ModpackManager;getCompleteVersionByMinecraftVersionTypeAndId(" +
            "Lorg/tlauncher/modpack/domain/client/share/NameIdDTO;" +
            "Lorg/tlauncher/modpack/domain/client/share/NameIdDTO;)Lnet/minecraft/launcher/versions/CompleteVersion;"))
    private CompleteVersion moreloaders$resolveProfile(ModpackManager manager,
            org.tlauncher.modpack.domain.client.share.NameIdDTO type,
            org.tlauncher.modpack.domain.client.share.NameIdDTO version,
            String instanceName, org.tlauncher.modpack.domain.client.ModpackDTO modpack,
            boolean useSkin, boolean useOptimization,
            org.tlauncher.modpack.domain.client.share.NameIdDTO selectedType, VersionSyncInfo previousVersion)
            throws IOException {
        var metadata = (org.tlauncher.modpack.domain.client.version.ModpackVersionDTO) modpack.getVersion();
        String game = metadata.getGameVersionDTO() == null ? null : metadata.getGameVersionDTO().getName();
        var provider = com.asbestosstar.moremodloadersmodpacks.api.LoaderRegistry.find(type.getName());
        if (provider != null) {
            var profile = com.asbestosstar.moremodloadersmodpacks.api.RegisteredProfiles.instanceProfile(
                    org.tlauncher.util.MinecraftUtil.buildWorkingPath(), instanceName, provider, game,
                    version == null ? null : version.getName());
            try {
                return gson.fromJson(profile, CompleteVersion.class);
            } catch (JsonParseException e) {
                throw new IOException("Invalid profile from " + provider.id(), e);
            }
        }
        var lite = LiteLoaderProfiles.loader(type.getName());
        var legacy = LegacyRecipes.instanceLoader(type.getName(), type.getId(), version == null ? null : version.getId(), game);
        boolean m3l = M3LProfiles.LOADER_ID.equals(type.getName());
        boolean rift = RiftVersions.LOADER_ID.equals(type.getName());
        boolean nil = NilLoaderProfiles.LOADER_ID.equals(type.getName());
        boolean wloader = WLoaderProfiles.LOADER_ID.equals(type.getName());
        boolean osirus = OsirusProfiles.LOADER_ID.equals(type.getName());
        boolean plexus = PlexusProfiles.LOADER_ID.equals(type.getName());
        if (lite == null && legacy == null && !m3l && !rift && !nil && !wloader && !plexus && !osirus && !FeatureCreepProfiles.LOADER_ID.equals(type.getName())) {
            return manager.getCompleteVersionByMinecraftVersionTypeAndId(type, version);
        }
        try {
            var profile = lite != null ? LiteLoaderProfiles.profile(instanceName, lite, game)
                    : legacy != null ? LegacyProfiles.profile(instanceName, legacy, game)
                    : m3l ? M3LProfiles.profile(instanceName, game)
                    : rift ? RiftProfiles.profile(instanceName, game)
                    : wloader ? WLoaderProfiles.profile(instanceName, game)
                     : nil ? NilLoaderProfiles.profile(instanceName, game)
                    : osirus ? OsirusProfiles.instanceProfile(org.tlauncher.util.MinecraftUtil.buildWorkingPath(), game, instanceName)
                    : plexus ? PlexusProfiles.instanceProfile(org.tlauncher.util.MinecraftUtil.buildWorkingPath(), instanceName, game)
                    : FeatureCreepProfiles.ensureInstanceProfile(
                            org.tlauncher.util.MinecraftUtil.buildWorkingPath(), instanceName, game);
            var completeVersion = gson.fromJson(profile, CompleteVersion.class);
            if (completeVersion == null) {
                throw new IOException("Loader did not produce an instance profile");
            }
            return completeVersion;
        } catch (JsonParseException | IllegalArgumentException e) {
            throw new IOException("Could not load " + type.getName() + " profile for " + instanceName, e);
        }
    }
}
