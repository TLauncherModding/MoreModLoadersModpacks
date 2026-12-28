package com.asbestosstar.moremodloadersmodpacks.mixin;

import com.asbestosstar.moremodloadersmodpacks.osirus.OsirusProfiles;
import com.asbestosstar.moremodloadersmodpacks.legacyjar.LegacyRecipes;
import com.asbestosstar.moremodloadersmodpacks.legacyjar.LegacyProfiles;
import com.asbestosstar.moremodloadersmodpacks.wloader.WLoaderProfiles;
import com.asbestosstar.moremodloadersmodpacks.m3l.M3LProfiles;
import com.asbestosstar.moremodloadersmodpacks.plexus.PlexusProfiles;
import com.asbestosstar.moremodloadersmodpacks.featurecreep.FeatureCreepInstall;
import com.asbestosstar.moremodloadersmodpacks.featurecreep.FeatureCreepProfiles;
import com.asbestosstar.moremodloadersmodpacks.featurecreep.FeatureCreepVersions;
import com.asbestosstar.moremodloadersmodpacks.nilloader.NilLoaderProfiles;
import com.asbestosstar.moremodloadersmodpacks.rift.RiftProfiles;
import com.asbestosstar.moremodloadersmodpacks.rift.RiftVersions;
import com.google.gson.Gson;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicLong;
import javax.swing.SwingUtilities;
import net.minecraft.launcher.updater.LatestVersionSyncInfo;
import net.minecraft.launcher.updater.VersionSyncInfo;
import com.asbestosstar.moremodloadersmodpacks.ui.ExtraVersionRows;
import com.asbestosstar.moremodloadersmodpacks.ui.SharedVersionNames;
import net.minecraft.launcher.versions.CompleteVersion;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.tlauncher.tlauncher.managers.VersionManager;
import org.tlauncher.tlauncher.rmo.TLauncher;
import org.tlauncher.tlauncher.ui.login.LoginException;
import org.tlauncher.tlauncher.ui.login.VersionComboBox;
import org.tlauncher.util.MinecraftUtil;
import org.tlauncher.util.U;

@Mixin(value = VersionComboBox.class, remap = false)
public abstract class MoreLoadersVersionComboBoxMixin {
    @Shadow public abstract VersionSyncInfo getVersion();
    @Shadow public abstract VersionManager getManager();
    @Shadow private volatile String selectedVersion;

    @Unique private final AtomicLong moreloaders$generation = new AtomicLong();
    @Unique private volatile VersionSyncInfo moreloaders$installed;

