package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.AcrossWarps;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.item.MenuPanels;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.StorageStock;
import io.github.maltenn.skyblockultimate.api.price.Prices;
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
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.features.items.StorageLayout.Kind;
import io.github.maltenn.skyblockultimate.features.items.StorageLayout.PageId;
import io.github.maltenn.skyblockultimate.features.items.StoragePage.Details;
import io.github.maltenn.skyblockultimate.features.items.StoragePage.Slot;
import io.github.maltenn.skyblockultimate.api.estimate.UpgradeValue;
import io.github.maltenn.skyblockultimate.api.estimate.ItemEstimate;
import io.github.maltenn.skyblockultimate.api.item.ItemUpgrades;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.NavigableSet;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * The one memory of Backpack, Ender Chest and Rift Storage pages, shared by every feature that shows them.
 * It holds the pages of one profile, stays through warps and is saved under the tracker of the storage
 * previews, where earlier versions kept it.
 */
final class StorageStore {
    private static final AcrossWarps<StorageStore> GAMES = new AcrossWarps<>(StorageStore::new);
    private static final Id TRACKER = Id.of("items.storage_preview");
    private static final Id SAVED = Id.of("items.storage_page_saved");
    /** When each page was last open, also when nothing in it had changed; 0 for a page never opened. */
    private static final String VISITS = "visits";
    private static final long VISIT_STEP = 60_000;
    /** A vault that shows nothing for this long is empty, not still loading. */
    private static final long EMPTY_MILLIS = 1_000;

    private final List<Runnable> listeners = new ArrayList<>();
    private final NavigableMap<PageId, StoragePage> pages = new TreeMap<>();
    private final NavigableSet<PageId> unseen = new TreeSet<>();
    private final Map<PageId, Long> visits = new HashMap<>();
    /** Everyone who opened it, each with a panel provider of its own. The first one reads for all of them. */
    private final List<Object> readers = new ArrayList<>();
    /** Who uses the services below. The last one to stop lets go of them: what is kept must hold no service. */
    private final Set<Id> users = new HashSet<>();
    private Tracker tracker;
    private Triggers triggers;
    private InstantSource clock;
    private SkyblockState game;
    private Prices prices;
    private ItemUpgrades costs;
    // Full items live only in memory, bounded by the pages read on this profile.
    private final Map<PageId, Map<Integer, SkyblockItem>> sources = new HashMap<>();
    private final Map<SkyblockItem, UpgradeValue> estimates = new IdentityHashMap<>();
    private String profile;
    private boolean ready;
    private Menu last;
    /** The vault on screen while nothing lies in it: it has no buttons, so an empty one looks like one that loads. */
    private Menu bare;
    private long bareSince;
    /** The vault on screen showed an item since it was opened. */
    private boolean filled;
    private long version;
    /** The open menu's title and its page: every icon that changes asks again, twice. */
    private String title;
    private Optional<PageId> page = Optional.empty();
    private final Map<SkyblockItem, String> facts = new IdentityHashMap<>();

    private StorageStore() {}

