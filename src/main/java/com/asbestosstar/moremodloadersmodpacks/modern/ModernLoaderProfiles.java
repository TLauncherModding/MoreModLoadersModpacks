package com.asbestosstar.moremodloadersmodpacks.modern;

import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;
import org.tlauncher.modpack.domain.client.GameVersionDTO;
import org.tlauncher.modpack.domain.client.share.NameIdDTO;
import org.tlauncher.tlauncher.managers.ModpackManager;
import org.tlauncher.tlauncher.rmo.TLauncher;

/** Uses stock TL Mods profiles, including NeoForge's prepatched runtime entries. */
public final class ModernLoaderProfiles {
    private static final Pattern GAME = Pattern.compile("([1-9][0-9]{0,3})\\.([0-9]{1,4})(?:\\.([0-9]{1,4}))?");
    private static final Pattern ID = Pattern.compile("[A-Za-z0-9][A-Za-z0-9_.+-]{0,159}");
    private static final String OWNER = "moreModLoadersSharedProfile";

    private ModernLoaderProfiles() {}

    public enum Loader {
        QUILT(4L, "Quilt"), NEOFORGE(5L, "NeoForge");

        private final long stockId;
        private final String stockName;

        Loader(long stockId, String stockName) {
            this.stockId = stockId;
            this.stockName = stockName;
        }

        public String label() {
            return stockName;
        }

        public String sharedId(String game) {
            return name().toLowerCase(java.util.Locale.ROOT) + "_" + game;
        }

        public String sharedGame(String id) {
            if (id == null) return null;
            String prefix = sharedId("");
            if (!id.startsWith(prefix)) {
                prefix = "moreloaders-" + prefix;
                if (!id.startsWith(prefix)) return null;
            }
            String game = id.substring(prefix.length());
            return supports(game) ? game : null;
        }

        boolean supports(String game) {
            if (game == null) return false;
            var match = GAME.matcher(game);
            if (!match.matches()) return false;
            if (this == NEOFORGE) return true;
            int major = Integer.parseInt(match.group(1));
            int minor = Integer.parseInt(match.group(2));
            int patch = match.group(3) == null ? 0 : Integer.parseInt(match.group(3));
            return major > 1 || minor > 19 || minor == 19 && patch > 4;
        }
    }

    /** Network I/O: run on the catalog worker, never on the Swing EDT. */
    public static List<String> supportedGames(Loader loader) throws IOException {
        ModpackManager manager = manager();
        return games(manager, type(manager, loader)).stream().map(GameVersionDTO::getName)
                .filter(loader::supports).distinct().toList();
    }

    /** Writes one inherited profile; never invokes an installer or downloads runtime files. */
    public static synchronized void ensureSharedProfile(Path root, Loader loader, String game, String id) throws IOException {
        if (!loader.supports(game) || id == null || !ID.matcher(id).matches() || id.equals(game)) {
            throw new IOException("Invalid shared " + loader.stockName + " profile: " + id + " for " + game);
        }
        Path versions = root.resolve("versions");
        Path directory = versions.resolve(id);
        if (Files.isSymbolicLink(versions) || Files.isSymbolicLink(directory)) {
            throw new IOException("Refusing a symlinked shared profile path: " + id);
        }
        Path metadata = directory.resolve(id + ".json");
        if (Files.exists(metadata, LinkOption.NOFOLLOW_LINKS)) {
            if (Files.isRegularFile(metadata, LinkOption.NOFOLLOW_LINKS)) {
                try {
                    JsonObject existing = JsonParser.parseString(Files.readString(metadata)).getAsJsonObject();
                    if (loader.name().equals(string(existing, OWNER)) && id.equals(string(existing, "id"))
                            && game.equals(string(existing, "inheritsFrom"))) return;
                } catch (JsonParseException | IllegalStateException ignored) {
                    // Unrecognized existing files are never overwritten.
                }
            }
            throw new IOException("Refusing to replace an existing shared profile: " + id);
        }
        if (Files.exists(directory.resolve(id + ".jar"), LinkOption.NOFOLLOW_LINKS)
                || Files.exists(directory.resolve("TLauncherAdditional.json"), LinkOption.NOFOLLOW_LINKS)) {
            throw new IOException("Refusing to use existing shared profile files: " + id);
        }

        ModpackManager manager = manager();
        NameIdDTO type = type(manager, loader);
        GameVersionDTO version = games(manager, type).stream().filter(v -> game.equals(v.getName())).findFirst()
                .orElseThrow(() -> new IOException("No stock " + loader.stockName + " support for " + game));
        var builds = manager.getVersionsByGameVersionAndMinecraftVersionType(version.getId(), type);
        if (builds == null || builds.isEmpty() || builds.get(0) == null) {
            throw new IOException("No stock " + loader.stockName + " build for " + game);
        }
        var build = builds.get(0);
        NameIdDTO buildId = new NameIdDTO();
        buildId.setId(build.getId());
        buildId.setName(build.getName());
        var stock = manager.getCompleteVersion(type, buildId);
        if (stock == null || stock.getValue() == null) {
            throw new IOException("Missing stock " + loader.stockName + " profile for " + game);
        }
        JsonObject profile = sharedProfile(stock.getValue(), loader, game, id);
        Files.createDirectories(directory);
        Path staged = Files.createTempFile(directory, ".modern-loader-", ".tmp");
        try {
            Files.writeString(staged, profile.toString());
            Files.move(staged, metadata);
        } finally {
            Files.deleteIfExists(staged);
        }
    }

    static JsonObject sharedProfile(String stock, Loader loader, String game, String id) throws IOException {
        JsonObject profile;
        try {
            profile = JsonParser.parseString(stock).getAsJsonObject();
        } catch (JsonParseException | IllegalStateException e) {
            throw new IOException("Invalid stock " + loader.stockName + " profile", e);
        }
        if (!game.equals(string(profile, "inheritsFrom")) || string(profile, "mainClass").isBlank()
                || !profile.has("libraries") || !profile.get("libraries").isJsonArray()
                || profile.has("modpack")) {
            throw new IOException("Unexpected stock " + loader.stockName + " profile for " + game);
        }
        profile.addProperty("id", id);
        profile.addProperty("type", "modified");
        profile.addProperty(OWNER, loader.name());
        return profile;
    }

    private static String string(JsonObject object, String key) {
        var value = object.get(key);
        return value != null && value.isJsonPrimitive() && value.getAsJsonPrimitive().isString() ? value.getAsString() : "";
    }

    private static ModpackManager manager() throws IOException {
        if (TLauncher.getInjector() == null) throw new IOException("TLauncher services are not ready");
        return TLauncher.getInjector().getInstance(ModpackManager.class);
    }

    private static NameIdDTO type(ModpackManager manager, Loader loader) throws IOException {
        // Initializes the stock mirrors as well as the type and game catalogs without opening TL Mods.
        synchronized (manager) {
            manager.fillVersionTypesAndGameVersion();
        }
        var types = manager.getMinecraftVersionTypes();
        synchronized (types) {
            return types.stream().filter(t -> Long.valueOf(loader.stockId).equals(t.getId()))
                    .filter(t -> loader.stockName.equalsIgnoreCase(t.getName())).findFirst()
                    .orElseThrow(() -> new IOException("Stock " + loader.stockName + " is unavailable"));
        }
    }

    private static List<GameVersionDTO> games(ModpackManager manager, NameIdDTO type) throws IOException {
        var games = manager.getGameVersions().get(type);
        if (games == null) throw new IOException("Missing stock game list for " + type.getName());
        return games;
    }
}
