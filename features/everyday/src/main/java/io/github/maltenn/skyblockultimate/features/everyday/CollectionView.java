package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;

/**
 * The whole collection log of the current profile, for the log screen ({@code /sbu log}) and the
 * values. Rebuilt after every change; immutable.
 *
 * @param pins {@code <source id>/<item id>} of each drop the player pinned
 */
public record CollectionView(List<Tab> tabs, int filled, int size, java.util.Set<String> pins) {
    public static final ValueKey<CollectionView> VIEW = ValueKey.of("collection.view", CollectionView.class);

    /** One slot. {@code count} is 0 while it is still empty. */
    public record Item(String id, String name, OptionalDouble chance, long count, long firstMs, long firstKc,
                       long lastMs, long lastKc) {
        public boolean obtained() {
            return count > 0;
        }

        /** "1 in 1,000" style rate, from the drop table, or empty. */
        public Optional<Long> oneIn() {
            if (chance.isEmpty() || chance.getAsDouble() <= 0) return Optional.empty();
            return Optional.of(Math.round(100 / chance.getAsDouble()));
        }
    }

    public record Source(String id, String name, String kcLabel, long kc, boolean counted, List<Item> items) {
        public int filled() {
            return (int) items.stream().filter(Item::obtained).count();
        }
    }

    public record Tab(String name, List<Source> sources) {
        public int filled() {
            return sources.stream().mapToInt(Source::filled).sum();
        }

        public int size() {
            return sources.stream().mapToInt(s -> s.items().size()).sum();
        }
    }

    /** {@code idForName} finds an icon for a discovered drop, which has only a name. */
    static CollectionView of(CollectionCatalog catalog, CollectionBook book,
                             java.util.function.Function<String, String> idForName) {
        var tabs = new ArrayList<Tab>();
        int filled = 0;
        for (var tab : catalog.tabs()) {
            var sources = new ArrayList<Source>();
            for (var source : tab.sources()) {
                var items = new ArrayList<Item>(source.items().size());
                for (var slot : catalog.slots(source)) {
                    var entry = book.slot(slot.key());
                    if (entry.isEmpty()) {
                        items.add(slot.empty());
                        continue;
                    }
                    filled++;
                    var e = entry.get();
                    var item = slot.item();
                    items.add(new Item(item.id(), item.name(), item.chance(), e.count(), e.firstMs(), e.firstKc(),
                            e.lastMs(), e.lastKc()));
                }
                sources.add(new Source(source.id(), source.name(), source.count().map(CollectionCatalog.Count::label).orElse(""),
                        book.kills(source.id()), source.count().isPresent(), List.copyOf(items)));
            }
            tabs.add(new Tab(tab.name(), List.copyOf(sources)));
        }
        int size = catalog.size();
        var found = new ArrayList<Item>();
        book.discovered().values().stream().sorted((a, b) -> Long.compare(b.lastMs(), a.lastMs())).forEach(f ->
                found.add(new Item(idForName.apply(f.name()), f.name(), OptionalDouble.empty(), f.count(), f.firstMs(), 0, f.lastMs(), 0)));
        if (!found.isEmpty()) {
            tabs.add(new Tab("Discovered", List.of(new Source("discovered", "Not in the log yet", "", 0, false,
                    List.copyOf(found)))));
        }
        return new CollectionView(List.copyOf(tabs), filled, size, java.util.Set.copyOf(book.pins()));
    }
}