    @Redirect(method = "updateList", at = @At(value = "INVOKE", target = "Ljavax/swing/SwingUtilities;invokeLater(Ljava/lang/Runnable;)V"))
    private void moreloaders$discover(Runnable update, List<VersionSyncInfo> versions, String select) {
        long generation = moreloaders$generation.incrementAndGet();
        SwingUtilities.invokeLater(() -> {
            if (generation != moreloaders$generation.get()) return;
            String requested = select == null ? selectedVersion : select;
            update.run();
            var combo = (VersionComboBox) (Object) this;
            if (versions == null) return;
            var vanilla = NilLoaderProfiles.catalog(getManager().getVersions(null, false));
            var games = new HashSet<>(vanilla);
            games.add("1.21.11");
            var rows = new ExtraVersionRows<>(combo, VersionSyncInfo::getID, row -> moreloaders$group(row, games),
                    row -> row == null || row == VersionComboBox.MANAGE || row == VersionComboBox.LOADING
                            || row == VersionComboBox.EMPTY || row instanceof LatestVersionSyncInfo, vanilla);
            rows.groupInstalled();
            // Use the visible base release and its timestamp for the synthetic alternate row.
            if (vanilla.contains("1.21.11")) {
                versions.stream().filter(row -> "1.21.11".equals(row.getID())).findFirst().ifPresent(base -> {
                    var json = new JsonObject();
                    json.addProperty("id", OsirusProfiles.UNOBFUSCATED);
                    var gson = new Gson();
                    var baseVersion = base.getLatestVersion();
                    var releaseType = baseVersion.getReleaseType();
                    json.add("type", gson.toJsonTree(releaseType == null
                            ? net.minecraft.launcher.versions.ReleaseType.RELEASE : releaseType));
                    var releaseTime = baseVersion.getReleaseTime();
                    json.addProperty("releaseTime", releaseTime == null ? "2025-12-09T00:00:00Z" : releaseTime.toInstant().toString());
                    moreloaders$add(rows, gson.fromJson(json, CompleteVersion.class), requested);
                });
            }
            if (!moreloaders$visible()) return;
            var catalog = versions.stream().map(VersionSyncInfo::getID).toList();
            for (String game : RiftVersions.availableMinecraftVersions(catalog)) {
                moreloaders$add(rows, moreloaders$descriptor(RiftVersions.sharedVersionId(game)), requested);
            }
            if (catalog.stream().anyMatch(M3LProfiles::supportsMinecraft)) {
                moreloaders$add(rows, moreloaders$descriptor(M3LProfiles.SHARED_ID), requested);
            }
            for (String game : OsirusProfiles.catalog(vanilla)) {
                moreloaders$add(rows, moreloaders$descriptor(OsirusProfiles.PREFIX + game), requested);
            }
            for (String game : vanilla) {
                if (WLoaderProfiles.supportsMinecraft(game)) {
                    moreloaders$add(rows, moreloaders$descriptor(WLoaderProfiles.sharedVersionId(game)), requested);
                }
            }
            for (var loader : LegacyRecipes.Loader.values()) {
                for (String game : LegacyRecipes.games(loader, vanilla)) {
                    moreloaders$add(rows, moreloaders$descriptor(LegacyRecipes.sharedId(loader, game)), requested);
                }
            }
            for (String game : vanilla) {
                moreloaders$add(rows, moreloaders$descriptor(NilLoaderProfiles.sharedVersionId(game)), requested);
            }
            Object initialSelection = combo.getSelectedItem();
            CompletableFuture.runAsync(() -> {
                try {
                    var supported = PlexusProfiles.catalog(MinecraftUtil.buildWorkingPath()).games();
                    SwingUtilities.invokeLater(() -> {
                        if (generation != moreloaders$generation.get() || !moreloaders$visible()) return;
                        for (String game : vanilla) {
                            if (!supported.contains(game)) continue;
                            moreloaders$add(rows, moreloaders$descriptor(PlexusProfiles.PREFIX + game),
                                    combo.getSelectedItem() == initialSelection ? requested : null);
                        }
                    });
                } catch (IOException | RuntimeException e) {
                    U.log("Could not list Plexus releases", e);
                }
            });
            var ids = catalog.stream().filter(FeatureCreepVersions::supportsMinecraft).toList();
            if (ids.isEmpty()) return;
            CompletableFuture.runAsync(() -> {
                try {
                    var additions = FeatureCreepProfiles.availableMinecraftVersions(ids);
                    SwingUtilities.invokeLater(() -> {
                        if (generation != moreloaders$generation.get() || !moreloaders$visible()) return;
                        for (String game : additions) {
                            moreloaders$add(rows, moreloaders$descriptor(FeatureCreepProfiles.sharedVersionId(game)),
                                    combo.getSelectedItem() == initialSelection ? requested : null);
                        }
                    });
                } catch (IOException e) {
                    U.log("Could not list FeatureCreep releases", e);
                }
            });
        });
    }

    @Unique
    private static String moreloaders$group(VersionSyncInfo row, Set<String> games) {
        var id = row.getID();
        var name = SharedVersionNames.identify(id);
        if (name != null) return SharedVersionNames.group(name.minecraft());
        if (id == null || games.contains(id)) return id;
        if (row.getAvailableVersion() instanceof CompleteVersion version && !version.isModpack()) {
            String parent = SharedVersionNames.group(version.getInheritsFrom());
            if (games.contains(parent)) return parent;
        }
        // Stock remote descriptors may not include inheritance until downloaded.
        int separator = id.indexOf(' ');
        if (separator > 0) {
            String loader = id.substring(0, separator);
            String game = id.substring(separator + 1);
            if ((loader.equalsIgnoreCase("Forge") || loader.equalsIgnoreCase("Fabric")
                    || loader.equalsIgnoreCase("Quilt") || loader.equalsIgnoreCase("NeoForge")
                    || loader.equalsIgnoreCase("OptiFine")) && games.contains(game)) return game;
        }
        return null;
    }

    @Unique
    private static void moreloaders$add(ExtraVersionRows<VersionSyncInfo> rows, CompleteVersion descriptor, String requested) {
        rows.add(new VersionSyncInfo(null, descriptor), requested);
    }

