package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.MenuSearch;
import io.github.maltenn.skyblockultimate.features.items.StorageLayout.Kind;
import io.github.maltenn.skyblockultimate.features.items.StorageLayout.PageId;
import io.github.maltenn.skyblockultimate.features.items.StoragePage.Slot;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.TreeMap;
import java.util.function.Function;

/** A snapshot for one query. Retain slot positions for the page view. */
final class StorageIndex {
    static final Comparator<PageId> ORDER = Comparator.comparing(PageId::kind).thenComparingInt(PageId::number);
    record Hit(StoragePage page, Slot slot, OptionalDouble value) {
        String amount(boolean npc) {
            return value.isPresent() ? Format.coins(value.getAsDouble()) + (npc ? " NPC" : "") : "?";
        }
    }
    private record Key(String id, String name) {}
    record Result(List<Hit> locations, int count, double value) {
        Hit first() { return locations.getFirst(); }
    }

    final Map<PageId, List<Hit>> pages = new TreeMap<>(ORDER);
    final String query;
    final long version;
    int hits;

    StorageIndex(Collection<StoragePage> cache, long version, MenuSearch search,
                 Function<String, OptionalDouble> prices) {
        this.version = version;
        query = search.query();
        for (var page : cache) {
            for (var slot : page.slots()) {
                var unit = slot.skyblockId().map(prices).orElse(OptionalDouble.empty());
                var value = unit.isPresent() ? OptionalDouble.of(unit.getAsDouble() * slot.count()) : unit;
                if (!query.isEmpty() && !search.matches(slot.name(), slot.skyblockId(), slot.searchLore(), value)) continue;
                pages.computeIfAbsent(page.id(), ignored -> new ArrayList<>()).add(new Hit(page, slot, value));
                hits++;
            }
        }
    }

    List<Result> merged(Kind filter) {
        var groups = new LinkedHashMap<Key, List<Hit>>();
        pages.forEach((id, items) -> {
            if (filter == null || id.kind() == filter) {
                for (Hit hit : items) {
                    var slot = hit.slot();
                    var key = new Key(slot.skyblockId().orElse(slot.itemId()), slot.name());
                    groups.computeIfAbsent(key, ignored -> new ArrayList<>()).add(hit);
                }
            }
        });
        return groups.values().stream().map(group -> new Result(group,
                        group.stream().mapToInt(h -> h.slot.count()).sum(),
                        group.stream().mapToDouble(h -> h.value.orElse(0)).sum()))
                .sorted(Comparator.comparingDouble(Result::value).thenComparingInt(Result::count).reversed()).toList();
    }
}
