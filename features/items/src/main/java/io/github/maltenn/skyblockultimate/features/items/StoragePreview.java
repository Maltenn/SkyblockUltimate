package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.item.MenuPanels;
import io.github.maltenn.skyblockultimate.api.item.StorageStock;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.skyblock.ProfileChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.features.items.StorageLayout.Kind;
import io.github.maltenn.skyblockultimate.features.items.StorageLayout.PageId;
import io.github.maltenn.skyblockultimate.features.items.StoragePage.Details;
import io.github.maltenn.skyblockultimate.features.items.StoragePage.Slot;
import java.time.InstantSource;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

@RegisterFeature(id = "items.storage_preview")
public final class StoragePreview implements Feature {
    private static final String ID = "items.storage_preview";
    public static final Setting<Boolean> REQUIRE_SHIFT = Setting.toggle(ID + ".require_shift", false);
    public static final Setting<Boolean> VALUE = Setting.toggle(ID + ".value", true);
    public static final Setting<Long> STALE_HOURS = Setting.wholeNumber(ID + ".stale_hours", 24, 1, 720);
    public static final ValueKey<Long> KNOWN = ValueKey.of("items.storage_pages_known", Long.class);
    public static final ValueKey<Long> FREE = ValueKey.of("items.storage_free_slots", Long.class);
    public static final ValueKey<Double> BASE = ValueKey.of("items.storage_base_value", Double.class);
    private static final Id SAVED = Id.of("items.storage_page_saved");

