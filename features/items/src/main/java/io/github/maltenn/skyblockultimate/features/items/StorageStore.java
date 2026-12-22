package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.item.StoragePatterns;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.ChatReceived;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.skyblock.ProfileChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.features.items.StorageLayout.Kind;
import io.github.maltenn.skyblockultimate.features.items.StorageLayout.PageId;
import io.github.maltenn.skyblockultimate.features.items.StoragePage.Slot;
import java.time.InstantSource;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/** Each consumer keeps its own view. Only the first observer of a change persists it. */
final class StorageStore {
    private static final Id SAVED = Id.of("items.storage_page_saved");
    private final Settings settings;
    private final InstantSource clock;
    private final Tracker tracker;
    private final Triggers triggers;
    private final Runnable changed;
    private String profile;
    private boolean baseline = true;
    private boolean warped;
    StorageCache cache = new StorageCache();
    final Map<PageId, Integer> known = new HashMap<>();
    long version;

    StorageStore(FeatureContext context, Runnable changed) {
        this.changed = changed;
        settings = context.service(Settings.class);
        clock = context.service(InstantSource.class);
        triggers = context.service(Triggers.class);
        tracker = context.service(Trackers.class).tracker(Id.of("items.storage_preview"));
    }

    void start(FeatureContext context) {
        Values values = context.service(Values.class);
        context.on(ProfileChanged.class, event -> {
            if (event.previous().isPresent()) reset();
        });
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> id.ifPresentOrElse(this::identify, this::reset)));
        values.get(SkyblockValues.PROFILE_ID).ifPresent(this::identify);
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> {
            warped = true;
            baseline = true;
        }));
        context.on(ChatReceived.class, event -> {
            if (profile == null) return;
            var m = StoragePatterns.REMOVED.compiled().matcher(event.text());
            if (m.matches()) {
                remove(new PageId(Kind.BACKPACK, Integer.parseInt(m.group("slot"))));
                publish();
            }
        });
        context.on(MenuChanged.class, event -> event.menu().ifPresent(this::read));
        context.service(SkyblockState.class).menu().ifPresent(this::read);
    }

    boolean ready() { return profile != null; }

    private void reset() {
        if (profile == null) return;
        profile = null;
        known.clear();
        cache = new StorageCache();
        baseline = true;
        publish();
    }

    private void identify(String id) {
        if (id.equals(profile)) return;
        reset();
        profile = id;
        for (Kind kind : Kind.values()) {
            for (int n = 1; n <= kind.limit; n++) {
                PageId page = new PageId(kind, n);
                tracker.label(page.key()).flatMap(text -> StorageCodec.decode(page, text)).ifPresent(value -> {
                    cache.put(value);
                    known.put(page, value.size());
                });
            }
        }
        publish();
    }

    private void publish() {
        version++;
        changed.run();
    }

    private void remove(PageId id) {
        known.remove(id);
        if (cache.remove(id) && tracker.label(id.key()).isPresent()) tracker.removeLabel(id.key());
    }

    static boolean storage(Menu menu) {
        return StoragePatterns.OVERVIEW.compiled().matcher(menu.title()).matches() || page(menu.title()).isPresent();
    }

    static Optional<PageId> page(String title) {
        for (var pattern : TITLES) {
            var match = pattern.compiled().matcher(title);
            if (!match.matches()) continue;
            Kind kind = pattern == StoragePatterns.RIFT ? Kind.RIFT
                    : pattern == StoragePatterns.BACKPACK || pattern == StoragePatterns.STAR_PACK ? Kind.BACKPACK : Kind.ENDER;
            String number = match.group(kind == Kind.BACKPACK ? "slot" : "page");
            int n = number == null ? 1 : Integer.parseInt(number);
            if (n <= kind.limit) return Optional.of(new PageId(kind, n));
        }
        return Optional.empty();
    }

    private static final java.util.List<io.github.maltenn.skyblockultimate.api.text.TextPattern> TITLES = java.util.List.of(
            StoragePatterns.ENDER, StoragePatterns.BACKPACK, StoragePatterns.RIFT,
            StoragePatterns.STAR_ENDER, StoragePatterns.STAR_PACK);

    private void read(Menu menu) {
        if (profile == null) return;
        if (menu.items().isEmpty()) {
            // An empty open packet establishes the menu before the first live contents arrive.
            if (!warped) baseline = false;
            return;
        }
        if (StoragePatterns.OVERVIEW.compiled().matcher(menu.title()).matches()) {
            for (MenuItem icon : menu.items()) {
                StorageLayout.pageAt(icon.slot()).ifPresent(id -> {
                    if (StorageLayout.noPage(icon)) remove(id);
                    else if (cache.get(id).isEmpty()) known.put(id, capacity(icon));
                });
            }
            publish();
        } else page(menu.title()).ifPresent(id -> capture(menu, id));
        warped = false;
        baseline = false;
    }

    private static int capacity(MenuItem icon) {
        for (String line : icon.lore()) {
            var m = StoragePatterns.SLOTS.compiled().matcher(line.strip());
            if (m.matches()) return Integer.parseInt(m.group("slots"));
        }
        return 0;
    }

    private void capture(Menu menu, PageId id) {
        int first = StorageLayout.CONTENT_FIRST_SLOT;
        int size = menu.slots() - first;
        if (id.number() > id.kind().limit || !StorageLayout.validSize(size)) return;
        boolean lore = settings.get(StorageBrowserFeature.LORE);
        var slots = menu.items().stream().filter(item -> item.slot() >= first && item.slot() < menu.slots())
                .sorted(Comparator.comparingInt(MenuItem::slot))
                .map(item -> new Slot(item.slot() - first, item.itemId(), item.skyblockId(), item.count(), item.name(),
                        lore ? item.lore() : java.util.List.of()))
                .toList();
        StoragePage page = new StoragePage(id, menu.title(), size, slots, clock.millis());
        known.put(id, size);
        boolean saved = put(page);
        publish();
        if (saved && !baseline) {
            triggers.fire(SAVED, Map.of("kind", id.kind().id, "page", (long) id.number(),
                    "used", (long) page.used(), "free", (long) page.free(), "full", page.full()));
        }
    }

    boolean put(StoragePage page) {
        if (!cache.put(page)) return false;
        String key = page.id().key();
        var saved = tracker.label(key);
        // The two observers may run a millisecond apart.
        if (saved.flatMap(text -> StorageCodec.decode(page.id(), text))
                .filter(old -> old.size() == page.size() && old.slots().equals(page.slots())).isPresent()) return false;
        tracker.setLabel(key, StorageCodec.encode(page));
        return true;
    }
}
