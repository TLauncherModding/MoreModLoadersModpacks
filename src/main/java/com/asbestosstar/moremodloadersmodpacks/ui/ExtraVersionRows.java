package com.asbestosstar.moremodloadersmodpacks.ui;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Predicate;
import javax.swing.JComboBox;

/** EDT-only grouping for one refresh of the launcher version list. */
public final class ExtraVersionRows<T> {
    private final JComboBox<T> combo;
    private final Function<T, String> id;
    private final Function<T, String> game;
    private final Predicate<T> shortcut;
    private final Map<String, Integer> ranks = new HashMap<>();
    private final Map<String, T> existing = new HashMap<>();

    public ExtraVersionRows(JComboBox<T> combo, Function<T, String> id, Function<T, String> game,
            Predicate<T> shortcut, List<String> vanillaCatalog) {
        this.combo = combo;
        this.id = id;
        this.game = game;
        this.shortcut = shortcut;
        for (String version : vanillaCatalog) ranks.putIfAbsent(version, ranks.size());
        for (int i = 0; i < combo.getItemCount(); i++) {
            T row = combo.getItemAt(i);
            if (!shortcut.test(row) && id.apply(row) != null) existing.putIfAbsent(id.apply(row), row);
        }
    }

    public void groupInstalled() {
        var variants = new ArrayList<T>();
        Object selected = combo.getSelectedItem();
        for (int i = 0; i < combo.getItemCount(); i++) {
            T row = combo.getItemAt(i);
            if (shortcut.test(row)) continue;
            String base = game.apply(row);
            if (base != null && !base.equals(id.apply(row))) variants.add(row);
        }
        for (T row : variants) combo.removeItem(row);
        for (T row : variants) insert(row);
        if (selected != null && combo.getSelectedItem() != selected) combo.setSelectedItem(selected);
    }

    public void add(T row, String requested) {
        String key = id.apply(row);
        T installed = existing.putIfAbsent(key, row);
        if (installed == null) insert(row);
        if (key.equals(requested)) combo.setSelectedItem(installed == null ? row : installed);
    }

    private void insert(T row) {
        String base = game.apply(row);
        int rank = ranks.getOrDefault(base, Integer.MAX_VALUE);
        int afterGroup = -1;
        int beforeOlder = -1;
        for (int i = 0; i < combo.getItemCount(); i++) {
            T other = combo.getItemAt(i);
            if (shortcut.test(other)) continue;
            String otherGame = game.apply(other);
            if (otherGame == null) continue;
            if (otherGame.equals(base)) afterGroup = i + 1;
            else if (beforeOlder < 0 && ranks.getOrDefault(otherGame, Integer.MAX_VALUE) > rank) beforeOlder = i;
        }
        int position = afterGroup >= 0 ? afterGroup : beforeOlder >= 0 ? beforeOlder : combo.getItemCount();
        combo.insertItemAt(row, position);
    }
}