    private Settings settings;
    private MenuPanels panels;
    private Id owner;
    private Subscription hover;
    private Prices prices;
    private InstantSource clock;
    private Triggers triggers;
    private Tracker tracker;
    private ValuePublisher<Long> known;
    private ValuePublisher<Long> free;
    private ValuePublisher<Double> base;
    private ValuePublisher<StorageStock> stock;
    private StorageCache cache = new StorageCache();
    private String profile;

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        panels = context.service(MenuPanels.class);
        owner = context.featureId();
        hover = panels.addHover(owner, this::hover);
        context.own(() -> hover.close());
        prices = context.service(Prices.class);
        clock = context.service(InstantSource.class);
        triggers = context.service(Triggers.class);
        tracker = context.service(Trackers.class).tracker(context.featureId());
        Values values = context.service(Values.class);
        known = context.own(values.publish(KNOWN));
        free = context.own(values.publish(FREE));
        base = context.own(values.publish(BASE));
        stock = context.own(values.publish(StorageStock.STOCK));
        context.own(panels.add(owner, this::details));
        context.on(ProfileChanged.class, event -> {
            if (event.previous().isPresent()) reset();
        });
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> id.ifPresentOrElse(this::identify, this::reset)));
        values.get(SkyblockValues.PROFILE_ID).ifPresent(this::identify);
        context.on(PricesUpdated.class, event -> {
            hover.close();
            hover = panels.addHover(owner, this::hover);
            publish();
        });
        context.on(MenuChanged.class, event -> event.menu().ifPresent(this::read));
        context.service(SkyblockState.class).menu().ifPresent(this::read);
    }

    private void reset() {
        if (profile == null) return;
        // Identical overview icons can otherwise replay the old profile's card for a second.
        hover.close();
        hover = panels.addHover(owner, this::hover);
        profile = null;
        cache = new StorageCache();
        known.clear();
        free.clear();
        base.clear();
        stock.clear();
    }

    private void identify(String id) {
        if (id.equals(profile)) return;
        reset();
        profile = id;
        cache = StorageCache.load(tracker);
        publish();
    }

    private void publish() {
        if (profile == null) return;
        var totals = cache.totals();
        known.set(totals.known());
        free.set(totals.free());
        base.set(cache.pages().stream().mapToDouble(page -> page.value(prices::worthOf).coins()).sum());
        stock.set(new StorageStock(cache.pages().stream().sorted(Comparator.comparing(page -> page.id().key()))
                .map(StoragePage::stock).toList()));
    }

    private void read(Menu menu) {
        if (profile == null || menu.items().isEmpty()) return;
        String title = menu.title();
        if (StoragePatterns.OVERVIEW.compiled().matcher(title).matches()) {
            for (MenuItem icon : menu.items()) {
                if (StorageLayout.noPage(icon)) {
                    StorageLayout.pageAt(icon.slot()).filter(cache::remove).ifPresent(id -> tracker.removeLabel(id.key()));
                }
            }
            publish();
            return;
        }
        pageOf(title).ifPresent(id -> capture(menu, id, Map.of()));
    }

    private static Optional<PageId> pageOf(String title) {
        var ender = StoragePatterns.ENDER.compiled().matcher(title);
        if (ender.matches()) {
            String number = ender.group("page");
            return Optional.of(new PageId(Kind.ENDER, number == null ? 1 : Integer.parseInt(number)));
        }
        var backpack = StoragePatterns.BACKPACK.compiled().matcher(title);
        return backpack.matches() ? Optional.of(new PageId(Kind.BACKPACK, Integer.parseInt(backpack.group("slot"))))
                : Optional.empty();
    }

    /** The full items say what a pet or a rune sells as, and which of two equal items this one is. */
    private Element details(MenuContents contents) {
        if (profile == null || contents.menu().isEmpty()) return Element.EMPTY;
        Menu menu = contents.menu().get();
        pageOf(menu.title()).ifPresent(id -> {
            var known = new HashMap<Integer, Details>();
            // Full items omit empty slots and buttons. Pair in slot order and skip a menu that is half changed.
            var full = contents.items().iterator();
            for (var slot : menu.items()) {
                if (slot.skyblockId().isEmpty()) continue;
                if (!full.hasNext()) return;
                var item = full.next();
                if (!slot.skyblockId().get().equals(item.id())) return;
                String key = prices.priceKey(item);
                if (!key.isBlank()) known.put(slot.slot(), new Details(key,
                        item.uuid().filter(uuid -> !uuid.isBlank()).map(StorageStock::fingerprint)));
            }
            if (full.hasNext() || known.isEmpty()) return;
            // Asked again every second; the menu reading above already keeps the time.
            var before = cache.get(id).map(StoragePage::details).orElse(Map.of());
            known.keySet().removeIf(slot -> slot < StorageLayout.CONTENT_FIRST_SLOT);
            if (!before.equals(known)) capture(menu, id, known);
        });
        return Element.EMPTY;
    }

    private void capture(Menu menu, PageId id, Map<Integer, Details> details) {
        int first = StorageLayout.CONTENT_FIRST_SLOT;
        int size = menu.slots() - first;
        if (id.number() > id.kind().limit || !StorageLayout.validSize(size)) return;
        var slots = menu.items().stream().filter(item -> item.slot() >= first && item.slot() < menu.slots())
                .sorted(Comparator.comparingInt(MenuItem::slot))
                .map(item -> new Slot(item.slot() - first, item.itemId(), item.skyblockId(), item.count(), item.name(),
                        item.lore().stream().anyMatch(ItemPatterns.SOULBOUND.compiled().asMatchPredicate()),
                        Optional.ofNullable(details.get(item.slot()))))
                .toList();
        StoragePage page = new StoragePage(id, menu.title(), size, slots, clock.millis());
        var old = cache.get(id);
        if (old.isPresent()) page = page.keepDetails(old.get());
        boolean moved = old.isEmpty() || !old.get().sameItems(page);
        if (cache.put(page)) tracker.setLabel(id.key(), StorageCodec.encode(page));
        publish();
        if (moved) {
            triggers.fire(SAVED, Map.of("kind", id.kind().id, "page", (long) id.number(),
                    "used", (long) page.used(), "free", (long) page.free(), "full", page.full()));
        }
    }

    private Element hover(Menu menu, MenuItem item, boolean shift) {
        if ((!shift && settings.get(REQUIRE_SHIFT)) || StorageLayout.noPage(item)
                || !StoragePatterns.OVERVIEW.compiled().matcher(menu.title()).matches()) return Element.EMPTY;
        return StorageLayout.pageAt(item.slot()).map(id -> StorageCard.build(id,
                item.skyblockId().orElse("minecraft:ender_chest"), cache.get(id), clock.millis(),
                settings.get(STALE_HOURS), settings.get(VALUE), prices::worthOf, prices.valuation() == Valuation.NPC)).orElse(Element.EMPTY);
    }
}
