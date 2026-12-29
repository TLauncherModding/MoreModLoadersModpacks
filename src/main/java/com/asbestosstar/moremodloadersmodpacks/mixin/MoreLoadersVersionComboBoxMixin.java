package com.asbestosstar.moremodloadersmodpacks.mixin;

import com.asbestosstar.moremodloadersmodpacks.liteloader.LiteLoaderProfiles;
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
import com.asbestosstar.moremodloadersmodpacks.api.LoaderRegistry;
import com.asbestosstar.moremodloadersmodpacks.api.RegisteredProfiles;
import com.asbestosstar.moremodloadersmodpacks.modern.ModernLoaderProfiles;
import com.google.gson.Gson;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.util.ArrayList;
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
import org.tlauncher.tlauncher.ui.swing.SimpleComboBoxModel;
import org.tlauncher.util.MinecraftUtil;
import org.tlauncher.util.U;

@Mixin(value = VersionComboBox.class, remap = false)
public abstract class MoreLoadersVersionComboBoxMixin {
    @Shadow public abstract VersionSyncInfo getVersion();
    @Shadow public abstract VersionManager getManager();
    @Shadow private volatile String selectedVersion;
    @Shadow @org.spongepowered.asm.mixin.Final private SimpleComboBoxModel<VersionSyncInfo> model;

    @Unique private final AtomicLong moreloaders$generation = new AtomicLong();
    @Unique private volatile VersionSyncInfo moreloaders$installed;
    @Unique private Runnable moreloaders$pendingCatalog;
    @Unique private boolean moreloaders$watchingPopup;
    @Unique private Object moreloaders$lastAutomaticSelection;

    @Redirect(method = "updateList", at = @At(value = "INVOKE", target = "Ljavax/swing/SwingUtilities;invokeLater(Ljava/lang/Runnable;)V"))
    private void moreloaders$discover(Runnable update, List<VersionSyncInfo> versions, String select) {
        long generation = moreloaders$generation.incrementAndGet();
        SwingUtilities.invokeLater(() -> {
            if (generation != moreloaders$generation.get()) return;
            String requested = select == null ? selectedVersion : select;
            if (versions == null) {
                // Keep the current catalog usable during background refreshes.
                if (model.getSize() == 0) {
                    update.run();
                    selectedVersion = requested;
                }
                return;
            }
            var initialSelection = model.getSelectedItem();
            moreloaders$lastAutomaticSelection = initialSelection;
            boolean visible = moreloaders$visible();
            CompletableFuture.runAsync(() -> moreloaders$prepare(generation, versions, requested, initialSelection, visible))
                    .exceptionally(error -> {
                        U.log("Could not prepare Versions catalog", error);
                        return null;
                    });
        });
    }

