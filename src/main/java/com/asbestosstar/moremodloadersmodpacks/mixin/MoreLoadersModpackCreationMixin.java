package com.asbestosstar.moremodloadersmodpacks.mixin;

import com.asbestosstar.moremodloadersmodpacks.api.LoaderRegistry;
import com.asbestosstar.moremodloadersmodpacks.api.RegisteredProfiles;
import com.asbestosstar.moremodloadersmodpacks.liteloader.LiteLoaderProfiles;
import com.asbestosstar.moremodloadersmodpacks.osirus.OsirusProfiles;
import com.asbestosstar.moremodloadersmodpacks.legacyjar.LegacyRecipes;
import com.asbestosstar.moremodloadersmodpacks.wloader.WLoaderProfiles;
import com.asbestosstar.moremodloadersmodpacks.m3l.M3LProfiles;
import com.asbestosstar.moremodloadersmodpacks.plexus.PlexusProfiles;
import com.asbestosstar.moremodloadersmodpacks.featurecreep.FeatureCreepProfiles;
import com.asbestosstar.moremodloadersmodpacks.featurecreep.FeatureCreepVersions;
import com.asbestosstar.moremodloadersmodpacks.nilloader.NilLoaderProfiles;
import com.asbestosstar.moremodloadersmodpacks.rift.RiftProfiles;
import com.asbestosstar.moremodloadersmodpacks.rift.RiftVersions;
import java.io.IOException;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import javax.swing.DefaultComboBoxModel;
import javax.swing.JComboBox;
import javax.swing.SwingUtilities;
import net.minecraft.launcher.updater.VersionSyncInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.tlauncher.modpack.domain.client.GameVersionDTO;
import org.tlauncher.modpack.domain.client.share.MinecraftVersionDTO;
import org.tlauncher.modpack.domain.client.share.NameIdDTO;
import org.tlauncher.tlauncher.rmo.TLauncher;
import org.tlauncher.tlauncher.ui.editor.EditorCheckBox;
import org.tlauncher.tlauncher.ui.loc.UpdaterFullButton;
import org.tlauncher.tlauncher.ui.modpack.ModpackCreation;
import org.tlauncher.util.U;

@Mixin(value = ModpackCreation.class, remap = false)
public abstract class MoreLoadersModpackCreationMixin {
    @Shadow protected JComboBox<NameIdDTO> minecraftLoaderTypes;
    @Shadow protected JComboBox<GameVersionDTO> gameVersions;
    @Shadow protected JComboBox<MinecraftVersionDTO> versionNameValue;
    @Shadow protected UpdaterFullButton create;
    @Shadow protected EditorCheckBox tlskinCapeModBox;
    @Shadow protected EditorCheckBox optimizationFPSBox;

