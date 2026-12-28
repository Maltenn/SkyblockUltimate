package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.ChestProfitLedger.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.item.MenuPanels;
import io.github.maltenn.skyblockultimate.api.item.SackStock;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.item.SlotOverlays;
import io.github.maltenn.skyblockultimate.api.price.AuctionFees;
import io.github.maltenn.skyblockultimate.api.price.BazaarTax;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.price.SaleFees;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.InstantSource;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalLong;
import java.util.Set;
import java.util.stream.Collectors;

@RegisterFeature(id = "dungeons.chest_profit")
public final class ChestProfit implements Feature {
    private static final TitleMatch TITLE_MATCH = new TitleMatch(ChestProfitPatterns.CHEST_TITLE);
    private static final String PREFIX = "dungeons.chest_profit.";
    private static final String FEATHER = "KISMET_FEATHER";
    private static final int GOLD = 0xFFCF55;
    public static final Setting<Boolean> PANEL = Setting.toggle(PREFIX + "panel", true);
    public static final Setting<Boolean> BREAKDOWN = Setting.toggle(PREFIX + "breakdown", true).more().onlyIf(PANEL);
    public static final Setting<Boolean> HOVER = Setting.toggle(PREFIX + "hover", true);
    public static final Setting<Boolean> SLOT_MARKS = Setting.toggle(PREFIX + "slot_marks", true);
    public static final Setting<Boolean> ESSENCE = Setting.toggle(PREFIX + "essence", true);
    public static final Setting<String> PRICE = Setting.choice(PREFIX + "price", "auto", "auto", "sell", "buy");
    public static final Setting<Boolean> STEADY_PRICES = Setting.toggle(PREFIX + "steady_prices", true).more();
    public static final Setting<Boolean> KEY_ADVICE = Setting.toggle(PREFIX + "key_advice", true);
    public static final Setting<Long> KEY_MARGIN = Setting.wholeNumber(PREFIX + "key_margin", 0, 0, 100_000_000).onlyIf(KEY_ADVICE);
    public static final Setting<Boolean> KISMET_COST = Setting.toggle(PREFIX + "kismet_cost", true);
    public static final Setting<Long> REROLL_BELOW = Setting.wholeNumber(PREFIX + "reroll_below", 0, 0, 1_000_000_000);
    public static final Setting<Long> KEEP_FROM = Setting.wholeNumber(PREFIX + "keep_from", 5_000_000, 0, 10_000_000_000L);
    public static final Setting<Boolean> FEATHERS = Setting.toggle(PREFIX + "feathers", true);
    public static final Setting<String> FAVORITES = Setting.text(PREFIX + "favorites", "");
    public static final Setting<Long> ALERT_VALUE = Setting.wholeNumber(PREFIX + "alert_value", 0, 0, 10_000_000_000L);

    public static final ValueKey<String> BEST = ValueKey.of("dungeon.chest_best", String.class);
    public static final ValueKey<Long> BEST_PROFIT = ValueKey.of("dungeon.chest_best_profit", Long.class);
    public static final ValueKey<String> SECOND = ValueKey.of("dungeon.chest_second", String.class);
    public static final ValueKey<Long> OPEN_PROFIT = ValueKey.of("dungeon.chest_open_profit", Long.class);
    public static final ValueKey<Boolean> INCOMPLETE = ValueKey.of("dungeon.chest_incomplete", Boolean.class);
    public static final ValueKey<Boolean> REROLLED = ValueKey.of("dungeon.chest_rerolled", Boolean.class);

    private final Map<String, ChestProfitReader.Chest> tally = new LinkedHashMap<>();
    private final Set<String> alerted = new HashSet<>();
    private final Map<Integer, String> icons = new HashMap<>();
    private final Map<Integer, SlotDecoration> marks = new HashMap<>();
    private final Map<Integer, Element> hover = new HashMap<>();
    private final Map<ValueKey<?>, ValuePublisher<?>> publishers = new HashMap<>();
    private Values values;
    private Prices prices;
    private Triggers triggers;
    private Settings settings;
    private ChestClaims claims;
    private Menu menu;
    private Subscription views;
    private MenuContents snapshot;
    private Element panel;
    private String title;
    private String floor;
    private String current;
    private boolean ready;
    private boolean npc;
    private InstantSource clock;
    private long carried = -1;

