package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.price.*;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.track.*;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.*;
import java.time.InstantSource;
import java.util.*;
import java.util.function.Supplier;
import static io.github.maltenn.skyblockultimate.features.items.MuseumBook.Status.*;

@RegisterFeature(id = "items.museum")
public final class Museum implements Feature, ItemGuard.Guard {
    public static final Setting<Boolean> TOOLTIP = Setting.toggle("items.museum.tooltip", true);
    public static final Setting<Boolean> SPECIAL = Setting.toggle("items.museum.tooltip_special", false).onlyIf(TOOLTIP);
    public static final Setting<Boolean> PANEL = Setting.toggle("items.museum.panel", true);
    public static final Setting<Long> ROWS = Setting.wholeNumber("items.museum.panel_rows", 8, 3, 20);
    public static final Setting<String> SORT = Setting.choice("items.museum.sort", "xp_per_coin", "xp_per_coin", "cheapest", "xp");
    public static final Setting<Boolean> OWNED = Setting.toggle("items.museum.owned_first", true);
    public static final Setting<Boolean> HIDE = Setting.toggle("items.museum.hide_soulbound", false);
    public static final Setting<Long> RESALE = Setting.wholeNumber("items.museum.resale_min", 1_000_000, 0, 10_000_000_000L);

    public static final Setting<Boolean> GUARD = Setting.toggle("items.museum.guard", false);
    static final Optional<SlotDecoration> COMPLETE =
            Optional.of(SlotDecoration.highlight(0x60000000 | SlotText.GREEN));

    /** Items already asked about in this game session, per profile. */
    private static final AcrossWarps<Set<String>> ASKED = new AcrossWarps<>(HashSet::new);
    private Set<String> asked = new HashSet<>();
    private Values values;
    private final Map<Element, PanelPart> parts = new IdentityHashMap<>();

    private final Map<String, ValuePublisher<Long>> counts = new HashMap<>();
    private ValuePublisher<Double> percent, value;
    private ValuePublisher<String> cheapest, goalName;
    private MuseumGoal goal;
    private ValuePublisher<MuseumNeeds> needs;
    private Prices prices;
    private CraftCosts crafts;
    private Recipes recipes;
    private ItemUpgrades items;
    private Tracker tracker;
    private Supplier<StorageStore> storage;
    private Settings settings;
    private InstantSource clock;
    private Triggers triggers;
    private String profile, island;
    private MuseumBook book = new MuseumBook();
    private List<MuseumEntry> catalog = List.of();
    private MuseumChains chains = new MuseumChains(catalog);
    private Set<String> covered = Set.of();
    private final Set<String> witnessed = new HashSet<>();
    private final Map<String, Boolean> categories = new HashMap<>();
    private Collection<SkyblockItem> inventory = List.of();
    private Element panel = Element.EMPTY;
    private String title;
    private boolean dirty;
    private final Map<String, MuseumBook> unsaved = new HashMap<>();
    private final List<MuseumRanking.Row> ranked = new ArrayList<>();
    private String openCategory;

    @Override
    public void activate(FeatureContext ctx) {
        items = ItemValue.upgrades(ctx);
        if (items == null) return;
        settings = ctx.service(Settings.class);
        prices = ctx.service(Prices.class);
        try {
            crafts = ctx.service(CraftCosts.class);
        } catch (IllegalStateException absent) {
            crafts = null;
        }
        try {
            recipes = ctx.service(Recipes.class);
        } catch (IllegalStateException absent) {
            recipes = null;
        }
        clock = ctx.service(InstantSource.class);
        triggers = ctx.service(Triggers.class);
        tracker = ctx.service(Trackers.class).tracker(ctx.featureId());
        storage = () -> StorageStore.lookUp(ctx);
        values = ctx.service(Values.class);
        settings.get(GUARD);
        ctx.own(ctx.service(ItemGuard.class).add(ctx.featureId(), this));
        for (String key : List.of("donated", "total", "special", "milestone", "xp", "xp_total", "goal_xp", "missing")) {
            counts.put(key, ctx.own(values.publish(ValueKey.of("items.museum_" + key, Long.class))));
        }
        percent = ctx.own(values.publish(ValueKey.of("items.museum_percent", Double.class)));
        value = ctx.own(values.publish(ValueKey.of("items.museum_value", Double.class)));
        needs = ctx.own(values.publish(MuseumNeeds.KEY));
        goalName = ctx.own(values.publish(ValueKey.of("items.museum_goal", String.class)));
        cheapest = ctx.own(values.publish(ValueKey.of("items.museum_cheapest", String.class)));
        identify(values.get(SkyblockValues.PROFILE_ID).orElse(null));
        ctx.own(values.observe(SkyblockValues.PROFILE_ID, id -> identify(id.orElse(null))));
        ctx.own(values.observe(SkyblockValues.ISLAND, mode -> {
            String next = mode.map(Islands::id).orElse("");
            if (!next.equals(island)) baseline();
            island = next;
        }));
        ctx.on(ServerChanged.class, ignored -> baseline());
        ctx.on(MenuChanged.class, event -> {
            if (event.menu().isEmpty()) title = null;
            if (profile == null || !event.contentsArrived()) return;
            var menu = event.menu().orElseThrow();
            var read = MuseumMenuRead.read(menu, catalog(), prices);
            if (read == null) return;
            if (read.panel) ranked.clear();
            apply(read);
            if (read.panel) {
                title = menu.title();
                rank(read.category);
            }
        });
        // Saved pages can be there before the item list and the prices are.
        ctx.on(PricesUpdated.class, ignored -> {
            if (profile == null) return;
            catalog();
            publish();
        });
        ctx.on(InventorySnapshot.class, snapshot -> {
            inventory = snapshot.slots().values();
            if (profile != null) flagInventory();
        });
        ctx.own(ctx.service(Tooltips.class).add(ctx.featureId(), this::tooltip));
        ctx.own(ctx.service(MenuPanels.class).add(ctx.featureId(), contents ->
                settings.get(PANEL) && contents.menu().filter(menu -> menu.title().equals(title)).isPresent()
                        ? panel : Element.EMPTY, element -> Optional.ofNullable(parts.get(element))));
        ctx.own(ctx.service(SlotOverlays.class).addMenuSlots(ctx.featureId(), (button, menu) ->
                menu.type().equals("museum") && MuseumMenuRead.full(button) ? COMPLETE : Optional.empty()));
        ctx.scheduler().every(1200, this::save);
        ctx.own((Subscription) this::save);
    }