    @Unique private final java.util.Map<String, List<LoaderRegistry.GameVersion>> moreloaders$registeredGames = new java.util.HashMap<>();
    @Unique private final java.util.Set<GameVersionDTO> moreloaders$registeredRows = java.util.Collections.synchronizedSet(
            java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>()));
    @Unique private final java.util.Map<LegacyRecipes.Loader, List<GameVersionDTO>> moreloaders$legacyGames = new java.util.EnumMap<>(LegacyRecipes.Loader.class);
    @Unique private final java.util.Map<LiteLoaderProfiles.Loader, List<GameVersionDTO>> moreloaders$liteGames = new java.util.EnumMap<>(LiteLoaderProfiles.Loader.class);
    @Unique private volatile java.util.Map<String, String> moreloaders$featureCreepBuilds = java.util.Map.of();
    @Unique private List<GameVersionDTO> moreloaders$featureCreepGames = List.of();
    @Unique private List<GameVersionDTO> moreloaders$osirusGames = List.of();
    @Unique private List<GameVersionDTO> moreloaders$nilGames = List.of();
    @Unique private List<GameVersionDTO> moreloaders$wloaderGames = List.of();
    @Unique private List<GameVersionDTO> moreloaders$riftGames = List.of();
    @Unique private volatile String moreloaders$plexusBuild;
    @Unique private List<GameVersionDTO> moreloaders$plexusGames = List.of();
    @Unique private List<GameVersionDTO> moreloaders$m3lGames = List.of();
    @Unique private static final long moreloaders$M3L_DTO_ID = -10803L;
    @Unique private static final long moreloaders$RIFT_DTO_ID = -11302L;

    @Inject(method = "addListener", at = @At("TAIL"))
    private void moreloaders$discover(CallbackInfo ci) {
        var loaderRenderer = minecraftLoaderTypes.getRenderer();
        minecraftLoaderTypes.setRenderer((list, loader, index, selected, focus) -> {
            var component = loaderRenderer.getListCellRendererComponent(list, loader, index, selected, focus);
            String name = com.asbestosstar.moremodloadersmodpacks.ui.MoreLoadersLoaderLabels.label(loader);
            if (name != null && component instanceof javax.swing.JLabel label) label.setText(name);
            return component;
        });
        var buildRenderer = versionNameValue.getRenderer();
        versionNameValue.setRenderer((list, build, index, selected, focus) -> {
            var component = buildRenderer.getListCellRendererComponent(list, build, index, selected, focus);
            if (build != null && build.getId() != null && build.getId() < 0 && build.getName() != null
                    && component instanceof javax.swing.JLabel label) label.setText(build.getName());
            return component;
        });
        var gameRenderer = gameVersions.getRenderer();
        gameVersions.setRenderer((list, game, index, selected, focus) -> {
            var component = gameRenderer.getListCellRendererComponent(list, game, index, selected, focus);
            if (game != null && game.getId() != null && game.getId() < 0 && component instanceof javax.swing.JLabel label) {
                label.setText(game.getName());
            }
            return component;
        });
        var versionManager = TLauncher.getInstance().getVersionManager();
        long nextProviderId = Long.MIN_VALUE;
        for (var provider : LoaderRegistry.registeredLoaders()) {
            long providerId = nextProviderId++;
            CompletableFuture.runAsync(() -> {
                try {
                    var vanilla = NilLoaderProfiles.catalog(versionManager.getVersions(null, false));
                    var games = RegisteredProfiles.discover(provider, vanilla);
                    if (!games.isEmpty()) SwingUtilities.invokeLater(() -> {
                        moreloaders$registeredGames.put(provider.id(), games);
                        var type = new NameIdDTO();
                        type.setName(provider.id());
                        type.setId(providerId);
                        minecraftLoaderTypes.addItem(type);
                    });
                } catch (IOException | RuntimeException e) {
                    U.log("Could not list TL Mods versions for " + provider.id(), e);
                }
            });
        }
        CompletableFuture.runAsync(() -> {
            try {
                var plexus = PlexusProfiles.catalog(org.tlauncher.util.MinecraftUtil.buildWorkingPath());
                moreloaders$plexusBuild = plexus.version();
                moreloaders$publish(PlexusProfiles.LOADER_ID, PlexusProfiles.DTO_ID,
                        NilLoaderProfiles.catalog(versionManager.getVersions(null, false)).stream().filter(plexus.games()::contains).toList());
            } catch (IOException | RuntimeException e) {
                U.log("Could not list Plexus versions for TL Mods", e);
            }
        });
        CompletableFuture.runAsync(() -> {
            try {
                var catalog = versionManager.getVersions(null, false);
                moreloaders$publish(NilLoaderProfiles.LOADER_ID, NilLoaderProfiles.DTO_ID, NilLoaderProfiles.catalog(catalog));
                moreloaders$publish(WLoaderProfiles.LOADER_ID, WLoaderProfiles.DTO_ID, WLoaderProfiles.catalog(catalog));
                var vanilla = NilLoaderProfiles.catalog(catalog);
                moreloaders$publish(OsirusProfiles.LOADER_ID, OsirusProfiles.DTO_ID, OsirusProfiles.catalog(vanilla));
                for (var loader : LiteLoaderProfiles.Loader.values()) {
                    moreloaders$publish(loader.id, loader.dtoId, LiteLoaderProfiles.catalog(loader, vanilla));
                }
                for (var loader : LegacyRecipes.Loader.values()) {
                    if (loader == LegacyRecipes.Loader.LITELOADER) continue;
                    if (loader != LegacyRecipes.Loader.FORGE) moreloaders$publish(loader.id, loader.dtoId, LegacyRecipes.games(loader, vanilla));
                }
                var ids = catalog.stream().map(VersionSyncInfo::getID).toList();
                moreloaders$publish(RiftVersions.LOADER_ID, moreloaders$RIFT_DTO_ID,
                        RiftVersions.availableMinecraftVersions(ids));
                moreloaders$publish(M3LProfiles.LOADER_ID, moreloaders$M3L_DTO_ID,
                        ids.stream().filter(M3LProfiles::supportsMinecraft).distinct().toList());
                var releases = FeatureCreepProfiles.releases();
                var builds = new java.util.LinkedHashMap<String, String>();
                for (String id : ids) {
                    FeatureCreepVersions.select(id, releases).ifPresent(asset -> builds.put(id, asset.loaderVersion()));
                }
                moreloaders$featureCreepBuilds = java.util.Map.copyOf(builds);
                moreloaders$publish(FeatureCreepProfiles.LOADER_ID, -2601L, List.copyOf(builds.keySet()));
            } catch (IOException | RuntimeException e) {
                U.log("Could not list FeatureCreep versions for TL Mods", e);
            }
        });
    }

    @Unique
    private void moreloaders$publish(String id, long dtoId, List<String> versions) {
        if (versions.isEmpty()) return;
        var games = versions.stream().map(version -> {
            var game = new GameVersionDTO();
            game.setId(dtoId);
            game.setName(version);
            return game;
        }).toList();
        SwingUtilities.invokeLater(() -> {
            var legacy = LegacyRecipes.loader(id);
            var lite = LiteLoaderProfiles.loader(id);
            if (lite != null) moreloaders$liteGames.put(lite, games);
            else if (legacy != null) moreloaders$legacyGames.put(legacy, games);
            else if (RiftVersions.LOADER_ID.equals(id)) moreloaders$riftGames = games;
            else if (WLoaderProfiles.LOADER_ID.equals(id)) moreloaders$wloaderGames = games;
            else if (OsirusProfiles.LOADER_ID.equals(id)) moreloaders$osirusGames = games;
            else if (NilLoaderProfiles.LOADER_ID.equals(id)) moreloaders$nilGames = games;
            else if (M3LProfiles.LOADER_ID.equals(id)) moreloaders$m3lGames = games;
            else if (PlexusProfiles.LOADER_ID.equals(id)) moreloaders$plexusGames = games;
            else moreloaders$featureCreepGames = games;
            for (int i = 0; i < minecraftLoaderTypes.getItemCount(); i++) {
                if (id.equals(minecraftLoaderTypes.getItemAt(i).getName())) return;
            }
            var loader = new NameIdDTO();
            loader.setId(dtoId);
            loader.setName(id);
            minecraftLoaderTypes.addItem(loader);
        });
    }

    @Redirect(method = "getGameVersionsFields", at = @At(value = "INVOKE", target = "Ljava/util/Map;get(Ljava/lang/Object;)Ljava/lang/Object;"))
    private Object moreloaders$mergeForgeGames(java.util.Map<?, ?> catalog, Object key) {
        Object stock = catalog.get(key);
        if (!(key instanceof NameIdDTO type) || !"forge".equals(type.getName())) return stock;
        var games = new java.util.ArrayList<GameVersionDTO>();
        if (stock instanceof List<?> list) for (Object item : list) games.add((GameVersionDTO) item);
        for (String id : LegacyRecipes.forgeGames()) {
            if (games.stream().anyMatch(game -> id.equals(game.getName()))) continue;
            var game = new GameVersionDTO();
            game.setName(id);
            game.setId(LegacyRecipes.Loader.FORGE.dtoId);
            games.add(game);
        }
        return games;
    }

    @Unique
    private boolean moreloaders$historicalForge(GameVersionDTO game) {
        return game != null && moreloaders$selected("forge")
                && Long.valueOf(LegacyRecipes.Loader.FORGE.dtoId).equals(game.getId())
                && LegacyRecipes.supports(LegacyRecipes.Loader.FORGE, game.getName());
    }

    @Inject(method = "getGameVersionsFields", at = @At("HEAD"), cancellable = true)
    private void moreloaders$setGames(NameIdDTO loader, VersionSyncInfo previous, CallbackInfo ci) {
        if (loader == null) return;
        var registered = LoaderRegistry.find(loader.getName());
        if (registered != null) {
            var model = new DefaultComboBoxModel<GameVersionDTO>();
            long id = Long.MIN_VALUE;
            for (var entry : moreloaders$registeredGames.getOrDefault(registered.id(), List.of())) {
                var row = new GameVersionDTO();
                row.setId(id++);
                row.setName(entry.minecraft());
                moreloaders$registeredRows.add(row);
                model.addElement(row);
                if (previous != null && RegisteredProfiles.sharedId(registered, entry.minecraft()).equals(previous.getID())) {
                    model.setSelectedItem(row);
                }
            }
            gameVersions.setModel(model);
            moreloaders$setRegisteredBuild(registered, (GameVersionDTO) gameVersions.getSelectedItem());
            ci.cancel();
            return;
        }
        var lite = LiteLoaderProfiles.loader(loader.getName());
        if (lite != null) {
            var games = moreloaders$liteGames.getOrDefault(lite, List.of());
            gameVersions.setModel(new DefaultComboBoxModel<>(games.toArray(GameVersionDTO[]::new)));
            if (previous != null) for (var game : games) {
                if (LiteLoaderProfiles.sharedId(lite, game.getName()).equals(previous.getID())) {
                    gameVersions.setSelectedItem(game);
                    break;
                }
            }
            moreloaders$setLiteBuild(lite, (GameVersionDTO) gameVersions.getSelectedItem());
            tlskinCapeModBox.setSelected(false);
            optimizationFPSBox.setSelected(false);
            tlskinCapeModBox.setEnabled(false);
            optimizationFPSBox.setEnabled(false);
            ci.cancel();
            return;
        }
        var legacy = LegacyRecipes.instanceLoader(loader.getName(), loader.getId());
        if (legacy != null) {
            var games = moreloaders$legacyGames.getOrDefault(legacy, List.of());
            gameVersions.setModel(new DefaultComboBoxModel<>(games.toArray(GameVersionDTO[]::new)));
            if (previous != null) for (var game : games) {
                if (game.getName().equals(LegacyRecipes.sharedGame(legacy, previous.getID()))) {
                    gameVersions.setSelectedItem(game);
                    break;
                }
            }
            moreloaders$setLegacyBuild(legacy, (GameVersionDTO) gameVersions.getSelectedItem());
            tlskinCapeModBox.setSelected(false);
            optimizationFPSBox.setSelected(false);
            ci.cancel();
            return;
        }
        if (OsirusProfiles.LOADER_ID.equals(loader.getName())) {
            gameVersions.setModel(new DefaultComboBoxModel<>(moreloaders$osirusGames.toArray(GameVersionDTO[]::new)));
            if (previous != null) for (var game : moreloaders$osirusGames) {
                if ((OsirusProfiles.PREFIX + game.getName()).equals(previous.getID())) gameVersions.setSelectedItem(game);
            }
            moreloaders$setOsirusBuild((GameVersionDTO) gameVersions.getSelectedItem());
            tlskinCapeModBox.setSelected(false);
            optimizationFPSBox.setSelected(false);
            tlskinCapeModBox.setEnabled(false);
            optimizationFPSBox.setEnabled(false);
            ci.cancel();
            return;
        }
        boolean m3l = M3LProfiles.LOADER_ID.equals(loader.getName());
        boolean rift = RiftVersions.LOADER_ID.equals(loader.getName());
        boolean nil = NilLoaderProfiles.LOADER_ID.equals(loader.getName());
        boolean wloader = WLoaderProfiles.LOADER_ID.equals(loader.getName());
        boolean plexus = PlexusProfiles.LOADER_ID.equals(loader.getName());
        if (!m3l && !rift && !nil && !wloader && !plexus && !FeatureCreepProfiles.LOADER_ID.equals(loader.getName())) return;
        var games = m3l ? moreloaders$m3lGames : rift ? moreloaders$riftGames : wloader ? moreloaders$wloaderGames : nil ? moreloaders$nilGames : plexus ? moreloaders$plexusGames : moreloaders$featureCreepGames;
        gameVersions.setModel(new DefaultComboBoxModel<>(games.toArray(GameVersionDTO[]::new)));
        if ((rift || nil || wloader || plexus) && previous != null) {
            for (var game : games) {
                if ((rift ? RiftVersions.sharedVersionId(game.getName()) : plexus ? PlexusProfiles.PREFIX + game.getName() : wloader ? WLoaderProfiles.sharedVersionId(game.getName()) : NilLoaderProfiles.sharedVersionId(game.getName())).equals(previous.getID())) {
                    gameVersions.setSelectedItem(game);
                    break;
                }
            }
        }
        moreloaders$setBuild(m3l, rift, nil, wloader, plexus, (GameVersionDTO) gameVersions.getSelectedItem());
        tlskinCapeModBox.setSelected(false);
        optimizationFPSBox.setSelected(false);
        ci.cancel();
    }

    @Unique
    private void moreloaders$setBuild(boolean m3l, boolean rift, boolean nil, boolean wloader, boolean plexus, GameVersionDTO game) {
        var model = new DefaultComboBoxModel<MinecraftVersionDTO>();
        if (game != null) {
            var build = new MinecraftVersionDTO();
            build.setId(m3l ? moreloaders$M3L_DTO_ID : rift ? moreloaders$RIFT_DTO_ID : wloader ? WLoaderProfiles.DTO_ID : nil ? NilLoaderProfiles.DTO_ID : plexus ? PlexusProfiles.DTO_ID : -2601L);
            build.setName(m3l ? M3LProfiles.BUILD : rift ? RiftProfiles.pinnedVersion(game.getName()) : wloader ? WLoaderProfiles.BUILD : nil ? "Latest stable" : plexus ? moreloaders$plexusBuild : moreloaders$featureCreepBuilds.get(game.getName()));
            model.addElement(build);
        }
        versionNameValue.setModel(model);
        create.setEnabled(game != null);
    }

    @Unique
    private void moreloaders$setLiteBuild(LiteLoaderProfiles.Loader loader, GameVersionDTO game) {
        var model = new DefaultComboBoxModel<MinecraftVersionDTO>();
        boolean supported = game != null && LiteLoaderProfiles.supports(loader, game.getName());
        if (supported) {
            var build = new MinecraftVersionDTO();
            build.setId(loader.dtoId);
            build.setName(LiteLoaderProfiles.build(loader, game.getName()));
            model.addElement(build);
        }
        versionNameValue.setModel(model);
        create.setEnabled(supported);
    }

    @Unique
    private void moreloaders$setOsirusBuild(GameVersionDTO game) {
        var model = new DefaultComboBoxModel<MinecraftVersionDTO>();
        boolean supported = game != null && OsirusProfiles.supports(game.getName());
        if (supported) {
            var build = new MinecraftVersionDTO();
            build.setId(OsirusProfiles.DTO_ID);
            build.setName(OsirusProfiles.build(game.getName()));
            model.addElement(build);
        }
        versionNameValue.setModel(model);
        create.setEnabled(supported);
    }

    @Unique
    private void moreloaders$setLegacyBuild(LegacyRecipes.Loader loader, GameVersionDTO game) {
        var model = new DefaultComboBoxModel<MinecraftVersionDTO>();
        boolean supported = game != null && LegacyRecipes.supports(loader, game.getName());
        if (supported) {
            var build = new MinecraftVersionDTO();
            build.setId(loader.dtoId);
            build.setName(LegacyRecipes.build(loader, game.getName()));
            model.addElement(build);
        }
        versionNameValue.setModel(model);
        create.setEnabled(supported);
    }

    @Unique
    private void moreloaders$setRegisteredBuild(LoaderRegistry.Loader provider, GameVersionDTO game) {
        var model = new DefaultComboBoxModel<MinecraftVersionDTO>();
        long id = Long.MIN_VALUE;
        for (var entry : moreloaders$registeredGames.getOrDefault(provider.id(), List.of())) {
            if (game == null || !entry.minecraft().equals(game.getName())) continue;
            for (String name : entry.builds()) {
                var build = new MinecraftVersionDTO();
                build.setId(id++);
                build.setName(name);
                model.addElement(build);
            }
            break;
        }
        versionNameValue.setModel(model);
        tlskinCapeModBox.setSelected(false);
        optimizationFPSBox.setSelected(false);
        tlskinCapeModBox.setEnabled(false);
        optimizationFPSBox.setEnabled(false);
        create.setEnabled(model.getSize() > 0);
    }

    @Unique
    private LoaderRegistry.Loader moreloaders$selectedProvider() {
        return minecraftLoaderTypes.getSelectedItem() instanceof NameIdDTO type ? LoaderRegistry.find(type.getName()) : null;
    }

    @Unique
    private boolean moreloaders$selected(String id) {
        return minecraftLoaderTypes.getSelectedItem() instanceof NameIdDTO loader && id.equals(loader.getName());
    }

    @Unique
    private boolean moreloaders$skipCatalog(GameVersionDTO game) {
        if (moreloaders$selectedProvider() != null || game != null && moreloaders$registeredRows.contains(game)) return true;
        if (moreloaders$historicalForge(game)) return true;
        if (minecraftLoaderTypes.getSelectedItem() instanceof NameIdDTO type && LiteLoaderProfiles.loader(type.getName()) != null) return true;
        if (game != null && moreloaders$liteGames.values().stream().anyMatch(list -> list.stream().anyMatch(candidate -> candidate == game))) return true;
        if (minecraftLoaderTypes.getSelectedItem() instanceof NameIdDTO type && LegacyRecipes.instanceLoader(type.getName(), type.getId()) != null) return true;
        if (game != null && moreloaders$legacyGames.values().stream().anyMatch(list -> list.stream().anyMatch(candidate -> candidate == game))) return true;
        return moreloaders$selected(OsirusProfiles.LOADER_ID) || moreloaders$selected(M3LProfiles.LOADER_ID) || moreloaders$selected(WLoaderProfiles.LOADER_ID) || moreloaders$selected(NilLoaderProfiles.LOADER_ID) || moreloaders$selected(RiftVersions.LOADER_ID) || moreloaders$selected(PlexusProfiles.LOADER_ID) || moreloaders$selected(FeatureCreepProfiles.LOADER_ID)
                || (game != null
                && (moreloaders$featureCreepGames.stream().anyMatch(candidate -> candidate == game)
                || moreloaders$osirusGames.stream().anyMatch(candidate -> candidate == game)
                || moreloaders$wloaderGames.stream().anyMatch(candidate -> candidate == game)
                || moreloaders$nilGames.stream().anyMatch(candidate -> candidate == game)
                || moreloaders$m3lGames.stream().anyMatch(candidate -> candidate == game)
                || moreloaders$plexusGames.stream().anyMatch(candidate -> candidate == game)
                || moreloaders$riftGames.stream().anyMatch(candidate -> candidate == game)));
    }

    @Inject(method = "updateVersions", at = @At("HEAD"), cancellable = true)
    private void moreloaders$updateBuild(GameVersionDTO game, CallbackInfo ci) {
        if (!moreloaders$skipCatalog(game)) return;
        SwingUtilities.invokeLater(() -> {
            if (gameVersions.getSelectedItem() != game) return;
            var legacy = minecraftLoaderTypes.getSelectedItem() instanceof NameIdDTO type ? LegacyRecipes.instanceLoader(type.getName(), type.getId()) : null;
            var lite = minecraftLoaderTypes.getSelectedItem() instanceof NameIdDTO selected ? LiteLoaderProfiles.loader(selected.getName()) : null;
            var provider = moreloaders$selectedProvider();
            if (provider != null) moreloaders$setRegisteredBuild(provider, game);
            else if (lite != null) moreloaders$setLiteBuild(lite, game);
            else if (moreloaders$historicalForge(game)) {
                tlskinCapeModBox.setSelected(false);
                optimizationFPSBox.setSelected(false);
                tlskinCapeModBox.setEnabled(false);
                optimizationFPSBox.setEnabled(false);
                moreloaders$setLegacyBuild(LegacyRecipes.Loader.FORGE, game);
            } else if (legacy != null) moreloaders$setLegacyBuild(legacy, game);
            else if (moreloaders$selected(OsirusProfiles.LOADER_ID)) moreloaders$setOsirusBuild(game);
            else if (moreloaders$selected(RiftVersions.LOADER_ID)) moreloaders$setBuild(false, true, false, false, false, game);
            else if (moreloaders$selected(PlexusProfiles.LOADER_ID)) moreloaders$setBuild(false, false, false, false, true, game);
            else if (moreloaders$selected(M3LProfiles.LOADER_ID)) moreloaders$setBuild(true, false, false, false, false, game);
            else if (moreloaders$selected(NilLoaderProfiles.LOADER_ID)) moreloaders$setBuild(false, false, true, false, false, game);
            else if (moreloaders$selected(WLoaderProfiles.LOADER_ID)) moreloaders$setBuild(false, false, false, true, false, game);
            else if (moreloaders$selected(FeatureCreepProfiles.LOADER_ID)) moreloaders$setBuild(false, false, false, false, false, game);
        });
        ci.cancel();
    }

    @Inject(method = {"updateSkinBoxButton", "updateOptimizationButton"}, at = @At("HEAD"), cancellable = true)
    private void moreloaders$skipCatalogRequests(GameVersionDTO game, CallbackInfo ci) {
        if (moreloaders$skipCatalog(game)) ci.cancel();
    }
}
