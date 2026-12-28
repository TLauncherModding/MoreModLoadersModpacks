package com.asbestosstar.moremodloadersmodpacks.featurecreep;

import java.util.List;

public final class FeatureCreepVersionsTest {
    public static void main(String[] args) throws Exception {
        FeatureCreepInstallTest.run();
        var exact = new FeatureCreepVersions.Asset<>("26.1.2", "12.4", "exact");
        var upper = new FeatureCreepVersions.Asset<>("26.1.3", "20", "upper");
        var lower = new FeatureCreepVersions.Asset<>("26.1.1", "12", "lower");
        var other = new FeatureCreepVersions.Asset<>("26.2", "28", "other family");
        var nightly = new FeatureCreepVersions.Asset<>("26.1.2", "21", "nightly");
        var assets = List.of(exact, upper, lower, other, nightly);
        check(FeatureCreepVersions.select("26.1.2", assets).orElseThrow().equals(exact), "exact before newer fallback");
        check(FeatureCreepVersions.select("26.1.2", assets, "12.4").orElseThrow().equals(upper), "update to newer compatible ESR");
        check(FeatureCreepVersions.select("26.1.4", assets).orElseThrow().equals(upper), "lower patch fallback");
        check(FeatureCreepVersions.select("26.1", List.of(lower, other)).orElseThrow().equals(lower), "upper patch fallback");
        check(FeatureCreepVersions.select("26.1.2", assets, "20").isEmpty(), "no downgrade or cross-family update");
        check(FeatureCreepVersions.select("26.1.2", List.of(nightly, other)).isEmpty(), "no nightlies or cross-family fallback");
        check(FeatureCreepVersions.select("26.1.2", List.of(exact, new FeatureCreepVersions.Asset<>("26.1.2", "12", "older"))).orElseThrow().equals(exact), "newest exact maintenance release");
        check(!FeatureCreepVersions.supportsMinecraft("26.0.1") && !FeatureCreepVersions.supportsMinecraft("26.1-pre1"), "release floor and syntax");
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
