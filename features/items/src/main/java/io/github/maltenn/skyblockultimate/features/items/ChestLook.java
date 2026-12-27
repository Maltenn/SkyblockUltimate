package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.IslandChestStock.Chest;
import io.github.maltenn.skyblockultimate.api.item.IslandChestStock.Entry;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import java.util.function.ToDoubleFunction;

/**
 * What is different in a chest since this player closed it last. Who did it, and whether it was right, nobody can know
 * from here, so the words never touch it.
 */
record ChestLook(List<Change> gone, List<Change> came, long since) {
    /** So many slots more or fewer in use are worth a word, whatever lies in them: two rows. */
    static final int SLOTS = 18;
    private static final int GONE = 4, CAME = 2;
    /** Ids that many different things share. */
    private static final Set<String> SHARED = Set.of("PET", "ENCHANTED_BOOK", "POTION", "RUNE", "UNIQUE_RUNE", "ATTRIBUTE_SHARD");

    /**
     * @param worth of all of them, 0 when no price is known
     * @param rare named whatever the sum is, because no market price says what it is worth
     */
    record Change(String id, String name, long count, double worth, boolean rare) {}

    private record Held(String id, String name, long count) {}

    /** Empty unless what is gone was worth something or is rare, or the chest is much fuller or emptier. */
    static Optional<ChestLook> between(Chest before, Chest now, ToDoubleFunction<String> price, Predicate<String> rare,
                                       long worth) {
        if (!before.min().equals(now.min()) || !before.max().equals(now.max())) return Optional.empty();
        var then = held(before);
        var here = held(now);
        var gone = new ArrayList<Change>();
        var came = new ArrayList<Change>();
        var keys = new LinkedHashMap<>(then);
        here.forEach(keys::putIfAbsent);
        keys.forEach((key, item) -> {
            long more = count(here, key) - count(then, key);
            if (more == 0) return;
            long many = Math.abs(more);
            (more < 0 ? gone : came).add(new Change(item.id(), item.name(), many, many * price.applyAsDouble(item.id()),
                    rare.test(item.id())));
        });
        if (gone.isEmpty() && came.isEmpty()) return Optional.empty();
        double lost = gone.stream().mapToDouble(Change::worth).sum();
        if (gone.stream().noneMatch(Change::rare) && (lost <= 0 || lost < worth)
                && Math.abs(before.free() - now.free()) < SLOTS) return Optional.empty();
        var order = Comparator.comparing(Change::rare).thenComparingDouble(Change::worth).thenComparingLong(Change::count).reversed();
        gone.sort(order);
        came.sort(order);
        return Optional.of(new ChestLook(List.copyOf(gone), List.copyOf(came), before.seenMillis()));
    }

    private static long count(Map<String, Held> chest, String key) {
        var held = chest.get(key);
        return held == null ? 0 : held.count();
    }

    /** By id: a new reforge or name does not make another item. */
    private static Map<String, Held> held(Chest chest) {
        var all = new HashMap<String, Held>();
        for (Entry entry : chest.entries()) {
            String key = SHARED.contains(entry.id()) ? entry.id() + ' ' + kind(entry) : entry.id();
            all.merge(key, new Held(entry.id(), entry.name(), entry.count()),
                    (a, b) -> new Held(a.id(), a.name(), a.count() + b.count()));
        }
        return all;
    }

    /** A pet that came back with a higher level is the same pet. */
    private static String kind(Entry entry) {
        String name = entry.name();
        return entry.id().equals("PET") ? name.substring(name.indexOf(']') + 1) : name;
    }

    Element card(long now) {
        var rows = new ArrayList<Element>();
        gone.stream().limit(GONE).forEach(change -> rows.add(row(change, "\u2212")));
        came.stream().limit(CAME).forEach(change -> rows.add(row(change, "+")));
        int more = Math.max(0, gone.size() - GONE) + Math.max(0, came.size() - CAME);
        if (more > 0) rows.add(Ui.row(more + " more", ""));
        return Ui.card(Ui.header("Since your last look", Ui.value(age(now - since))), rows);
    }

    private static Element row(Change change, String sign) {
        return Ui.itemRow(change.id(), change.name(), sign + Format.shortNumber(change.count()));
    }

    private static String age(long millis) {
        long minutes = Math.max(0, millis) / 60_000;
        return minutes < 1 ? "just now" : minutes < 60 ? minutes + "m ago"
                : minutes < 1440 ? minutes / 60 + "h ago" : minutes / 1440 + "d ago";
    }
}