    @Unique
    private void moreloaders$prepare(long generation, List<VersionSyncInfo> versions,
            String requested, Object initialSelection, boolean visible) {
        if (generation != moreloaders$generation.get()) return;
        var vanilla = NilLoaderProfiles.catalog(getManager().getVersions(null, false));
        var games = new HashSet<>(vanilla);
        games.add("1.21.11");
        var rows = new ExtraVersionRows<VersionSyncInfo>(VersionSyncInfo::getID, row -> moreloaders$group(row, games),
                row -> row == null || row == VersionComboBox.MANAGE || row == VersionComboBox.LOADING
                        || row == VersionComboBox.EMPTY || row instanceof LatestVersionSyncInfo, vanilla);
        var stock = new ArrayList<VersionSyncInfo>(versions.size() + 1);
        stock.add(VersionComboBox.MANAGE);
        stock.addAll(versions);
        if (versions.isEmpty()) stock.add(VersionComboBox.EMPTY);
        var additions = new ArrayList<VersionSyncInfo>();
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
                moreloaders$add(additions, gson.fromJson(json, CompleteVersion.class));
            });
        }
        if (!visible) {
            moreloaders$queueCatalog(generation, rows.merge(stock, additions, stock.get(1), requested), initialSelection);
            return;
        }
        var catalog = versions.stream().map(VersionSyncInfo::getID).toList();
        for (String game : RiftVersions.availableMinecraftVersions(catalog)) {
            moreloaders$add(additions, moreloaders$descriptor(RiftVersions.sharedVersionId(game)));
        }
        if (catalog.stream().anyMatch(M3LProfiles::supportsMinecraft)) {
            moreloaders$add(additions, moreloaders$descriptor(M3LProfiles.SHARED_ID));
        }
        for (String game : OsirusProfiles.catalog(vanilla)) {
            moreloaders$add(additions, moreloaders$descriptor(OsirusProfiles.PREFIX + game));
        }
        for (String game : vanilla) {
            if (WLoaderProfiles.supportsMinecraft(game)) {
                moreloaders$add(additions, moreloaders$descriptor(WLoaderProfiles.sharedVersionId(game)));
            }
        }
        for (var loader : LiteLoaderProfiles.Loader.values()) {
            for (String game : LiteLoaderProfiles.catalog(loader, vanilla)) {
                moreloaders$add(additions, moreloaders$descriptor(LiteLoaderProfiles.sharedId(loader, game)));
            }
        }
        for (var loader : LegacyRecipes.Loader.values()) {
            if (loader == LegacyRecipes.Loader.LITELOADER) continue;
            for (String game : LegacyRecipes.games(loader, vanilla)) {
                moreloaders$add(additions, moreloaders$descriptor(LegacyRecipes.sharedId(loader, game)));
            }
        }
        for (String game : vanilla) {
            moreloaders$add(additions, moreloaders$descriptor(NilLoaderProfiles.sharedVersionId(game)));
        }
        moreloaders$queueCatalog(generation, rows.merge(stock, additions, stock.get(1), requested), initialSelection);
        var plexus = CompletableFuture.<List<VersionSyncInfo>>supplyAsync(() -> {
            var discovered = new ArrayList<VersionSyncInfo>();
            try {
                var supported = new HashSet<>(PlexusProfiles.catalog(MinecraftUtil.buildWorkingPath()).games());
                for (String game : vanilla) {
                    if (supported.contains(game)) moreloaders$add(discovered, moreloaders$descriptor(PlexusProfiles.PREFIX + game));
                }
            } catch (IOException | RuntimeException e) {
                U.log("Could not list Plexus releases", e);
            }
            return discovered;
        });
        var ids = catalog.stream().filter(FeatureCreepVersions::supportsMinecraft).toList();
        var featureCreep = CompletableFuture.<List<VersionSyncInfo>>supplyAsync(() -> {
            var discovered = new ArrayList<VersionSyncInfo>();
            if (ids.isEmpty()) return discovered;
            try {
                for (String game : FeatureCreepProfiles.availableMinecraftVersions(ids)) {
                    moreloaders$add(discovered, moreloaders$descriptor(FeatureCreepProfiles.sharedVersionId(game)));
                }
            } catch (IOException | RuntimeException e) {
                U.log("Could not list FeatureCreep releases", e);
            }
            return discovered;
        });
        var discoveries = new ArrayList<CompletableFuture<List<VersionSyncInfo>>>();
        discoveries.add(plexus);
        discoveries.add(featureCreep);
        for (var loader : ModernLoaderProfiles.Loader.values()) {
            discoveries.add(CompletableFuture.supplyAsync(() -> {
                try {
                    var supported = new HashSet<>(ModernLoaderProfiles.supportedGames(loader));
                    var stockIds = new HashSet<>(catalog);
                    return vanilla.stream().filter(supported::contains)
                            .filter(game -> !stockIds.contains(loader.label() + " " + game))
                            .map(game -> new VersionSyncInfo(null, moreloaders$descriptor(loader.sharedId(game)))).toList();
                } catch (IOException | RuntimeException e) {
                    U.log("Could not list " + loader.label() + " versions", e);
                    return List.of();
                }
            }));
        }
        for (var loader : LoaderRegistry.registeredLoaders()) {
            discoveries.add(CompletableFuture.supplyAsync(() -> {
                try {
                    return RegisteredProfiles.discover(loader, vanilla).stream()
                            .map(game -> new VersionSyncInfo(null,
                                    moreloaders$descriptor(RegisteredProfiles.sharedId(loader, game.minecraft())))).toList();
                } catch (IOException | RuntimeException e) {
                    U.log("Could not list " + loader.id() + " versions", e);
                    return List.of();
                }
            }));
        }
        // Publish each completed source without waiting for an unrelated slow provider.
        var discoveredRows = new java.util.LinkedHashMap<Integer, List<VersionSyncInfo>>();
        for (int i = 0; i < discoveries.size(); i++) {
            int order = i;
            discoveries.get(i).thenAcceptAsync(found -> {
                if (found.isEmpty()) return;
                synchronized (discoveredRows) {
                    if (generation != moreloaders$generation.get()) return;
                    discoveredRows.put(order, found);
                    var all = new ArrayList<>(additions);
                    for (int source = 0; source < discoveries.size(); source++) {
                        all.addAll(discoveredRows.getOrDefault(source, List.of()));
                    }
                    moreloaders$queueCatalog(generation, rows.merge(stock, all, stock.get(1), requested), initialSelection);
                }
            });
        }
    }

    @Unique
    private void moreloaders$queueCatalog(long generation, ExtraVersionRows.Batch<VersionSyncInfo> batch,
            Object initialSelection) {
        SwingUtilities.invokeLater(() -> {
            if (generation != moreloaders$generation.get()) return;
            var combo = (VersionComboBox) (Object) this;
            if (!moreloaders$watchingPopup) {
                com.asbestosstar.moremodloadersmodpacks.ui.PopupCloseListener.install(combo, this::moreloaders$flushCatalog);
                moreloaders$watchingPopup = true;
            }
            moreloaders$pendingCatalog = () -> {
                if (generation != moreloaders$generation.get()) return;
                Object current = model.getSelectedItem();
                boolean changed = current != initialSelection && current != moreloaders$lastAutomaticSelection;
                VersionSyncInfo selection = batch.selection();
                if (changed && current instanceof VersionSyncInfo selected) {
                    for (VersionSyncInfo row : batch.rows()) {
                        if (row == selected || (!(row instanceof LatestVersionSyncInfo)
                                && java.util.Objects.equals(row.getID(), selected.getID()))) {
                            selection = row;
                            break;
                        }
                    }
                }
                moreloaders$publish(new ExtraVersionRows.Batch<>(batch.rows(), selection));
                if (!changed) moreloaders$lastAutomaticSelection = model.getSelectedItem();
            };
            moreloaders$flushCatalog();
        });
    }

    @Unique
    private void moreloaders$flushCatalog() {
        if (moreloaders$pendingCatalog == null || ((VersionComboBox) (Object) this).isPopupVisible()) return;
        Runnable update = moreloaders$pendingCatalog;
        moreloaders$pendingCatalog = null;
        update.run();
    }

    @Unique
    private void moreloaders$publish(ExtraVersionRows.Batch<VersionSyncInfo> batch) {
        model.removeAllElements();
        model.addElements(batch.rows());
        model.setSelectedItem(batch.selection());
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
    private static void moreloaders$add(List<VersionSyncInfo> rows, CompleteVersion descriptor) {
        rows.add(new VersionSyncInfo(null, descriptor));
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
        var external = RegisteredProfiles.identify(id);
        ModernLoaderProfiles.Loader modern = null;
        String modernGame = null;
        for (var loader : ModernLoaderProfiles.Loader.values()) {
            modernGame = loader.sharedGame(id);
            if (modernGame != null) {
                modern = loader;
                break;
            }
        }
        boolean builtInLegacy = external == null && modern == null;
        boolean alternate = OsirusProfiles.UNOBFUSCATED.equals(id);
        boolean osirus = id.startsWith(OsirusProfiles.PREFIX) && OsirusProfiles.supports(id.substring(OsirusProfiles.PREFIX.length()));
        var lite = LiteLoaderProfiles.sharedLoader(id);
        var legacy = LegacyRecipes.sharedLoader(id);
        boolean m3l = M3LProfiles.SHARED_ID.equals(id);
        boolean rift = id.startsWith(RiftVersions.PREFIX);
        boolean nil = id.startsWith(NilLoaderProfiles.PREFIX);
        boolean wloader = id.startsWith(WLoaderProfiles.PREFIX);
        boolean plexus = id.startsWith(PlexusProfiles.PREFIX);
        if (builtInLegacy && !alternate && !osirus && lite == null && legacy == null && !m3l && !rift && !nil && !wloader && !plexus && !id.startsWith(FeatureCreepInstall.PREFIX)) return;
        String prefix = osirus ? OsirusProfiles.PREFIX : rift ? RiftVersions.PREFIX : nil ? NilLoaderProfiles.PREFIX : wloader ? WLoaderProfiles.PREFIX : plexus ? PlexusProfiles.PREFIX : FeatureCreepInstall.PREFIX;
        String game = !builtInLegacy ? null : alternate ? id : lite != null ? LiteLoaderProfiles.sharedGame(lite, id) : legacy != null ? LegacyRecipes.sharedGame(legacy, id) : m3l ? M3LProfiles.GAME : id.substring(prefix.length());
        if (builtInLegacy && !alternate && !osirus && lite == null && legacy == null && !m3l && !(rift ? RiftVersions.supportsMinecraft(game) : nil ? NilLoaderProfiles.supportsMinecraft(game)
                : wloader ? WLoaderProfiles.supportsMinecraft(game) : plexus ? PlexusProfiles.validGame(game) : FeatureCreepVersions.supportsMinecraft(game))) return;
        try {
            var root = MinecraftUtil.getWorkingDirectory().toPath();
            if (external != null) RegisteredProfiles.ensureSharedProfile(root, external, id);
            else if (modern != null) ModernLoaderProfiles.ensureSharedProfile(root, modern, modernGame, id);
            else if (alternate || osirus) OsirusProfiles.ensureSharedProfile(root, game, osirus);
            else if (lite != null) LiteLoaderProfiles.ensureSharedProfile(root, lite, game);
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
