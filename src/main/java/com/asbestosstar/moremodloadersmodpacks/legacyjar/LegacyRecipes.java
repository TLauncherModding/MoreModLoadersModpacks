package com.asbestosstar.moremodloadersmodpacks.legacyjar;

import java.util.List;
import java.util.Map;

/** Exact client recipes: game IDs are Mojang IDs, not archive display names. */
public final class LegacyRecipes {
    public enum Loader {
        FORGE("forge", "Forge", -17301),
        MODLOADER("risugamimodloader", "Risugami's ModLoader", -17302),
        MODLOADER_MP("risugamimodloadermp", "Risugami's ModLoader + ModLoaderMP", -17303),
        LITELOADER("liteloader", "LiteLoader", -112201);

        public final String id, label;
        public final long dtoId;
        Loader(String id, String label, long dtoId) {
            this.id = id;
            this.label = label;
            this.dtoId = dtoId;
        }
    }

    record Archive(String url, String sha256, boolean mediaFire) {}
    record Recipe(String build, List<Archive> layers) {}

    private static Archive mcarchive(String digest, String name) {
        return new Archive("https://b2.mcarchive.net/file/mcarchive/" + digest + "/" + name, digest, false);
    }

    private static Archive mediaFire(String id, String digest) {
        return new Archive("https://www.mediafire.com/file/" + id, digest, true);
    }

    private static Archive forge(String version, String digest) {
        return new Archive("https://master.dl.sourceforge.net/project/minecraftforge/" + version
                + "/minecraftforge-client-" + version + ".zip", digest, false);
    }

