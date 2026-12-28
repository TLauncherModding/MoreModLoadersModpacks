package com.asbestosstar.moremodloadersmodpacks.featurecreep;

import java.util.Collection;
import java.util.Comparator;
import java.util.Optional;
import java.util.regex.Pattern;

/** Shared release policy for both launcher layouts. */
public final class FeatureCreepVersions {
    public static final String LOADER_ID = "featurecreep";
    private static final Pattern GAME = Pattern.compile("(\\d{2,9})\\.(\\d{1,9})(?:\\.(\\d{1,9}))?");
    private static final Pattern LOADER = Pattern.compile("(\\d{1,9})(?:\\.(\\d{1,9}))?");

    private FeatureCreepVersions() {}

    public record Asset<T>(String minecraftVersion, String loaderVersion, T value) {}

    private record GameVersion(int year, int family, int patch) {
        static GameVersion parse(String text) {
            if (text == null) return null;
            var match = GAME.matcher(text);
            if (!match.matches()) return null;
            return new GameVersion(Integer.parseInt(match.group(1)), Integer.parseInt(match.group(2)),
                    match.group(3) == null ? 0 : Integer.parseInt(match.group(3)));
        }
    }

    private record LoaderVersion(int line, int maintenance) implements Comparable<LoaderVersion> {
        static LoaderVersion parseEsr(String text) {
            if (text == null) return null;
            var match = LOADER.matcher(text);
            if (!match.matches()) return null;
            int line = Integer.parseInt(match.group(1));
            if (line < 4 || (line - 4) % 8 != 0) return null;
            return new LoaderVersion(line, match.group(2) == null ? 0 : Integer.parseInt(match.group(2)));
        }

        @Override
        public int compareTo(LoaderVersion other) {
            int result = Integer.compare(line, other.line);
            return result == 0 ? Integer.compare(maintenance, other.maintenance) : result;
        }
    }

    private record Candidate<T>(Asset<T> asset, GameVersion game, LoaderVersion loader) {}

    public static boolean supportsMinecraft(String version) {
        GameVersion game = GameVersion.parse(version);
        return game != null && (game.year() > 26 || game.year() == 26 && game.family() >= 1);
    }

    public static boolean isEsr(String version) {
        return LoaderVersion.parseEsr(version) != null;
    }

    public static <T> Optional<Asset<T>> select(String minecraftVersion, Collection<Asset<T>> assets) {
        return select(minecraftVersion, assets, null);
    }

    /** When updating an installed ESR, never replace it with an older or equal release. */
    public static <T> Optional<Asset<T>> select(String minecraftVersion, Collection<Asset<T>> assets,
                                                String installedEsr) {
        if (!supportsMinecraft(minecraftVersion)) return Optional.empty();
        GameVersion requested = GameVersion.parse(minecraftVersion);
        LoaderVersion installed = LoaderVersion.parseEsr(installedEsr);
        if (installedEsr != null && installed == null) return Optional.empty();
        Comparator<Candidate<T>> preference = Comparator
                .comparing((Candidate<T> candidate) -> candidate.asset().minecraftVersion().equals(minecraftVersion))
                .thenComparing(Candidate::loader)
                .thenComparingInt(candidate -> -Math.abs(candidate.game().patch() - requested.patch()))
                .thenComparingInt(candidate -> candidate.game().patch());
        return assets.stream().map(asset -> new Candidate<>(asset, GameVersion.parse(asset.minecraftVersion()),
                        LoaderVersion.parseEsr(asset.loaderVersion())))
                .filter(candidate -> candidate.game() != null && candidate.loader() != null
                        && candidate.game().year() == requested.year() && candidate.game().family() == requested.family()
                        && (installed == null || candidate.loader().compareTo(installed) > 0))
                .max(preference).map(Candidate::asset);
    }
}
