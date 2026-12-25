package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.function.Function;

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
            int filled = 0;
            for (Item item : items) {
                if (item.obtained()) filled++;
            }
            return filled;
        }

        private Source withKills(long kills) {
            return new Source(id, name, kcLabel, kills, counted, items);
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
    static CollectionView of(CollectionCatalog catalog, CollectionBook book, Function<String, String> idForName) {
        var tabs = new ArrayList<Tab>();
        for (var tab : catalog.tabs()) {
            var sources = new ArrayList<Source>();
            for (var source : tab.sources()) {
                sources.add(source(catalog, book, source));
            }
            tabs.add(new Tab(tab.name(), List.copyOf(sources)));
        }
        return finished(tabs, catalog, book, idForName);
    }

    /**
     * The view after a {@code drop} or a kill of {@code source}. Every other source stays the same object;
     * discovered drops are listed again only when the item list has come to know one of them.
     */
    CollectionView with(CollectionCatalog catalog, CollectionBook book, Function<String, String> idForName,
            CollectionCatalog.Source source, boolean drop) {
        var next = new ArrayList<>(tabs);
        for (int t = 0; t < catalog.tabs().size(); t++) {
            var known = catalog.tabs().get(t).sources();
            int at = 0;
            while (at < known.size() && known.get(at) != source) at++;
            if (at == known.size()) continue;
            var sources = new ArrayList<>(next.get(t).sources());
            sources.set(at, drop ? source(catalog, book, source) : sources.get(at).withKills(book.kills(source.id())));
            next.set(t, new Tab(next.get(t).name(), List.copyOf(sources)));
        }
        var view = new CollectionView(List.copyOf(next), drop ? filled(next, catalog) : filled, size,
                java.util.Set.copyOf(book.pins()));
        boolean named = tabs.size() > catalog.tabs().size() && tabs.getLast().sources().getFirst().items().stream()
                .anyMatch(item -> item.id().isEmpty() && !idForName.apply(item.name()).isEmpty());
        return named ? view.withDiscovered(catalog, book, idForName) : view;
    }

    /** The view after a drop that fits no slot. */
    CollectionView withDiscovered(CollectionCatalog catalog, CollectionBook book, Function<String, String> idForName) {
        return finished(new ArrayList<>(tabs.subList(0, catalog.tabs().size())), catalog, book, idForName);
    }

    private static int filled(List<Tab> tabs, CollectionCatalog catalog) {
        int filled = 0;
        for (var tab : tabs.subList(0, catalog.tabs().size())) filled += tab.filled();
        return filled;
    }

    private static Source source(CollectionCatalog catalog, CollectionBook book, CollectionCatalog.Source source) {
        return new Source(source.id(), source.name(), source.count().map(CollectionCatalog.Count::label).orElse(""),
                book.kills(source.id()), source.count().isPresent(), items(catalog, book, source));
    }

    private static List<Item> items(CollectionCatalog catalog, CollectionBook book, CollectionCatalog.Source source) {
        var slots = catalog.slots(source);
        boolean any = false;
        for (var slot : slots) any |= book.slot(slot.key()).isPresent();
        if (!any) return catalog.untouched(source);
        var items = new ArrayList<Item>(slots.size());
        for (var slot : slots) {
            var entry = book.slot(slot.key());
            if (entry.isEmpty()) {
                items.add(slot.empty());
                continue;
            }
            var e = entry.get();
            var item = slot.item();
            items.add(new Item(item.id(), item.name(), item.chance(), e.count(), e.firstMs(), e.firstKc(),
                    e.lastMs(), e.lastKc()));
        }
        return List.copyOf(items);
    }

    private static CollectionView finished(List<Tab> tabs, CollectionCatalog catalog, CollectionBook book,
            Function<String, String> idForName) {
        int filled = filled(tabs, catalog);
        var found = new ArrayList<Item>();
        book.discovered().values().stream().sorted((a, b) -> Long.compare(b.lastMs(), a.lastMs())).forEach(f ->
                found.add(new Item(idForName.apply(f.name()), f.name(), OptionalDouble.empty(), f.count(), f.firstMs(), 0, f.lastMs(), 0)));
        if (!found.isEmpty()) {
            tabs.add(new Tab("Discovered", List.of(new Source("discovered", "Not in the log yet", "", 0, false,
                    List.copyOf(found)))));
        }
        return new CollectionView(List.copyOf(tabs), filled, catalog.size(), java.util.Set.copyOf(book.pins()));
    }
}