    @Unique
    private static boolean moreloaders$visible() {
        var probe = moreloaders$descriptor("moreloaders-filter-probe");
        return probe.getReleaseType() != null && TLauncher.getInstance().getConfiguration().getVersionFilter().satisfies(probe);
    }

    @Unique
    private static CompleteVersion moreloaders$descriptor(String id) {
        JsonObject json = new JsonObject();
        json.addProperty("id", id);
        json.addProperty("type", OsirusProfiles.UNOBFUSCATED.equals(id) ? "release" : "modified");
        // TLauncher's OLD_RELEASE filter dereferences releaseTime even for catalog-only rows.
        json.addProperty("releaseTime", "2025-12-09T00:00:00Z");
        return new Gson().fromJson(json, CompleteVersion.class);
    }

    @Inject(method = "getVersion", at = @At("RETURN"), cancellable = true)
    private void moreloaders$useInstalledSelection(CallbackInfoReturnable<VersionSyncInfo> cir) {
        var installed = moreloaders$installed;
        var selected = cir.getReturnValue();
        if (installed != null && selected != null && !selected.isInstalled() && installed.getID().equals(selected.getID())) {
            cir.setReturnValue(installed);
        }
    }

    @Inject(method = "validatePreGameLaunch", at = @At("HEAD"), cancellable = true)
    private void moreloaders$install(CallbackInfo ci) {
        VersionSyncInfo selected = getVersion();
        String id = selected == null ? null : selected.getID();
        if (id == null) return;
        boolean alternate = OsirusProfiles.UNOBFUSCATED.equals(id);
        boolean osirus = id.startsWith(OsirusProfiles.PREFIX) && OsirusProfiles.supports(id.substring(OsirusProfiles.PREFIX.length()));
        var legacy = LegacyRecipes.sharedLoader(id);
        boolean m3l = M3LProfiles.SHARED_ID.equals(id);
        boolean rift = id.startsWith(RiftVersions.PREFIX);
        boolean nil = id.startsWith(NilLoaderProfiles.PREFIX);
        boolean wloader = id.startsWith(WLoaderProfiles.PREFIX);
        boolean plexus = id.startsWith(PlexusProfiles.PREFIX);
        if (!alternate && !osirus && legacy == null && !m3l && !rift && !nil && !wloader && !plexus && !id.startsWith(FeatureCreepInstall.PREFIX)) return;
        String prefix = osirus ? OsirusProfiles.PREFIX : rift ? RiftVersions.PREFIX : nil ? NilLoaderProfiles.PREFIX : wloader ? WLoaderProfiles.PREFIX : plexus ? PlexusProfiles.PREFIX : FeatureCreepInstall.PREFIX;
        String game = alternate ? id : legacy != null ? LegacyRecipes.sharedGame(legacy, id) : m3l ? M3LProfiles.GAME : id.substring(prefix.length());
        if (!alternate && !osirus && legacy == null && !m3l && !(rift ? RiftVersions.supportsMinecraft(game) : nil ? NilLoaderProfiles.supportsMinecraft(game)
                : wloader ? WLoaderProfiles.supportsMinecraft(game) : plexus ? PlexusProfiles.validGame(game) : FeatureCreepVersions.supportsMinecraft(game))) return;
        try {
            var root = MinecraftUtil.getWorkingDirectory().toPath();
            if (alternate || osirus) OsirusProfiles.ensureSharedProfile(root, game, osirus);
            else if (legacy != null) LegacyProfiles.ensureSharedProfile(root, legacy, game);
            else if (m3l) M3LProfiles.ensureSharedProfile(root, game);
            else if (rift) RiftProfiles.ensureSharedProfile(root, game);
            else if (nil) NilLoaderProfiles.ensureSharedProfile(root, game);
            else if (wloader) WLoaderProfiles.ensureSharedProfile(root, game);
            else if (plexus) PlexusProfiles.ensureSharedProfile(root, game);
            else FeatureCreepProfiles.ensureSharedProfile(root, game);
            getManager().startRefresh(true);
            var installed = getManager().getVersionSyncInfo(id);
            if (installed == null || !installed.isInstalled()) throw new IOException("Profile was not registered: " + id);
            moreloaders$installed = installed;
        } catch (IOException | RuntimeException e) {
            LoginException failure = new LoginException("Could not prepare " + id + ": " + e.getMessage());
            failure.initCause(e);
            throw failure;
        }
        TLauncher.getInstance().getConfiguration().setForcefully("login.version.game", id, false);
        ci.cancel();
    }
}