    private static final Map<String, Archive> ML = Map.ofEntries(
            Map.entry("b1.7.3", mediaFire("vb5bq3aoitdkgx8", "78bc1107a2ae78334d1086c7f372601c141b53345f23ce73931ef318df5cf83e")),
            Map.entry("b1.8.1", mcarchive("4135de0b0fddf6f9b39761a5261b82dae278b311237ec1cd936911b0b133919e", "ModLoader%20B1.8.1.zip")),
            Map.entry("1.0", mediaFire("1uu3d2bx2v42nkt", "0abd012bcfd536522d50ac642080d6164cd6cdc22629386a0e8e1fafa2e7cd99")),
            Map.entry("1.1", mediaFire("wby6ddco9velug4", "b56d925adc210773e4b2390f8189e16456910da4bcd4276b492bb382ea04f079")),
            Map.entry("1.2.3", mediaFire("t93tjpkjae5u7if", "3d3fbbd5cefe409c9c7328a57c4cd854e72d7a6dce6e829e2120c0ad5e1a5f63")),
            Map.entry("1.2.4", mediaFire("rgzgdnjm3ozlnsb", "0f9bb79149f95061bee539a3120d820043e84ed8747e9ca98756fc34e40b7d7d")),
            Map.entry("1.2.5", mcarchive("219370a86a15bfef8ff91f51fdd151e99391b771759183b19f72197452a28b79", "ModLoader%201.2.5.zip")),
            Map.entry("b1.7.2", mediaFire("gnjqdkd299lss5b", "2b4e0e19b817a464ef32042a12f3ba1d8e4db25a01a1bb19efe8a5d9713a003c")),
            Map.entry("b1.6.6", mediaFire("dvkr5dgb69dvlij", "15262e652abcf8b925909e867821575cf25a17bc8217dbc281a20ce166a3f6b9")),
            Map.entry("b1.6.5", mediaFire("aau7pashu45tz5s", "4d4ff139fca19feef2714a1cd00bd3a9d8007a1d9b76caf46259ae4310262417")),
            Map.entry("b1.6.4", mediaFire("ejdedk9pjvh9241", "fffb3f021b3bc5a0017e24d98786df63434f36f8a009553a2e410666156207e6")),
            Map.entry("b1.5_01", mediaFire("wsut15a277d22is", "c20df06b803903de5f7768107c27c80bbdbeb896003a93391432cf29bb7110cd")),
            Map.entry("b1.4_01", mediaFire("6dg1bcw92s93r9a", "a1fdf3b4698bfe1d29c8b9ec9f40905d9b436f19d9d630b4ace6b133cbf3560f")),
            Map.entry("b1.4", mediaFire("cbre8lxlypwkdua", "d0c691d6cd99b98fb179e9affe090bc7957949bd0fe4027a7bb38e175652b676")),
            Map.entry("b1.3_01", mediaFire("ln8luh8wqfc5cb2", "b628f9fa608888f4d3c47c360a9c40c5b7a32eba52e9679f717f613548edc2c0")),
            Map.entry("b1.2_02", mediaFire("oi4z244kipxlnq2", "c5b3a4d72da03fcee9f8359c4c37f79f8a574d8b5987a849c35cbd4f79c9a87b")),
            Map.entry("1.6.2", mcarchive("0b14f5e261c9862989aa74313b59188cce10bea6724bae31130ce1e8e6a1c060", "ModLoader%201.6.2.zip")),
            Map.entry("1.6.1", mcarchive("95fc5afdd9cc14d85cb41225fb689d7994f5994287ed9595e192026c06e7b536", "ModLoader%201.6.1.zip")),
            Map.entry("1.5.2", mcarchive("0c355696c2f3ba405bb1f0f845dc51a6613c121eac25a6c7bc9d8046f2c941df", "ModLoader%201.5.2.zip")),
            Map.entry("1.5.1", mcarchive("af7d7bca70b8bc08c75e96ec90a25432682dfc825aa4fe35485dcb390b1f7014", "ModLoader%201.5.1.zip")),
            Map.entry("1.5", mcarchive("597d4d437a250986da84a9c7aee3ea653739608caf1d4a208f2006d8cbdfbc3d", "ModLoader%201.5.zip")),
            Map.entry("1.4.7", mcarchive("685ead73c19531cf24062c7536737663421ed4170cfa582baddbbf6cba1544d2", "ModLoader%201.4.7.zip")),
            Map.entry("1.4.6", mcarchive("f69b1f99b76c23cc1e076197375996e3b79feb369952ac692630f7b063709d5f", "ModLoader%201.4.6.zip")),
            Map.entry("1.4.5", mcarchive("885b62bde6231b04d0189a06b082edfa48ea1474f22a5502ab40288563036b42", "ModLoader%201.4.5.zip")),
            Map.entry("1.4.4", mcarchive("7d39b6d5e41bcd77edabd0aca3b43a10861a65ee9c2f9b358cedf8382d69c14e", "ModLoader%201.4.4.zip")),
            Map.entry("1.4.2", mcarchive("861324b55c40e4af622e2a987c3c20ed4eb869ea89a004c93222058e394baec4", "ModLoader%201.4.2.zip")),
            Map.entry("1.3.2", mcarchive("01a28a0a3d05634ce8745d34738b0617ddb285ad1584fb668874892c61e489eb", "ModLoader%201.3.2.zip")),
            Map.entry("1.3.1", mcarchive("511881d7432cf740b753180a645ca6abb7cd63d09813e0089485c125d52c09a0", "ModLoader%201.3.1.zip")),
            Map.entry("a1.2.3_04", mcarchive("5c44c13470829c304a84823af4547362065f5252c070510eea2e5f4580ac09b2", "ModLoader%20A1.2.3_04.zip")));
    private static final Map<String, Archive> MP = Map.ofEntries(
            Map.entry("b1.7.3", mcarchive("7ce69ba6c3b023cdce5369a5628b21351389f4e1a496d50eab03a7afb7b168f6", "ModLoaderMP%201.7.3%20v1.zip")),
            Map.entry("b1.8.1", mcarchive("a08a5844da4ef7bf751a19359eb8cfd99dbaed846ecc4cd50386cf1668869377", "ModLoaderMp%201.8.1.zip")),
            Map.entry("1.0", mcarchive("9183a9fde186ca779c68d43f545e487e83ffe987cc7fea99d4aa17f253fd2cb9", "ModLoaderMp%201.0.0.zip")),
            Map.entry("1.1", mcarchive("dd6043d90ebee7bdcb054957bfbcc121a27d7b1c011badfdca9144526285661e", "ModLoaderMP%201.1%20v4.zip")),
            Map.entry("1.2.3", mcarchive("b6bc6d0a4fa21361429f39c2847fa47420e60d54263f9a4abc2fe74dea6814c8", "ModLoaderMP%201.2.3%20v3.zip")),
            Map.entry("1.2.4", mcarchive("30fc0c1b7dd9693c19fb419353bf9b0533d4d3248772ca93b6f5b78bbc70e5d6", "ModLoaderMP%201.2.4%20v1.zip")),
            Map.entry("1.2.5", mcarchive("493be83295687720978dda7ae449913e618605c711f3d1b508d3df4df2ec4962", "ModLoaderMP%201.2.5%20v1.zip")),
            Map.entry("1.3.1", mcarchive("9928800eb8ff19e41629b6815e011952f0992da4c73f6bbe255309ee5541d864", "ModLoaderMP%201.3.1%20v1.zip")),
            Map.entry("1.3.2", mcarchive("19418c4d28e740e89e9963419fc336012f3749767b5ffaa3c91f7e1d136ac6ac", "ModLoaderMP%201.3.2%20v1.zip")),
            Map.entry("b1.3_01", mcarchive("a917978be911f67fbaea6d762f6a90bf5ce9d8454eb093c4328d2fbc6c38a1ea", "ModLoaderMP%201.3_01%20v4.zip")),
            Map.entry("b1.5_01", mcarchive("f8b56e1cd44c248db7925e48c262a4f8daba717fb5934220341d332d724cd6ee", "ModLoaderMP%201.5_01%20v1.zip")),
            Map.entry("b1.6.5", mcarchive("d467113b36f084c039b0959e7032f7682860a3b4b3032f4af9c3f85dc290668d", "ModLoaderMP%201.6.5%20v1.zip")),
            Map.entry("b1.6.6", mcarchive("5be0ad55d0c24ff5bb1778904fcfbe2f11d551233af5081efa87e148aa2aaa43", "ModLoaderMP%201.6.6%20v4.zip")));
    private static final Map<String, Recipe> FORGE = Map.of(
            "b1.7.3", new Recipe("1.0.0", List.of(ML.get("b1.7.3"),
                    forge("1.0.0", "1a141c9d6b11e9118559d9ff411db424c2b2b7b492e496fca1aad52dd5e10992"))),
            "b1.8.1", new Recipe("1.1.2", List.of(ML.get("b1.8.1"), MP.get("b1.8.1"),
                    forge("1.1.2", "58348a41b62143e531677e3afc099e1cba0e4b06a76a10cc3c0c3a1c821e4b65"))),
            "1.0", new Recipe("1.2.5", List.of(ML.get("1.0"), MP.get("1.0"),
                    forge("1.2.5", "a4483b0121eb5ed7a4079774a33b4d8dd165472780f840539f7c6830a4cb7e38"))));