    /** Reads every page the player opens while the feature is on, and tells it after each reading. */
    static StorageStore open(FeatureContext context, Runnable changed) {
        var store = lookUp(context);
        Values values = context.service(Values.class);
        store.listeners.add(changed);
        context.own(() -> store.listeners.remove(changed));
        context.on(ProfileChanged.class, event -> {
            if (event.previous().isPresent()) store.hide();
        });
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> id.ifPresentOrElse(store::identify, store::hide)));
        var reader = new Object();
        store.readers.add(reader);
        store.costs = ItemValue.upgrades(context);
        context.on(PricesUpdated.class, ignored -> {
            if (store.ready && store.readers.getFirst() == reader) store.reprice();
        });
        context.own(() -> store.readers.remove(reader));
        context.own(context.service(MenuPanels.class).add(context.featureId(), contents ->
                store.readers.getFirst() == reader ? store.details(contents) : Element.EMPTY));
        context.on(MenuChanged.class, event -> event.menu().ifPresentOrElse(store::read, store::closed));
        store.game.menu().ifPresent(store::read);
        return store;
    }

    /** Hears of every change. Whoever asks has a feature beside it that {@linkplain #open reads} the menus. */
    static StorageStore follow(FeatureContext context, Runnable changed) {
        var store = lookUp(context);
        store.listeners.add(changed);
        context.own(() -> store.listeners.remove(changed));
        return store;
    }

    /** The memory without reading anything into it. */
    static StorageStore lookUp(FeatureContext context) {
        Values values = context.service(Values.class);
        var store = GAMES.of(values);
        store.tracker = context.service(Trackers.class).tracker(TRACKER);
        store.triggers = context.service(Triggers.class);
        store.clock = context.service(InstantSource.class);
        store.game = context.service(SkyblockState.class);
        store.prices = context.service(Prices.class);
        Id user = context.featureId();
        if (store.users.add(user)) context.own(() -> store.leave(user));
        values.get(SkyblockValues.PROFILE_ID).ifPresentOrElse(store::identify, store::hide);
        return store;
    }

    private void leave(Id user) {
        users.remove(user);
        if (!users.isEmpty()) return;
        tracker = null;
        triggers = null;
        clock = null;
        game = null;
        prices = null;
        costs = null;
    }

    /** Whether it is known whose pages these are. */
    boolean ready() { return ready; }

    /** Changes with the pages, their contents and new sightings of individual copies. */
    long version() { return version; }

    Collection<StoragePage> pages() {
        return ready ? Collections.unmodifiableCollection(pages.values()) : List.of();
    }

    /** Free slots of all pages. The vault's locked slots cannot be told from empty ones, so it is left out. */
    int free() {
        return pages().stream().filter(page -> page.id().kind() != Kind.VAULT).mapToInt(StoragePage::free).sum();
    }

    Optional<StoragePage> get(PageId id) {
        return ready ? Optional.ofNullable(pages.get(id)) : Optional.empty();
    }

    /** Pages the Storage menu showed but nobody opened yet. */
    Collection<PageId> unseen() {
        return ready ? Collections.unmodifiableCollection(unseen) : List.of();
    }

    /** Pages saved before tooltips were kept: their lore cannot be searched until they are opened again. */
    int namesOnly() {
        return (int) pages().stream().filter(page -> page.used() > 0
                && page.slots().stream().allMatch(slot -> slot.tip().isEmpty())).count();
    }

    private void tell() {
        for (var listener : List.copyOf(listeners)) listener.run();
    }

    private void hide() {
        if (!ready) return;
        ready = false;
        last = null;
        version++;
        tell();
    }

    private void identify(String id) {
        if (ready && id.equals(profile)) return;
        if (!id.equals(profile)) load();
        profile = id;
        ready = true;
        last = null;
        version++;
        tell();
    }

    private void load() {
        sources.clear();
        estimates.clear();
        pages.clear();
        unseen.clear();
        visits.clear();
        for (String entry : tracker.label(VISITS).orElse("").split(";")) {
            int split = entry.indexOf('=');
            if (split < 0) continue;
            PageId.of(entry.substring(0, split)).ifPresent(id -> {
                try {
                    visits.put(id, Long.parseLong(entry.substring(split + 1)));
                } catch (NumberFormatException damaged) {
                    // The page itself still says when it last changed.
                }
            });
        }
        for (Kind kind : Kind.values()) {
            for (int n = 1; n <= kind.limit; n++) {
                PageId id = new PageId(kind, n);
                var page = tracker.label(id.key()).flatMap(text -> StorageCodec.decode(id, text));
                long visit = visits.getOrDefault(id, -1L);
                if (page.isPresent()) pages.put(id, page.get().seenAt(Math.max(page.get().seenMillis(), visit)));
                else if (visit >= 0) unseen.add(id);
            }
        }
    }

    private void visited(PageId id) {
        if (pages.get(id).seenMillis() - visits.getOrDefault(id, 0L) >= VISIT_STEP) saveVisits();
    }

    private void saveVisits() {
        visits.clear();
        unseen.forEach(id -> visits.put(id, 0L));
        pages.forEach((id, page) -> visits.put(id, page.seenMillis()));
        var text = new StringBuilder();
        new TreeMap<>(visits).forEach((id, millis) -> text.append(text.isEmpty() ? "" : ";").append(id.key()).append('=')
                .append(millis));
        tracker.setLabel(VISITS, text.toString());
    }

    private void read(Menu menu) {
        // Every feature hands in the same menu; the first one is enough.
        if (!ready || menu == last || menu == bare) return;
        boolean vault = StoragePatterns.VAULT.compiled().matcher(menu.title()).matches();
        if (!vault) emptied();
        if (menu.items().isEmpty()) {
            if (vault && bare == null) {
                bare = menu;
                // The last item was just taken out: nothing left to load.
                bareSince = filled ? 0 : clock.millis();
            }
            return;
        }
        bare = null;
        filled = vault && !StorageLayout.visited(menu);
        last = menu;
        if (StorageLayout.overview(menu.title())) {
            overview(menu);
            tell();
        } else {
            page(menu.title()).ifPresent(id -> capture(menu, id, Map.of()));
        }
    }

    private Optional<PageId> page(String open) {
        if (!open.equals(title)) {
            title = open;
            page = StorageLayout.page(open);
        }
        return page;
    }

    private void closed() {
        // Read the next menu's title anew: a corrected pattern may have arrived.
        title = null;
        facts.clear();
        estimates.clear();
        emptied();
    }

    /** The vault closed without having shown an item: what was remembered of it is gone. */
    private void emptied() {
        Menu vault = bare;
        bare = null;
        filled = false;
        if (vault == null || !ready || clock.millis() - bareSince < EMPTY_MILLIS) return;
        StorageLayout.page(vault.title()).filter(pages::containsKey).ifPresent(id -> capture(vault, id, Map.of()));
    }

    private void overview(Menu menu) {
        boolean changed = false;
        for (MenuItem icon : menu.items()) {
            var id = StorageLayout.pageAt(icon.slot()).orElse(null);
            if (id == null) continue;
            if (!StorageLayout.noPage(icon)) {
                changed |= !pages.containsKey(id) && (StorageLayout.named(icon) ? unseen.add(id) : unseen.remove(id));
            } else if (pages.remove(id) != null) {
                sources.remove(id);
                tracker.removeLabel(id.key());
                changed = true;
            } else {
                changed |= unseen.remove(id);
            }
        }
        if (!changed) return;
        version++;
        saveVisits();
    }

    /** The full items say what a pet or a rune sells as, and which of two equal items this one is. */
    private Element details(MenuContents contents) {
        if (!ready || contents.menu().isEmpty()) return Element.EMPTY;
        Menu menu = contents.menu().get();
        page(menu.title()).filter(id -> id.kind() != Kind.VAULT || !StorageLayout.visited(menu)).ifPresent(id -> {
            // Asked every second while the page is open, so its age counts from the moment it closed.
            if (pages.computeIfPresent(id, (same, page) -> page.seenAt(clock.millis())) != null) visited(id);
            var known = new HashMap<Integer, Details>();
            var items = new HashMap<Integer, SkyblockItem>();
            // Full items omit empty slots and buttons. Pair in slot order and skip a menu that is half changed.
            var full = contents.items().iterator();
            for (var slot : menu.items()) {
                if (slot.skyblockId().isEmpty()) continue;
                if (!full.hasNext()) return;
                var item = full.next();
                if (!slot.skyblockId().get().equals(item.id())) return;
                items.put(slot.slot(), item);
                String key = prices.priceKey(item);
                if (!key.isBlank()) known.put(slot.slot(), new Details(key,
                        item.uuid().filter(uuid -> !uuid.isBlank()).map(StorageStock::fingerprint), facts(item),
                        estimates.computeIfAbsent(item, i -> ItemEstimate.resale(i, prices, costs))));
            }
            if (full.hasNext() || known.isEmpty()) return;
            var before = get(id).map(StoragePage::details).orElse(Map.of());
            known.keySet().removeIf(slot -> slot < id.kind().first());
            if (!before.equals(known)) capture(menu, id, known);
            sources.put(id, items);
        });
        return Element.EMPTY;
    }

    private void reprice() {
        estimates.clear();
        boolean changed = false;
        for (var entry : sources.entrySet()) {
            var id = entry.getKey();
            var page = pages.get(id);
            if (page == null) continue;
            var slots = new ArrayList<Slot>();
            for (var slot : page.slots()) {
                var item = entry.getValue().get(slot.index() + id.kind().first());
                if (item != null && slot.details().isPresent()) {
                    var old = slot.details().get();
                    var value = estimates.computeIfAbsent(item, i -> ItemEstimate.resale(i, prices, costs));
                    slot = slot.with(Optional.of(new Details(old.priceKey(), old.fingerprint(), old.facts(), value)));
                }
                slots.add(slot);
            }
            if (slots.equals(page.slots())) continue;
            var updated = new StoragePage(id, page.title(), page.size(), slots, page.seenMillis());
            pages.put(id, updated);
            tracker.setLabel(id.key(), StorageCodec.encode(updated));
            version++;
            changed = true;
        }
        if (changed) tell();
    }

    /** Asked every second for every item of an open page, which are the same ones until something changes. */
    private String facts(SkyblockItem item) {
        String known = facts.get(item);
        if (known != null) return known;
        if (facts.size() > StorageLayout.MOST_SLOTS * 4) facts.clear();
        String now = ItemFacts.of(item);
        if (estimates.size() > StorageLayout.MOST_SLOTS * 4) estimates.clear();
        facts.put(item, now);
        return now;
    }

    private void capture(Menu menu, PageId id, Map<Integer, Details> details) {
        if (id.kind() == Kind.VAULT && StorageLayout.visited(menu)) return;
        int first = id.kind().first();
        // A vault of six rows keeps its last one for buttons.
        int size = Math.min(StorageLayout.MOST_SLOTS, menu.slots() - first);
        if (!StorageLayout.validSize(size)) return;
        var slots = menu.items().stream().filter(item -> item.slot() >= first && item.slot() < first + size)
                .filter(item -> id.kind() != Kind.VAULT || item.skyblockId().isPresent())
                .sorted(Comparator.comparingInt(MenuItem::slot))
                .map(item -> new Slot(item.slot() - first, item.itemId(), item.skyblockId(), item.count(), item.name(),
                        item.lore().stream().anyMatch(ItemPatterns.SOULBOUND.compiled().asMatchPredicate()),
                        item.glint(), Optional.ofNullable(details.get(item.slot())), tip(item)))
                .toList();
        StoragePage page = new StoragePage(id, menu.title(), size, slots, clock.millis());
        StoragePage old = pages.get(id);
        if (old != null) page = page.keepDetails(old);
        pages.put(id, page);
        unseen.remove(id);
        boolean moved = old == null || !old.sameItems(page);
        if (moved) sources.remove(id);
        if (moved || !old.slots().equals(page.slots())) {
            version++;
            tracker.setLabel(id.key(), StorageCodec.encode(page));
            visited(id);
        } else if (old.seenMillis() < page.seenMillis()
                && page.slots().stream().anyMatch(s -> s.details().flatMap(Details::fingerprint).isPresent())) {
            // An unchanged page can take a copy back from an older chest sighting.
            // Preserve the order even for visits a few seconds apart.
            version++;
            saveVisits();
        } else visited(id);
        tell();
        if (moved) {
            var fields = new HashMap<String, Object>(Map.of("kind", id.kind().id, "page", (long) id.number(),
                    "used", (long) page.used(), "full", page.full()));
            if (page.counted()) fields.put("free", (long) page.free());
            triggers.fire(SAVED, Map.copyOf(fields));
        }
    }

    private List<String> tip(MenuItem item) {
        var lines = game.menuTooltip(item.slot());
        if (!lines.isEmpty()) return lines;
        var plain = new ArrayList<>(List.of(item.name()));
        plain.addAll(item.lore());
        return plain;
    }
}
