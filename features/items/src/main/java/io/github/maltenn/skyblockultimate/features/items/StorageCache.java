package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.features.items.StorageLayout.Kind;
import io.github.maltenn.skyblockultimate.features.items.StorageLayout.PageId;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

final class StorageCache {
    private final Map<PageId, StoragePage> pages = new HashMap<>();

    static StorageCache load(Tracker tracker) {
        var cache = new StorageCache();
        for (Kind kind : Kind.values()) {
            for (int n = 1; n <= kind.limit; n++) {
                PageId page = new PageId(kind, n);
                tracker.label(page.key()).flatMap(text -> StorageCodec.decode(page, text)).ifPresent(cache::put);
            }
        }
        return cache;
    }

    /** Refresh the in-memory observation time even if no disk write is needed. */
    boolean put(StoragePage page) {
        StoragePage old = pages.put(page.id(), page);
        return old == null || old.size() != page.size() || !old.slots().equals(page.slots());
    }

    Optional<StoragePage> get(PageId id) {
        return Optional.ofNullable(pages.get(id));
    }

    boolean remove(PageId id) {
        return pages.remove(id) != null;
    }

    Collection<StoragePage> pages() {
        return List.copyOf(pages.values());
    }

    record Totals(long known, long free) {}

    Totals totals() {
        return new Totals(pages.size(), pages.values().stream().mapToLong(StoragePage::free).sum());
    }
}