    private static final Map<String, Recipe> LITELOADER = Map.of(
            "1.3.2", new Recipe("1.3.2_00", List.of(new Archive(
                    "https://web.archive.org/web/20171025144140id_/http://dl.liteloader.com/redist/legacy/liteloader_1.3.2_00.zip",
                    "47bad9e2ec3752a1168e9b0cc4803b9701d4daf0e93f7185c06d887ddbf3d01d", false))),
            "1.4.7", new Recipe("1.4.7_00", List.of(new Archive(
                    "https://web.archive.org/web/20171025144131id_/http://dl.liteloader.com/redist/legacy/liteloader_1.4.7_00.zip",
                    "b91e16eaf92b15135e5d143002c045a1917180ba720c1abd7c4417c524da3e92", false))));

    private LegacyRecipes() {}

    public static Loader loader(String id) {
        if ("legacyforge".equals(id)) return Loader.FORGE;
        for (var loader : Loader.values()) if (loader.id.equals(id)) return loader;
        return null;
    }

    /** Native Forge DTOs must stay on the launcher’s stock resolver. */
    public static Loader instanceLoader(String id, Long dtoId) {
        Loader loader = loader(id);
        if (loader == Loader.FORGE && "forge".equals(id) && !Long.valueOf(loader.dtoId).equals(dtoId)) return null;
        return loader;
    }

    public static Loader instanceLoader(String id, Long typeId, Long buildId, String game) {
        if ("forge".equals(id) && Long.valueOf(Loader.FORGE.dtoId).equals(buildId)) {
            return supports(Loader.FORGE, game) ? Loader.FORGE : null;
        }
        return instanceLoader(id, typeId);
    }

    public static List<String> forgeGames() {
        return List.of("b1.7.3", "b1.8.1", "1.0");
    }

    public static List<String> games(Loader loader, Iterable<String> vanillaIds) {
        var games = new java.util.LinkedHashSet<String>();
        for (String game : vanillaIds) if (recipe(loader, game) != null) games.add(game);
        return List.copyOf(games);
    }

    public static boolean supports(Loader loader, String game) {
        return loader != null && game != null && recipe(loader, game) != null;
    }

    public static String sharedId(Loader loader, String game) {
        if (!supports(loader, game)) throw new IllegalArgumentException("Unsupported legacy loader game: " + game);
        return sharedPrefix(loader) + game;
    }

    public static Loader sharedLoader(String id) {
        if (id == null) return null;
        for (var loader : Loader.values()) {
            String prefix = sharedPrefix(loader);
            if (id.startsWith(prefix) && supports(loader, id.substring(prefix.length()))) return loader;
        }
        // Existing shared profiles retain their old IDs; new profiles use forge-.
        if (id.startsWith("legacyforge-") && supports(Loader.FORGE, id.substring("legacyforge-".length()))) return Loader.FORGE;
        return null;
    }

    private static String sharedPrefix(Loader loader) {
        return loader.id + "-";
    }

    public static String sharedGame(Loader loader, String id) {
        if (loader == null || sharedLoader(id) != loader) return null;
        String prefix = loader == Loader.FORGE && id.startsWith("legacyforge-") ? "legacyforge-" : sharedPrefix(loader);
        return id.substring(prefix.length());
    }

    public static String build(Loader loader, String game) {
        var recipe = recipe(loader, game);
        if (recipe == null) throw new IllegalArgumentException("Unsupported " + loader.label + " game: " + game);
        return recipe.build();
    }

    static Recipe recipe(Loader loader, String game) {
        return switch (loader) {
            case FORGE -> FORGE.get(game);
            case LITELOADER -> LITELOADER.get(game);
            case MODLOADER -> ML.containsKey(game) ? new Recipe("Pinned for " + game, List.of(ML.get(game))) : null;
            case MODLOADER_MP -> ML.containsKey(game) && MP.containsKey(game) ? new Recipe("Pinned for " + game, List.of(ML.get(game), MP.get(game))) : null;
        };
    }
}
