package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.item.ClientMenus;
import io.github.maltenn.skyblockultimate.features.items.StorageLayout.Kind;
import io.github.maltenn.skyblockultimate.features.items.StorageLayout.PageId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/** Local navigation only. The host owns the single deliberate command path. */
final class StorageBrowser implements ClientMenus.Model {
    private final StorageBrowserFeature feature;
    private final Map<Integer, PageId> targets = new HashMap<>();
    private final List<MenuItem> items = new ArrayList<>();
    private String words;
    private String box;
    private Kind kind;
    private int offset;
    private long version;
    private long last;
    private long revision;
    private StorageIndex mergedIndex;
    private Kind mergedKind;
    private List<StorageIndex.Result> merged;
    private boolean rift;

    StorageBrowser(StorageBrowserFeature feature, String words) {
        this.feature = feature;
        this.words = words.strip();
        box = feature.search.query();
        if (this.words.isEmpty()) this.words = box;
        refresh();
    }

    @Override public int rows() { return 6; }
    @Override public String title() { return "Storage browser"; }
    @Override public long version() { return version; }
    @Override public List<MenuItem> items() { return List.copyOf(items); }
    @Override public void closed() { feature.closed(); }

    @Override public void tick() {
        String next = feature.search.query();
        if (!next.equals(box)) {
            words = box = next;
            offset = 0;
            refresh();
        } else if (feature.store.version != revision || feature.rift() != rift || feature.now() - last >= 60_000) {
            refresh();
        }
    }

    @Override public void click(int slot, int button) {
        if (button != 0) return;
        switch (slot) {
            case 0, 1, 2, 3 -> {
                kind = slot == 0 ? null : Kind.values()[slot - 1];
                offset = 0;
            }
            case 6 -> offset--;
            case 8 -> offset++;
            default -> { return; }
        }
        refresh();
    }

    @Override public Optional<String> command(int slot) {
        var id = targets.get(slot);
        if (feature.rift() || id == null || id.kind() == Kind.RIFT || revision != feature.store.version) {
            return Optional.empty();
        }
        return Optional.of(StorageTabs.command(id));
    }

    private void nav(int slot, String icon, String name, String... lore) {
        items.add(new MenuItem(slot, "minecraft:" + icon, Optional.empty(), 1, name, List.of(lore)));
    }

    private String age(StoragePage page) {
        long elapsed = last - page.seenMillis();
        return StorageCard.age(elapsed) + (elapsed > feature.stale() ? " stale" : "");
    }

    private void refresh() {
        feature.browserWords(words);
        revision = feature.store.version;
        last = feature.now();
        rift = feature.rift();
        version++;
        items.clear();
        targets.clear();
        nav(0, "chest", "All");
        nav(1, "ender_chest", "Ender");
        nav(2, "bundle", "Backpacks");
        nav(3, "ender_eye", "Rift");
        var index = feature.index(words);
        if (words.isEmpty()) {
            var ids = feature.store.known.keySet().stream().filter(id -> kind == null || kind == id.kind())
                    .sorted(StorageIndex.ORDER).toList();
            paging(ids.size());
            if (ids.isEmpty()) {
                nav(7, "paper", "No cached pages");
                return;
            }
            var id = ids.get(offset);
            var page = feature.store.cache.get(id);
            String details = page.map(p -> {
                var value = p.value(feature.prices::worthOf);
                return "Free " + p.free() + "/" + p.size() + " · " + feature.coins(value.coins())
                        + (value.partial() ? "+" : "");
            }).orElse("Capacity " + Optional.of(feature.store.known.get(id)).filter(n -> n > 0)
                    .map(Object::toString).orElse("?") + " · Free ?");
            nav(7, "paper", id.label() + " · " + page.map(this::age).orElse("Unseen"), details, action(id));
            targets.put(7, id);
            for (var hit : index.pages.getOrDefault(id, List.of())) {
                show(hit.slot().index() + 9, new StorageIndex.Result(List.of(hit), hit.slot().count(), hit.value().orElse(0)));
            }
        } else {
            if (mergedIndex != index || mergedKind != kind) {
                mergedIndex = index;
                mergedKind = kind;
                merged = index.merged(kind);
            }
            var results = merged;
            paging(Math.ceilDiv(results.size(), 45));
            var locations = results.stream().flatMap(r -> r.locations().stream()).toList();
            String oldest = locations.stream().map(StorageIndex.Hit::page)
                    .min(Comparator.comparingLong(StoragePage::seenMillis)).map(this::age).orElse("—");
            nav(7, "paper", results.size() + " results · " + oldest, words,
                    feature.coins(results.stream().mapToDouble(StorageIndex.Result::value).sum())
                            + (locations.stream().anyMatch(h -> h.value().isEmpty()) ? "+" : ""));
            for (int i = offset * 45; i < Math.min(results.size(), offset * 45 + 45); i++) show(9 + i % 45, results.get(i));
        }
    }

    private String action(PageId id) {
        return rift ? "Not in the Rift" : id.kind() == Kind.RIFT ? "View only" : "Open " + id.label();
    }

    private void paging(int pages) {
        offset = Math.clamp(offset, 0, Math.max(0, pages - 1));
        if (offset > 0) nav(6, "arrow", "Previous");
        if (offset + 1 < pages) nav(8, "arrow", "Next");
    }

    private void show(int position, StorageIndex.Result result) {
        var hit = result.first();
        var slot = hit.slot();
        var lore = new ArrayList<String>();
        var counts = new LinkedHashMap<StoragePage, Integer>();
        for (var location : result.locations()) counts.merge(location.page(), location.slot().count(), Integer::sum);
        counts.forEach((page, count) -> lore.add(page.id().label() + " ×" + count + " · " + age(page)));
        lore.add(hit.value().isPresent() ? feature.coins(result.value()) : "?");
        feature.sacks().flatMap(stock -> slot.skyblockId().flatMap(stock::forItem))
                .filter(entry -> entry.amount() > 0)
                .ifPresent(entry -> lore.add("Sacks " + String.format(Locale.US, "%,d", entry.amount())));
        var id = hit.page().id();
        lore.add(action(id));
        if (slot.lore().isEmpty()) lore.add("(no lore)");
        else lore.addAll(slot.lore());
        items.add(new MenuItem(position, slot.itemId(), slot.skyblockId(), result.count(), slot.name(), lore));
        targets.put(position, id);
    }
}