    private MuseumChains catalog() {
        var current = items.museumEntries();
        if (current != catalog) {
            catalog = current;
            chains = new MuseumChains(current);
            covered = book.covered(chains, clock.millis());
        }
        return chains;
    }

    private void baseline() {
        witnessed.clear();
        categories.clear();
        title = null;
    }

    private void identify(String id) {
        // After a warp the id arrives after the inventory, and the next snapshot only comes with a change.
        boolean first = profile == null && id != null;
        baseline();
        // A warp withdraws the ID while the tracker still belongs to this profile, then restarts the feature.
        if (id == null) save();
        // Trackers already point at a different new profile when the observer runs.
        else if (dirty && profile != null) unsaved.put(profile, book);
        profile = id;
        asked = id == null ? new HashSet<>() : ASKED.of(values, id);
        ranked.clear();
        if (!first) inventory = List.of();
        book = id == null ? new MuseumBook() : MuseumBook.decode(tracker.label("museum").orElse(""));
        dirty = unsaved.containsKey(id);
        if (dirty) book = unsaved.remove(id);
        cheapest.clear();
        catalog();
        publish();
        if (first) flagInventory();
    }

    private void flagInventory() {
        var flags = new MuseumMenuRead();
        for (var item : inventory) flag(item, flags);
        if (!flags.states.isEmpty()) apply(flags);
    }

    private void save() {
        if (dirty && profile != null) tracker.setLabel("museum", book.encode());
        dirty = false;
    }

    private void flag(SkyblockItem item, MuseumMenuRead flags) {
        if (!MuseumTooltip.donated(item)) return;
        var keys = catalog().keys(item.id());
        if (keys.size() == 1 && book.status(keys.getFirst(), clock.millis()) != DONATED) {
            flags.states.put(keys.getFirst(), DONATED);
        }
    }

    private List<TooltipLine> tooltip(SkyblockItem item) {
        if (profile == null) return List.of();
        var keys = catalog().keys(item.id());
        if (keys.isEmpty()) return List.of();
        if (MuseumTooltip.donated(item)) {
            var flags = new MuseumMenuRead();
            flag(item, flags);
            if (!flags.states.isEmpty()) apply(flags);
            return List.of();
        }
        if (!settings.get(TOOLTIP)) return List.of();
        for (String id : keys) {
            var entry = chains.entries.get(id);
            boolean missing = !covered.contains(id) && book.status(id, clock.millis()) == MISSING;
            if (missing || entry.special()) {
                double resale = missing && settings.get(RESALE) > 0 && !entry.bound()
                        ? MuseumTooltip.resale(item, prices, items) : 0;
                return MuseumTooltip.lines(entry, missing, settings.get(SPECIAL), resale >= settings.get(RESALE) ? resale : 0);
            }
        }
        return List.of();
    }

    /** Selling or salvaging what the Museum still misses is asked about once per kind of item. */
    @Override
    public Optional<String> reason(SkyblockItem item, ItemGuard.Action action) {
        if (action != ItemGuard.Action.SELL && action != ItemGuard.Action.SALVAGE || profile == null
                || !settings.get(GUARD) || asked.contains(catalog().base(item.id())) || MuseumTooltip.donated(item)) {
            return Optional.empty();
        }
        for (String id : catalog().keys(item.id())) {
            var entry = chains.entries.get(id);
            if (!entry.special() && entry.xp() > 0 && !covered.contains(id) && book.status(id, clock.millis()) == MISSING) {
                return Optional.of("not in your Museum yet, +" + entry.xp() + " XP");
            }
        }
        return Optional.empty();
    }

