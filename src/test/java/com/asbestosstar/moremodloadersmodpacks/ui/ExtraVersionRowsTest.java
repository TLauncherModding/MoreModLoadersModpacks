package com.asbestosstar.moremodloadersmodpacks.ui;

import java.util.List;
import java.util.Map;

public final class ExtraVersionRowsTest {
    public static void main(String[] args) throws Exception {
        check("Forge 1.0", SharedVersionNames.identify("forge-1.0").label());
        check("1.21.11", SharedVersionNames.group("1.21.11_unobfuscated"));
        check("1.21.11 (Unobfuscated)", SharedVersionNames.identify("1.21.11_unobfuscated").label());
        var stock = List.of("Manage", "Latest", "Forge 1.21.11", "26.4.1", "1.21.11", "Custom", "1.0");
        var groups = Map.of("Forge 1.21.11", "1.21.11", "26.4.1", "26.4.1", "1.21.11", "1.21.11",
                "1.0", "1.0", "Plexus 1.21.11", "1.21.11", "NilLoader 26.4.1", "26.4.1",
                "NilLoader 26.1", "26.1", "Unobfuscated", "1.21.11");
        var calls = new java.util.concurrent.atomic.AtomicInteger();
        var rows = new ExtraVersionRows<String>(row -> row, row -> {
            calls.incrementAndGet();
            return groups.get(row);
        }, row -> row.equals("Manage") || row.equals("Latest"), List.of("26.4.1", "26.1", "1.21.11", "1.0"));
        var batch = rows.merge(stock, List.of("Unobfuscated", "Plexus 1.21.11", "NilLoader 26.4.1",
                "NilLoader 26.1", "Plexus 1.21.11"), "Forge 1.21.11", null);
        check(List.of("Manage", "Latest", "26.4.1", "NilLoader 26.4.1", "NilLoader 26.1", "1.21.11",
                "Forge 1.21.11", "Unobfuscated", "Plexus 1.21.11", "Custom", "1.0"), batch.rows());
        check(9, calls.get());
        check("Forge 1.21.11", batch.selection());
        var rediscovered = rows.merge(batch.rows(), List.of("Plexus 1.21.11"), batch.selection(), "Plexus 1.21.11");
        check(batch.rows(), rediscovered.rows());
        check("Plexus 1.21.11", rediscovered.selection());
    }

    private static void check(Object expected, Object actual) {
        if (!expected.equals(actual)) throw new AssertionError("Expected " + expected + ", got " + actual);
    }
}
