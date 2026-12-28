package com.asbestosstar.moremodloadersmodpacks.ui;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Predicate;

/** Indexes each row once, keeping the stock order of shortcuts and base rows. */
public final class ExtraVersionRows<T> {
    private final Function<T, String> id;
    private final Function<T, String> game;
    private final Predicate<T> shortcut;
    private final Map<String, Integer> ranks = new HashMap<>();

    public ExtraVersionRows(Function<T, String> id, Function<T, String> game,
            Predicate<T> shortcut, List<String> vanillaCatalog) {
        this.id = id;
        this.game = game;
        this.shortcut = shortcut;
        for (String version : vanillaCatalog) ranks.putIfAbsent(version, ranks.size());
    }

    public record Batch<T>(List<T> rows, T selection) {}
    private record Anchor<T>(T row, String game) {}

    public Batch<T> merge(List<T> stock, List<T> additions, T selection, String requested) {
        var anchors = new ArrayList<Anchor<T>>();
        var lastAnchor = new HashMap<String, Integer>();
        var groups = new LinkedHashMap<String, List<T>>();
        var existing = new HashMap<String, T>();
        for (T row : stock) {
            if (shortcut.test(row)) {
                anchors.add(new Anchor<>(row, null));
                continue;
            }
            String key = id.apply(row);
            String base = game.apply(row);
            if (key != null) existing.putIfAbsent(key, row);
            if (base != null && !base.equals(key)) {
                groups.computeIfAbsent(base, ignored -> new ArrayList<>()).add(row);
            } else {
                if (base != null) lastAnchor.put(base, anchors.size());
                anchors.add(new Anchor<>(row, base));
            }
        }
        var ungrouped = new ArrayList<T>();
        for (T row : additions) {
            if (existing.putIfAbsent(id.apply(row), row) != null) continue;
            String base = game.apply(row);
            if (base == null) ungrouped.add(row);
            else groups.computeIfAbsent(base, ignored -> new ArrayList<>()).add(row);
        }
        var withoutAnchor = groups.keySet().stream().filter(base -> !lastAnchor.containsKey(base))
                .sorted(java.util.Comparator.comparingInt(this::rank)).toList();
        int next = 0;
        var ordered = new ArrayList<T>(stock.size() + additions.size());
        for (int i = 0; i < anchors.size(); i++) {
            var anchor = anchors.get(i);
            String base = anchor.game();
            if (base != null) {
                while (next < withoutAnchor.size() && rank(withoutAnchor.get(next)) < rank(base)) {
                    ordered.addAll(groups.get(withoutAnchor.get(next++)));
                }
            }
            ordered.add(anchor.row());
            if (base != null && lastAnchor.get(base) == i && groups.containsKey(base)) {
                ordered.addAll(groups.get(base));
            }
        }
        while (next < withoutAnchor.size()) ordered.addAll(groups.get(withoutAnchor.get(next++)));
        ordered.addAll(ungrouped);
        return new Batch<>(ordered, requested == null ? selection : existing.getOrDefault(requested, selection));
    }

    private int rank(String base) {
        return ranks.getOrDefault(base, Integer.MAX_VALUE);
    }
}