    @Override
    public Runnable blocked(List<SkyblockItem> stopped, ItemGuard.Action action) {
        for (var item : stopped) asked.add(catalog().base(item.id()));
        return () -> { };
    }

    private void apply(MuseumMenuRead read) {
        long now = clock.millis();
        book.apply(read, chains, now);
        dirty = true;
        publish();
        read.complete.forEach((name, full) -> {
            if (Boolean.FALSE.equals(categories.put(name, full)) && full) {
                triggers.fire(Id.of("items.museum_category_complete"), Map.of("category", name));
            }
        });
        read.states.forEach((id, state) -> {
            if (state == MISSING && !covered.contains(id)) witnessed.add(id);
            if (state != DONATED || !witnessed.remove(id)) return;
            var entry = chains.entries.get(id);
            triggers.fire(Id.of("items.museum_donated"), Map.of("id", id, "name", MuseumRanking.name(entry, prices),
                    "xp", (long) entry.xp(), "category", entry.skill()));
        });
        witnessed.removeAll(covered);
    }

    private void count(String key, Long number) {
        if (number == null) counts.get(key).clear();
        else counts.get(key).set(number);
    }

    private void publish() {
        count("donated", book.done);
        count("total", book.total);
        count("special", book.special);
        count("milestone", book.milestone);
        goal = MuseumGoal.next(book);
        count("goal_xp", goal == null ? null : goal.left());
        if (goal == null) goalName.clear();
        else goalName.set(goal.name());
        count("xp", book.xp);
        count("xp_total", book.xpTotal);
        if (book.percent != null) percent.set(book.percent);
        else if (book.total != null && book.total > 0) percent.set(100.0 * book.done / book.total);
        else percent.clear();
        long now = clock.millis();
        covered = book.covered(chains, now);
        double worth = 0;
        long missing = 0;
        boolean known = false;
        var wanted = new HashSet<String>();
        for (String key : book.observed()) {
            var entry = chains.entries.get(key);
            if (entry == null) continue;
            var status = book.status(key, now);
            if (status == DONATED) {
                known = true;
                for (String piece : entry.pieces()) worth += prices.worthOf(piece).orElse(0);
            } else if (status == MISSING && !covered.contains(entry.id())) {
                missing++;
                wanted.addAll(entry.pieces());
                known = true;
            }
        }
        count("missing", known ? missing : null);
        if (wanted.isEmpty()) needs.clear();
        else needs.set(new MuseumNeeds(Set.copyOf(wanted), chains));
        if (worth > 0) value.set(worth);
        else value.clear();
        if (missing == 0) cheapest.clear();
        if (!ranked.isEmpty()) display();
    }

    private void rank(String category) {
        Set<String> owned = new HashSet<>();
        Set<String> bound = new HashSet<>();
        for (var item : inventory) {
            owned.add(chains.base(item.id()));
            if (MuseumTooltip.bound(item)) bound.add(chains.base(item.id()));
        }
        for (var page : storage.get().pages()) {
            for (var slot : page.slots()) slot.skyblockId().map(chains::base).ifPresent(id -> {
                owned.add(id);
                if (slot.soulbound()) bound.add(id);
            });
        }
        ranked.clear();
        long now = clock.millis();
        for (String id : book.observed()) {
            if (covered.contains(id) || book.status(id, now) != MISSING) continue;
            var entry = chains.entries.get(id);
            if (entry != null) ranked.add(MuseumRanking.row(entry, prices, crafts, recipes, owned, bound));
        }
        ranked.sort(MuseumRanking.order(settings.get(SORT), settings.get(OWNED), settings.get(RESALE)));
        openCategory = category;
        display();
    }

    private void display() {
        var rows = new ArrayList<MuseumRanking.Row>();
        MuseumRanking.Row best = null;
        long now = clock.millis();
        long limit = settings.get(ROWS);
        for (var row : ranked) {
            String id = row.entry().id();
            if (covered.contains(id) || book.status(id, now) != MISSING) continue;
            if (Double.isFinite(row.price()) && (best == null || row.price() < best.price())) best = row;
            if (rows.size() >= limit || (row.entry().bound() && settings.get(HIDE))) continue;
            if (openCategory == null || openCategory.equals(book.category(id))) rows.add(row);
        }
        if (best == null) cheapest.clear();
        else cheapest.set(best.name() + " · " + (best.cost().isEmpty() ? "" : best.cost() + " · ") + best.xp());
        parts.clear();
        panel = MuseumPanel.build(rows, book, goal, prices, settings.get(RESALE), parts);
    }
}
