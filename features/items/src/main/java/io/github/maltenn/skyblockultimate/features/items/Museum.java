package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.price.*;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.*;
import java.util.*;
import java.util.function.Supplier;

/** What {@link MuseumReading} knows, shown: the panel of missing donations, the tooltip and the question before a sale. */
@RegisterFeature(id = "items.museum")
public final class Museum implements Feature, ItemGuard.Guard, MuseumReading.Listener {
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

    private ValuePublisher<String> cheapest;
    private MenuPanels panels;
    private Prices prices;
    private CraftCosts crafts;
    private Recipes recipes;
    private ItemUpgrades items;
    private Supplier<StorageStore> storage;
    private Settings settings;
    private Element panel = Element.EMPTY;
    private String title;
    private final List<MuseumRanking.Row> ranked = new ArrayList<>();
    private String openCategory;
    private Trackers trackers;
    private CraftAccess.Inputs inputs;
    private MuseumRanking ranking;
    private long version;
    private Valuation valuation;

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
        storage = () -> StorageStore.lookUp(ctx);
        values = ctx.service(Values.class);
        trackers = ctx.service(Trackers.class);
        ProgressReading.READING.join(ctx);
        settings.get(GUARD);
        ctx.own(ctx.service(ItemGuard.class).add(ctx.featureId(), this));
        cheapest = ctx.own(values.publish(ValueKey.of("items.museum_cheapest", String.class)));
        MuseumReading.LISTENER.open(ctx, this);
        MuseumReading.READING.join(ctx);
        ctx.own(values.observe(PlayerProgress.VALUE, ignored -> refresh()));
        ctx.own(values.observe(SkyblockValues.PROFILE_MODE, ignored -> refresh()));
        ctx.on(MenuChanged.class, ignored -> refresh());
        ctx.own(ctx.service(Tooltips.class).add(ctx.featureId(), this::tooltip));
        panels = ctx.service(MenuPanels.class);
        ctx.own(panels.add(ctx.featureId(), contents ->
                settings.get(PANEL) && contents.menu().filter(menu -> menu.title().equals(title)).isPresent()
                        ? panel : Element.EMPTY, element -> Optional.ofNullable(parts.get(element))));
        ctx.own(ctx.service(SlotOverlays.class).addMenuSlots(ctx.featureId(), (button, menu) ->
                menu.type().equals("museum") && MuseumMenuRead.full(button) ? COMPLETE : Optional.empty()));
    }

    /** Null for a tick when the feature it ran for goes off, and while no profile is known. */
    private MuseumReading reading() { return MuseumReading.READING.running(values).filter(MuseumReading::ready).orElse(null); }

    @Override
    public void switched(String profile) {
        asked = profile == null ? new HashSet<>() : ASKED.of(values, profile);
        ranked.clear();
        inputs = null;
        ranking = null;
        panel = Element.EMPTY;
        parts.clear();
        cheapest.clear();
    }

    @Override
    public void changed() {
        ranking = null;
        if (!ranked.isEmpty()) rank(openCategory);
    }

    @Override
    public void opened(MuseumMenuRead page, String title) {
        this.title = title;
        rank(page.category);
    }

    @Override
    public void closed() { title = null; }

    private List<TooltipLine> tooltip(SkyblockItem item) {
        var museum = reading();
        if (museum == null) return List.of();
        var chains = museum.catalog();
        var keys = chains.keys(item.id());
        if (keys.isEmpty()) return List.of();
        if (MuseumTooltip.donated(item)) {
            museum.flag(List.of(item));
            return List.of();
        }
        if (!settings.get(TOOLTIP)) return List.of();
        for (String id : keys) {
            var entry = chains.entries.get(id);
            boolean missing = museum.missing(id);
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
        var museum = reading();
        if (action != ItemGuard.Action.SELL && action != ItemGuard.Action.SALVAGE || museum == null
                || !settings.get(GUARD) || asked.contains(museum.catalog().base(item.id())) || MuseumTooltip.donated(item)) {
            return Optional.empty();
        }
        for (String id : museum.catalog().keys(item.id())) {
            var entry = museum.catalog().entries.get(id);
            if (!entry.special() && entry.xp() > 0 && museum.missing(id)) {
                return Optional.of("not in your Museum yet, +" + entry.xp() + " XP");
            }
        }
        return Optional.empty();
    }

    @Override
    public Runnable blocked(List<SkyblockItem> stopped, ItemGuard.Action action) {
        var museum = reading();
        if (museum != null) for (var item : stopped) asked.add(museum.catalog().base(item.id()));
        return () -> { };
    }

    private void refresh() {
        if (ranked.isEmpty() || reading() == null) return;
        if (stale(CraftAccess.Inputs.read(values))) {
            rank(openCategory);
            panels.refresh();
        }
    }

    private boolean stale(CraftAccess.Inputs next) {
        return ranking == null || prices.valuation() != valuation || crafts != null && version != crafts.version()
                || !next.equals(inputs);
    }

    private void rank(String category) {
        var next = CraftAccess.Inputs.read(values);
        if (stale(next)) {
            inputs = next;
            ranking = new MuseumRanking(prices, crafts, recipes, next.build(trackers));
            valuation = prices.valuation();
            version = crafts == null ? 0 : crafts.version();
        }
        var museum = reading();
        var chains = museum.catalog();
        Set<String> owned = new HashSet<>();
        Set<String> bound = new HashSet<>();
        for (var item : museum.inventory()) {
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
        for (String id : museum.book().observed()) {
            if (!museum.missing(id)) continue;
            var entry = chains.entries.get(id);
            if (entry != null) ranked.add(ranking.row(entry, owned, bound));
        }
        ranked.sort(MuseumRanking.order(settings.get(SORT), settings.get(OWNED), settings.get(RESALE)));
        openCategory = category;
        display();
    }

    private void display() {
        var rows = new ArrayList<MuseumRanking.Row>();
        MuseumRanking.Row best = null;
        var museum = reading();
        var book = museum.book();
        long limit = settings.get(ROWS);
        for (var row : ranked) {
            String id = row.entry().id();
            if (!museum.missing(id)) continue;
            if (Double.isFinite(row.price()) && (best == null || row.price() < best.price())) best = row;
            if (rows.size() >= limit || (row.entry().bound() && settings.get(HIDE))) continue;
            if (openCategory == null || openCategory.equals(book.category(id))) rows.add(row);
        }
        if (best == null) cheapest.clear();
        else cheapest.set(best.name() + " · " + (best.cost().isEmpty() ? "" : best.cost() + " · ") + best.xp());
        parts.clear();
        panel = MuseumPanel.build(rows, book, museum.goal(), prices, settings.get(RESALE), parts);
    }
}