    @Override
    public void activate(FeatureContext context) {
        values = context.service(Values.class);
        clock = context.service(InstantSource.class);
        carried = -1;
        prices = context.service(Prices.class);
        settings = context.service(Settings.class);
        triggers = context.service(Triggers.class);
        for (var key : List.of(BEST, BEST_PROFIT, SECOND, OPEN_PROFIT, INCOMPLETE, REROLLED)) {
            publishers.put(key, context.own(values.publish(key)));
        }
        claims = new ChestClaims(context);
        reset();
        context.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> reset()));
        context.own(values.observe(SkyblockValues.SERVER, ignored -> reset()));
        context.own(values.observe(SkyblockValues.ISLAND, mode -> {
            String island = Islands.id(mode.orElse(""));
            if (!island.equals("dungeon") && !island.equals("dungeon_hub")) reset();
        }));
        bind(context);
        context.own(values.observe(ChestReveal.ACTIVE, ignored -> invalidate(context)));
        context.own((Subscription) () -> views.close());
        context.on(InventorySnapshot.class, event -> {
            long count = 0;
            for (var item : event.slots().values()) if (item.id().equals(FEATHER)) count += item.count();
            if (count == carried) return;
            carried = count;
            invalidate(context);
        });
        context.own(values.observe(SackStock.STOCK, ignored -> {
            if (menu != null) invalidate(context);
        }));
        context.on(MenuChanged.class, event -> change(event.menu().orElse(null)));
        context.on(PricesUpdated.class, ignored -> invalidate(context));
        for (var fee : List.of(BazaarTax.PERCENT, AuctionFees.CLAIM_PERCENT))
            context.own(values.observe(fee, ignored -> invalidate(context)));
        for (var setting : List.of(PANEL, BREAKDOWN, HOVER, SLOT_MARKS, ESSENCE, PRICE, STEADY_PRICES,
                KEY_ADVICE, KEY_MARGIN, KISMET_COST, REROLL_BELOW, KEEP_FROM, FEATHERS, FAVORITES, ALERT_VALUE)) {
            context.own(settings.onChange(setting, ignored -> invalidate(context)));
        }
        change(context.service(SkyblockState.class).menu().orElse(null));
    }

    // All three registries cache by menu, independently of prices and settings.
    private void invalidate(FeatureContext context) {
        if (menu == null) return;
        refresh();
        views.close();
        bind(context);
    }

    private void bind(FeatureContext context) {
        var panels = context.service(MenuPanels.class);
        var card = panels.add(context.featureId(), this::panel);
        var detail = panels.addHover(context.featureId(), (m, item, shift) ->
                m.equals(menu) ? hover.getOrDefault(item.slot(), Element.EMPTY) : Element.EMPTY);
        var slots = context.service(SlotOverlays.class).addMenuSlots(context.featureId(), (item, m) ->
                m.equals(menu) ? Optional.ofNullable(marks.get(item.slot())) : Optional.empty());
        views = () -> {
            card.close();
            detail.close();
            slots.close();
        };
    }

    private void clearView() {
        menu = null;
        snapshot = null;
        panel = Element.EMPTY;
        current = null;
        icons.clear();
        hover.clear();
        marks.clear();
        set(OPEN_PROFIT, null);
    }

    private void reset() {
        clearView();
        title = null;
        floor = "";
        ready = false;
        alerted.clear();
        tally.clear();
        claims.reset();
        publishers.values().forEach(ValuePublisher::clear);
    }

    private void change(Menu next) {
        clearView();
        claims.menu(next == null ? "" : next.title());
        if (next == null) return;
        if (next.type().equals("croesus")) {
            reset();
        } else if (next.type().equals("dungeon_rewards")) {
            if (title != null && !title.equals(next.title())) reset();
            title = next.title();
            String named = floor(title);
            if (!named.isEmpty()) floor = named;
            for (var item : next.items()) {
                ChestProfitReader.icon(item).ifPresent(chest -> {
                    icons.put(item.slot(), chest.tier());
                    tally.put(chest.tier(), chest);
                });
            }
            if (icons.isEmpty()) return;
            menu = next;
            refresh();
        } else if (TITLE_MATCH.test(next.title().strip())) {
            menu = next;
        }
    }

    /** {@code F7} or {@code M7} for the title of a run's chest list, else empty. */
    static String floor(String title) {
        var match = CroesusLore.FLOOR.compiled().matcher(title.strip());
        return !match.matches() ? "" : (ChestProfitReader.matches(CroesusLore.MASTER, title) ? "M" : "F")
                + Roman.parse(match.group(1)).orElse(0);
    }

    static Options options(Settings settings) {
        return new Options(settings.get(ESSENCE), settings.get(PRICE).equals("buy"), settings.get(STEADY_PRICES),
                settings.get(KISMET_COST), settings.get(KEY_ADVICE), settings.get(KEY_MARGIN));
    }

    // Full stack attributes are supplied only here. Each changed snapshot is consumed once.
    private Element panel(MenuContents contents) {
        if (menu == null || !menu.equals(contents.menu().orElse(null))) return Element.EMPTY;
        if (!menu.type().equals("dungeon_rewards") && !contents.equals(snapshot)) {
            snapshot = contents;
            ChestProfitReader.open(contents).ifPresent(chest -> {
                current = chest.tier();
                tally.put(current, chest);
                refresh();
            });
        }
        if (!menu.type().equals("dungeon_rewards") && values.get(ChestReveal.ACTIVE).orElse(false)) {
            return Element.EMPTY;
        }
        if (npc != npc(prices, settings.get(PRICE))) refresh();
        return panel;
    }

    private void refresh() {
        if (menu == null || (current == null && !menu.type().equals("dungeon_rewards"))) return;
        var options = options(settings);
        npc = npc(prices, settings.get(PRICE));
        var ranking = rank(tally.values(), market(prices, options, npc, SaleFees.of(values)), options);
        // The choice counts what a sale leaves; the tracker takes loot at its price, like every other one.
        claims.see(rank(tally.values(), market(prices, options, npc, SaleFees.NONE), options).rows());
        var favorites = new RareRewardList(settings.get(FAVORITES));
        var starred = tally.values().stream().flatMap(c -> c.drops().stream()).filter(d -> favorites.rare(d.name(), OptionalDouble.empty(), 0))
                .map(ChestProfitReader.Drop::label).collect(Collectors.toSet());
        var open = ranking.rows().stream().filter(r -> r.tier().equals(current)).findFirst().orElse(null);
        var tiers = ChestProfitPatterns.TIERS;
        boolean hint = open != null && ranking.hint(open, settings.get(REROLL_BELOW),
                tally.keySet().stream().noneMatch(t -> tiers.indexOf(t) > tiers.indexOf(current)));
        boolean keep = open != null && keep(open, settings.get(KEEP_FROM),
                open.lines().stream().anyMatch(l -> starred.contains(l.name())));
        var notes = new ChestProfitCard.Notes(npc, keep, line -> starred.contains(line.name()),
                feathers());
        panel = settings.get(PANEL) ? ChestProfitCard.panel(ranking, floor, open, settings.get(BREAKDOWN), hint, notes)
                : Element.EMPTY;
        marks.clear();
        hover.clear();
        icons.forEach((slot, tier) -> {
            var row = ranking.rows().stream().filter(r -> r.tier().equals(tier)).findFirst().orElseThrow();
            var mark = Croesus.decorate(row, ranking, settings.get(SLOT_MARKS));
            boolean star = row.lines().stream().anyMatch(l -> starred.contains(l.name()));
            marks.put(slot, star ? mark.withCorner(ChestProfitCard.STAR, GOLD) : mark);
            // The panel already lists the best chest line by line.
            boolean listed = settings.get(PANEL) && settings.get(BREAKDOWN) && open == null && ChestProfitCard.listed(ranking, row);
            if (settings.get(HOVER) && !listed) hover.put(slot, ChestProfitCard.hover(row, notes));
        });
        // While a chest is being revealed, a mark would tell what is in it.
        if (open != null && !values.get(ChestReveal.ACTIVE).orElse(false)) {
            for (var item : menu.items()) {
                String name = item.name().strip();
                if (keep && settings.get(SLOT_MARKS) && ChestProfitReader.matches(ChestProfitPatterns.REROLL_BUTTON, name)) {
                    marks.put(item.slot(), SlotDecoration.highlight(0x70F7768E));
                } else if (notes.feathers().isPresent() && settings.get(SLOT_MARKS) && !tally.get(current).rerolled()
                        && ChestProfitReader.matches(ChestProfitPatterns.REROLL_BUTTON, name)) {
                    long left = notes.feathers().getAsLong();
                    marks.put(item.slot(), SlotDecoration.text(Long.toString(left), left == 0 ? 0xF7768E : 0xFFFFFF));
                } else if (favorites.rare(ChestProfitReader.drop(name).name(), OptionalDouble.empty(), 0)) {
                    marks.put(item.slot(), SlotDecoration.corner(ChestProfitCard.STAR, GOLD));
                }
            }
        }
        var best = ranking.best();
        set(BEST, best == null ? null : best.tier());
        set(BEST_PROFIT, best == null ? null : best.profit());
        set(SECOND, ranking.second() == null ? null : ranking.second().tier());
        set(OPEN_PROFIT, open == null || !open.knownCost() ? null : open.profit());
        set(INCOMPLETE, ranking.rows().stream().anyMatch(r -> !r.complete()));
        set(REROLLED, tally.values().stream().anyMatch(ChestProfitReader.Chest::rerolled));
        if (!ready && open == null && marks.size() == menu.items().stream()
                .filter(i -> ChestProfitReader.matches(ChestProfitPatterns.CHEST_NAME, i.name())).count()) {
            ready = true;
            triggers.fire(Id.of("dungeon.chest_profit_ready"), Map.of("best", best == null ? "" : best.tier(),
                    "profit", best == null ? 0L : best.profit(), "chests", marks.size(), "floor", floor));
        }
        long threshold = settings.get(ALERT_VALUE);
        if (threshold == 0) return;
        for (var r : ranking.rows()) {
            // Display-only drops and real stacks can arrive in different orders.
            var occurrences = new HashMap<String, Integer>();
            for (var line : r.lines()) {
                int copy = occurrences.merge(line.name(), 1, Integer::sum);
                if (line.value() >= threshold && alerted.add(r.tier() + "/" + copy + "/" + line.name())) {
                    triggers.fire(Id.of("dungeon.chest_valuable"),
                            Map.of("name", line.name(), "value", Math.round(line.value())));
                }
            }
        }
    }

    /** Kismet Feathers you carry and have in the sacks. Unknown until the inventory was read. */
    private OptionalLong feathers() {
        if (!settings.get(FEATHERS) || carried < 0) return OptionalLong.empty();
        return OptionalLong.of(carried + DungeonStock.reading(values, FEATHER, "Kismet Feather", clock.millis())
                .map(SackStock.Entry::amount).orElse(0L));
    }

    @SuppressWarnings("unchecked")
    private <T> void set(ValueKey<T> key, T next) {
        if (Objects.equals(values.get(key).orElse(null), next)) return;
        var publisher = (ValuePublisher<T>) publishers.get(key);
        if (next == null) publisher.clear();
        else publisher.set(next);
    }
}
