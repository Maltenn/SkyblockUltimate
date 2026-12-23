package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.MenuSearch;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.features.items.StorageLayout.PageId;
import io.github.maltenn.skyblockultimate.features.items.StoragePage.Slot;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;

/** Looks through every remembered page. What an item says is made ready once, not for every key press. */
final class StorageSearch {
    /** @param named the words are in its name, not only in its lore */
    record Hit(PageId page, Slot slot, boolean named) {}

    /** @param named how many hits have the words in the name */
    record PageHits(PageId page, List<Hit> hits, int named) {}

    /**
     * @param pages where something was found: pages with the item itself first, then in the menu's order
     * @param slots slots that match
     * @param items items in those slots
     */
    record Found(String words, List<PageHits> pages, int slots, long items) {
        boolean isEmpty() { return slots == 0; }

        List<Hit> hits() { return pages.stream().flatMap(page -> page.hits.stream()).toList(); }
    }

    private record Ready(List<Slot> slots, List<MenuSearch.Text> texts) {}

    private final StorageStore store;
    private final MenuSearch search;
    private final Prices prices;
    private final Map<PageId, Ready> ready = new HashMap<>();
    private Found last;
    private long version = -1;

    StorageSearch(StorageStore store, MenuSearch search, Prices prices) {
        this.store = store;
        this.search = search;
        this.prices = prices;
    }

    /** New prices can change what {@code >1m} finds. */
    void repriced() { last = null; }

    OptionalDouble worth(Slot slot) {
        var each = slot.priceKey().map(prices::worthOf).orElse(OptionalDouble.empty());
        return each.isEmpty() ? each : OptionalDouble.of(each.getAsDouble() * slot.count());
    }

    Found find(String words) {
        if (last != null && version == store.version() && last.words.equals(words)) return last;
        version = store.version();
        var filter = search.filter(words);
        var pages = new ArrayList<PageHits>();
        int count = 0;
        long items = 0;
        for (var page : store.pages()) {
            var texts = texts(page);
            var hits = new ArrayList<Hit>();
            int named = 0;
            for (int i = 0; i < texts.size(); i++) {
                Slot slot = page.slots().get(i);
                if (!filter.matches(texts.get(i), () -> worth(slot))) continue;
                boolean name = filter.names(texts.get(i));
                if (name) named++;
                hits.add(new Hit(page.id(), slot, name));
                items += slot.count();
            }
            if (hits.isEmpty()) continue;
            count += hits.size();
            hits.sort(Comparator.comparing(hit -> !hit.named));
            pages.add(new PageHits(page.id(), List.copyOf(hits), named));
        }
        pages.sort(Comparator.comparing(page -> page.named == 0));
        return last = new Found(words, List.copyOf(pages), count, items);
    }

    private List<MenuSearch.Text> texts(StoragePage page) {
        var known = ready.get(page.id());
        if (known == null || !known.slots.equals(page.slots())) {
            known = new Ready(page.slots(), page.slots().stream().map(slot -> search.text(slot.name(),
                    slot.skyblockId().orElse(""), slot.lore())).toList());
            ready.put(page.id(), known);
        }
        return known.texts;
    }
}
