package com.asbestosstar.moremodloadersmodpacks.ui;

import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
import javax.swing.JComboBox;
import javax.swing.SwingUtilities;

public final class ExtraVersionRowsTest {
    public static void main(String[] args) throws Exception {
        check("Forge 1.0", SharedVersionNames.identify("forge-1.0").label());
        check("1.21.11", SharedVersionNames.group("1.21.11_unobfuscated"));
        check("1.21.11 (Unobfuscated)", SharedVersionNames.identify("1.21.11_unobfuscated").label());
        SwingUtilities.invokeAndWait(() -> {
            var combo = new JComboBox<>(new String[]{"Manage", "Latest", "Forge 1.21.11", "26.4.1", "1.21.11", "Custom", "1.0"});
            combo.setSelectedItem("Forge 1.21.11");
            var groups = Map.of("Forge 1.21.11", "1.21.11", "26.4.1", "26.4.1", "1.21.11", "1.21.11",
                    "1.0", "1.0", "Plexus 1.21.11", "1.21.11", "NilLoader 26.4.1", "26.4.1",
                    "NilLoader 26.1", "26.1", "Unobfuscated", "1.21.11");
            var rows = new ExtraVersionRows<>(combo, row -> row, groups::get,
                    row -> row.equals("Manage") || row.equals("Latest"), List.of("26.4.1", "26.1", "1.21.11", "1.0"));
            rows.groupInstalled();
            rows.add("Unobfuscated", null);
            rows.add("Plexus 1.21.11", null);
            rows.add("NilLoader 26.4.1", null);
            rows.add("NilLoader 26.1", null);
            rows.add("Plexus 1.21.11", null);
            check(List.of("Manage", "Latest", "26.4.1", "NilLoader 26.4.1", "NilLoader 26.1", "1.21.11",
                            "Forge 1.21.11", "Unobfuscated", "Plexus 1.21.11", "Custom", "1.0"),
                    IntStream.range(0, combo.getItemCount()).mapToObj(combo::getItemAt).toList());
            check("Forge 1.21.11", combo.getSelectedItem());
            rows.add("Plexus 1.21.11", "Plexus 1.21.11");
            check("Plexus 1.21.11", combo.getSelectedItem());
        });
    }

    private static void check(Object expected, Object actual) {
        if (!expected.equals(actual)) throw new AssertionError("Expected " + expected + ", got " + actual);
    }
}
