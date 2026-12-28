package com.asbestosstar.moremodloadersmodpacks.featurecreep;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

public final class FeatureCreepReleases {
    private static final String REPO = "FeatureCreepEAP/FeatureCreep";
    private static final String DOWNLOAD = "https://github.com/" + REPO + "/releases/download/";
    private static final Pattern INSTALLER = Pattern.compile("featurecreep-(\\d{1,9}(?:\\.\\d{1,9})?)-(\\d{2,9}\\.\\d{1,9}(?:\\.\\d{1,9})?)MC\\.fc(\\d{1,9})-vanilla-installer\\.jar");
    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    private static final long TTL = Duration.ofMinutes(30).toNanos();
    private static List<FeatureCreepVersions.Asset<Installer>> cached;
    private static long nextRefresh;

    private FeatureCreepReleases() {}

    public record Installer(URI url, String sha256) {}

    /** Call from a background thread. Retains the last successful listing on network errors. */
    public static synchronized List<FeatureCreepVersions.Asset<Installer>> list() throws IOException, InterruptedException {
        if (cached != null && System.nanoTime() - nextRefresh < 0) return cached;
        var result = new ArrayList<FeatureCreepVersions.Asset<Installer>>();
        try {
            for (int page = 1; page <= 5; page++) {
                var request = HttpRequest.newBuilder(URI.create("https://api.github.com/repos/" + REPO
                                + "/releases?per_page=100&page=" + page)).timeout(Duration.ofSeconds(20))
                        .header("Accept", "application/vnd.github+json").build();
                var response = HTTP.send(request, HttpResponse.BodyHandlers.ofString());
                if (response.statusCode() != 200) throw new IOException("FeatureCreep releases: HTTP " + response.statusCode());
                result.addAll(parse(response.body()));
                if (response.headers().firstValue("Link").orElse("").indexOf("rel=\"next\"") < 0) break;
            }
        } catch (IOException | RuntimeException e) {
            if (cached == null) throw new IOException("Could not read FeatureCreep releases", e);
            nextRefresh = System.nanoTime() + Duration.ofMinutes(2).toNanos();
            return cached;
        }
        cached = List.copyOf(result);
        nextRefresh = System.nanoTime() + TTL;
        return cached;
    }

    static List<FeatureCreepVersions.Asset<Installer>> parse(String body) {
        var result = new ArrayList<FeatureCreepVersions.Asset<Installer>>();
        for (var element : JsonParser.parseString(body).getAsJsonArray()) {
            if (!element.isJsonObject()) continue;
            var release = element.getAsJsonObject();
            if (!explicitlyFalse(release.get("draft")) || !explicitlyFalse(release.get("prerelease"))) continue;
            var tag = text(release, "tag_name");
            var version = tag.startsWith("v") ? tag.substring(1) : tag;
            if (!FeatureCreepVersions.isEsr(version)) continue;
            var assets = release.get("assets");
            if (assets == null || !assets.isJsonArray()) continue;
            for (var item : assets.getAsJsonArray()) {
                if (!item.isJsonObject()) continue;
                var asset = item.getAsJsonObject();
                var name = text(asset, "name");
                var match = INSTALLER.matcher(name);
                if (!match.matches() || !match.group(1).equals(version)
                        || !version.split("\\.", 2)[0].equals(match.group(3))) continue;
                var url = DOWNLOAD + tag + "/" + name;
                if (!url.equals(text(asset, "browser_download_url"))) continue;
                var digest = text(asset, "digest");
                if (!digest.isEmpty() && !digest.matches("sha256:[0-9a-fA-F]{64}")) continue;
                result.add(new FeatureCreepVersions.Asset<>(match.group(2), version,
                        new Installer(URI.create(url), digest.isEmpty() ? null : digest.substring(7))));
            }
        }
        return List.copyOf(result);
    }

    private static boolean explicitlyFalse(JsonElement value) {
        return value != null && value.isJsonPrimitive() && value.getAsJsonPrimitive().isBoolean() && !value.getAsBoolean();
    }

    private static String text(JsonObject object, String key) {
        var value = object.get(key);
        return value != null && value.isJsonPrimitive() && value.getAsJsonPrimitive().isString() ? value.getAsString() : "";
    }
}
