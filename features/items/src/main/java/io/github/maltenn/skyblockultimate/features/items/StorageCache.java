package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.features.items.StorageLayout.PageId;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

final class StorageCache {
    private final Map<PageId, StoragePage> pages = new HashMap<>();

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
