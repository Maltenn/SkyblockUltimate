package io.github.maltenn.skyblockultimate.features.combat;

import static io.github.maltenn.skyblockultimate.features.combat.KuudraChest.*;
import static io.github.maltenn.skyblockultimate.features.combat.KuudraChestValue.*;
import static io.github.maltenn.skyblockultimate.features.combat.KuudraProfitPatterns.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.hud.*;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.price.*;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.track.*;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.*;
import java.time.InstantSource;
import java.util.*;

@RegisterFeature(id = "combat.kuudra_profit", islands = {"crimson_isle", "kuudras_hollow", "kuudra"})
public final class KuudraProfit implements Feature {
    private static final String ID = "combat.kuudra_profit";
    public static final Setting<Boolean> CARD = Setting.toggle(ID + ".card", true);
    public static final Setting<Boolean> PANEL = Setting.toggle(ID + ".panel", true);
    public static final Setting<Boolean> SLOT_MARKS = Setting.toggle(ID + ".slot_marks", true);
    public static final Setting<Boolean> DIM_FINISHED = Setting.toggle(ID + ".dim_finished", true);
    public static final Setting<Boolean> ESSENCE = Setting.toggle(ID + ".essence", true);
    public static final Setting<String> SALVAGE = Setting.choice(ID + ".salvage", "compare", "compare", "off");
    public static final Setting<Boolean> PET_BONUS = Setting.toggle(ID + ".pet_bonus", true).more();
    public static final Setting<Long> EXTRA = Setting.wholeNumber(ID + ".extra_essence_percent", 0, 0, 50).more();
    public static final Setting<String> KEY_COST = Setting.choice(ID + ".key_cost", "full", "full", "coins", "off");
    public static final Setting<Boolean> KISMET_COST = Setting.toggle(ID + ".kismet_cost", true).more();
    public static final Setting<Long> REROLL_BELOW = Setting.wholeNumber(ID + ".reroll_below", 0, 0, 1_000_000_000).more();
    public static final Setting<String> FAVORITES = Setting.text(ID + ".favorites", "");
    /** What the pin key asks for in an open Kuudra chest. */
    public static final String STAR = "star";
    public static final Setting<Long> SECONDS = Setting.wholeNumber(ID + ".result_seconds", 30, 0, 300).more();

    public static final ValueKey<Long> CHEST = ValueKey.of(ID + "_chest", Long.class);
    public static final ValueKey<Long> SALVAGE_NET = ValueKey.of(ID + "_salvage_net", Long.class);
    public static final ValueKey<Long> SALVAGE_GAIN = ValueKey.of(ID + "_salvage_gain", Long.class);
    static final ValueKey<AttributeLevels> ATTR = ValueKey.of("foraging.attr_table", AttributeLevels.class);
    public static final ValueKey<Long> CHEST_VALUE = ValueKey.of(ID + "_chest_value", Long.class);
    public static final ValueKey<Long> COST_VALUE = ValueKey.of(ID + "_key_cost", Long.class);
    public static final ValueKey<Long> LAST_RUN = ValueKey.of(ID + "_last_run", Long.class);
    public static final ValueKey<Long> SESSION = ValueKey.of(ID + "_session", Long.class);
    public static final ValueKey<Long> SESSION_RUNS = ValueKey.of(ID + "_session_runs", Long.class);
    public static final ValueKey<Long> PER_RUN = ValueKey.of(ID + "_per_run", Long.class);
    public static final ValueKey<Long> PER_HOUR = ValueKey.of(ID + "_per_hour", Long.class);
    public static final ValueKey<Long> TOTAL = ValueKey.of(ID + "_total", Long.class);
    public static final ValueKey<Boolean> INCOMPLETE = ValueKey.of(ID + "_incomplete", Boolean.class);
    static final ValueKey<Boolean> RECENT = ValueKey.of(ID + "_recent", Boolean.class);
    private static final ValueKey<KuudraProfitCard.Card> HUD = ValueKey.of(ID + "_hud", KuudraProfitCard.Card.class);
    private final Map<ValueKey<?>, ValuePublisher<?>> outputs = new HashMap<>();
    private final Map<String, Chest> seen = new LinkedHashMap<>();
    private final Set<String> claimed = new HashSet<>();
    private static final Optional<SlotDecoration> DIMMED = Optional.of(SlotDecoration.highlight(0x90000000));
    private final Set<Integer> finishedRuns = new HashSet<>();
    private Menu runList;
    private final Map<String, Result> offered = new HashMap<>();
    private final Map<List<String>, Chest> icons = new LinkedHashMap<>();
    private final Map<List<String>, Optional<SlotDecoration>> marks = new HashMap<>();
    /** Rewards of a chest seen after its reroll: the run menu does not say so itself. */
    private final Set<List<Drop>> rerolled = new HashSet<>();
    private final Map<Integer, Optional<SlotDecoration>> stars = new HashMap<>();
    private Menu starred;
    private Alerts alerts;
    private KuudraFavorites favorites = KuudraFavorites.NONE;
    private final Object[] patterns = new Object[ALL.size()];
    private final Map<Chest, Result> announced = new HashMap<>();
    private Settings settings;
    private Values values;
    private Triggers triggers;
    private Prices prices;
    private ItemUpgrades upgrades;
    private PetHistory history;
    private Tracker tracker, keys;
    private InstantSource clock;
    private Subscription views;
    private KuudraLedger ledger;
    private record UnidentifiedClaim(KeyTier tier, long net, long time) {}
    private final List<UnidentifiedClaim> unidentified = new ArrayList<>();
    private KeyBook book;
    private boolean hollow;
    private String server;
    private KeyTier run;
    private InventorySnapshot inventory;
    private Result pending, last;
    private long armedAt, recentAt;
    private Menu menu;
    private Chest button, current;
    private MenuContents snapshot;
    private Valuation valuation;
    private Element panel = Element.EMPTY;

    @Override
    public void activate(FeatureContext context) {
        values = context.service(Values.class);
        settings = context.service(Settings.class);
        triggers = context.service(Triggers.class);
        alerts = context.service(Alerts.class);
        favorites = KuudraFavorites.parse(settings.get(FAVORITES));
        context.own(settings.onChange(FAVORITES, text -> {
            favorites = KuudraFavorites.parse(text);
            starred = null;
            invalidate(context);
        }));
        context.on(ItemKeyPressed.class, this::star);
        prices = context.service(Prices.class);
        try {
            upgrades = context.service(ItemUpgrades.class);
        } catch (IllegalStateException unavailable) {
            upgrades = null;
        }
        history = context.service(PetHistory.class);
        tracker = context.service(Trackers.class).tracker(context.featureId());
        keys = context.service(Trackers.class).tracker(Id.of("combat.kuudra_keys"));
        clock = context.service(InstantSource.class);
        for (var key : List.of(CHEST, CHEST_VALUE, COST_VALUE, LAST_RUN, SESSION, SESSION_RUNS,
                PER_RUN, PER_HOUR, TOTAL, INCOMPLETE, RECENT, HUD, SALVAGE_NET, SALVAGE_GAIN))
            outputs.put(key, context.own(values.publish(key)));
        context.own(context.service(Hud.class).add(HudWidget.builder(ID).hiddenByDefault().name("Kuudra profit")
                .placement(Placement.below(Id.of("combat.kuudra_keys"), 4)).show(Show.WHEN_ACTIVE)
                .happening(v -> v.get(RECENT).orElse(false))
                .content(v -> v.get(HUD).map(card -> v.get(HudWidget.EXPANDED).orElse(false)
                        ? card.expanded() : card.normal()).orElse(Element.EMPTY))
                .preview(HUD, KuudraProfitCard.preview()).preview(RECENT, true).build()));
        bind(context);
        context.own((Subscription) () -> views.close());
        context.on(ProfileChanged.class, change -> {
            if (change.previous().isPresent()) {
                unidentified.clear();
                reload();
            } else readBook();
        });
        var state = context.service(SkyblockState.class);
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> {
            reload();
            if (id.isPresent()) {
                sidebar(state.sidebar());
                change(state.menu().orElse(null));
            }
        }));
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> arrive()));
        context.own(values.observe(SkyblockValues.SERVER, id -> id.ifPresent(next -> {
            if (hollow && server != null && !server.equals(next)) arrive();
            server = next;
        })));
        context.on(SidebarChanged.class, event -> sidebar(event.sidebar()));
        context.on(MenuChanged.class, event -> change(event.menu().orElse(null)));
        context.on(InventorySnapshot.class, this::inventory);
        context.own(context.service(ChatPatterns.class).on(context.featureId(), CANNOT_AFFORD, ignored -> pending = null));
        context.on(PricesUpdated.class, ignored -> invalidate(context));
        for (var fee : List.of(BazaarTax.PERCENT, AuctionFees.CLAIM_PERCENT))
            context.own(values.observe(fee, ignored -> {
                if (menu != null) invalidate(context);
            }));
        context.own(values.observe(ATTR, ignored -> {
            if (menu != null) invalidate(context);
        }));
        for (var setting : List.of(CARD, PANEL, SLOT_MARKS, DIM_FINISHED, ESSENCE, PET_BONUS, EXTRA, KEY_COST, SECONDS, SALVAGE,
                KISMET_COST, REROLL_BELOW))
            context.own(settings.onChange(setting, ignored -> invalidate(context)));
        context.scheduler().every(20, this::tick);
        reload();
        sidebar(state.sidebar());
        change(state.menu().orElse(null));
    }

    private void bind(FeatureContext context) {
        var panels = context.service(MenuPanels.class).add(context.featureId(), this::panel);
        var slots = context.service(SlotOverlays.class).addIcons(context.featureId(), this::mark);
        var runs = context.service(SlotOverlays.class).addMenuSlots(context.featureId(), this::finished);
        var marked = context.service(SlotOverlays.class).addMenuSlots(context.featureId(), this::favorite);
        views = () -> {
            marked.close();
            panels.close();
            runs.close();
            slots.close();
        };
    }

    private void invalidate(FeatureContext context) {
        if (settings.get(SALVAGE).equals("off")) {
            set(SALVAGE_NET, null);
            set(SALVAGE_GAIN, null);
        }
        if (menu != null) {
            refresh(false);
        }
        if (menu != null || runList != null) {
            // Slot marks are kept per menu until their provider is new.
            views.close();
            bind(context);
            runList = null;
        }
        hud();
    }

    /** Whether the pin key stars a reward in this menu instead of pinning a sack item. */
    public static boolean chestMenu(Menu menu) {
        return LineMatcher.once(CHEST_TITLE, menu.title().strip()) != null;
    }

    private void star(ItemKeyPressed event) {
        if (!event.action().equals(STAR) || button == null) return;
        String name = label(event.name(), event.lore());
        // Only what is a reward here: not the buttons, the glass or an item of your own.
        if (name.isEmpty() || current == null || current.drops().stream().noneMatch(d -> d.name().equals(name)
                || d.name().contains("(" + name + ")") || d.name().equals(event.name().strip()))) {
            alerts.urgent("Point at a reward", 2);
            return;
        }
        var next = favorites.toggle(name);
        boolean added = next.names().size() > favorites.names().size();
        settings.set(FAVORITES, next.text());
        alerts.urgent((added ? "★ " : "No longer a favorite: ") + name, 2);
    }

    private Optional<SlotDecoration> favorite(MenuItem item, Menu shown) {
        if (shown != menu || button == null || favorites.names().isEmpty() || !settings.get(SLOT_MARKS))
            return Optional.empty();
        if (shown != starred) {
            starred = shown;
            stars.clear();
        }
        return stars.computeIfAbsent(item.slot(), ignored -> favorites.has(label(item.name(), item.lore()))
                ? Optional.of(KuudraProfitCard.STAR) : Optional.empty());
    }

    private boolean identified() {
        return values.get(SkyblockValues.PROFILE_ID).isPresent();
    }

    private void readBook() {
        book = identified() ? KeyBook.decode(keys.label("book").orElse("")) : new KeyBook();
    }

    private void reload() {
        // Until the ID arrives the tracker can still point at the previous profile.
        readBook();
        ledger = identified() ? KuudraLedger.load(tracker) : new KuudraLedger();
        if (identified()) {
            for (var claim : unidentified) {
                ledger.claim(claim.tier(), claim.net(), claim.time());
                ledger.save(tracker);
            }
            unidentified.clear();
        }
        outputs.values().forEach(ValuePublisher::clear);
        arrive();
        totals();
    }

    private void arrive() {
        hollow = values.get(SkyblockValues.ISLAND).map(Islands::id).filter("kuudras_hollow"::equals).isPresent();
        server = null;
        run = null;
        inventory = null;
        pending = last = null;
        seen.clear();
        rerolled.clear();
        claimed.clear();
        offered.clear();
        change(null);
        for (var key : List.of(CHEST, CHEST_VALUE, COST_VALUE, INCOMPLETE, RECENT, HUD, SALVAGE_NET, SALVAGE_GAIN))
            outputs.get(key).clear();
    }

    private void sidebar(Sidebar sidebar) {
        if (!hollow || run != null) return;
        for (String line : sidebar.lines()) {
            var tier = KuudraPatterns.TIER.compiled().matcher(line);
            if (tier.matches()) {
                run = KeyTier.byNumber(Integer.parseInt(tier.group("tier")));
                server = values.get(SkyblockValues.SERVER).orElse(null);
                return;
            }
        }
    }

    private void change(Menu next) {
        boolean sameRunMenu = menu != null && next != null && next.type().equals("kuudra_rewards")
                && menu.title().equals(next.title()) && !next.items().isEmpty();
        if (!hollow && !sameRunMenu) {
            offered.clear();
            claimed.clear();
        }
        if (next != null && next.equals(menu)) {
            menu = next;
            checkCache();
            return;
        }
        menu = null;
        snapshot = null;
        button = current = null;
        panel = Element.EMPTY;
        icons.clear();
        marks.clear();
        announced.clear();
        if (next == null) return;
        boolean rewards = next.type().equals("kuudra_rewards");
        var title = LineMatcher.once(CHEST_TITLE, next.title().strip());
        if (!rewards && title == null) return;
        readBook();
        menu = next;
        for (int i = 0; i < patterns.length; i++) patterns[i] = ALL.get(i).compiled();
        if (!rewards) {
            button = button(menu, title.group("kind"), run == null ? book.lastRun : run);
            if (button != null && button.rerolled()) rerolled.add(button.drops());
            if (hollow && button != null && button.key() != null) run = button.key();
            return;
        }
        var detail = RUN_TIER.compiled().matcher(next.titleDetail().orElse(""));
        if (!detail.matches()) return;
        var tier = tier(detail.group("tier"));
        for (var item : next.items()) {
            var icon = CHEST_ICON.compiled().matcher(item.name().strip());
            if (icon.matches()) icons.computeIfAbsent(item.lore(), lines -> {
                var chest = lore(icon.group("kind"), tier, lines);
                return chest != null && chest.paid() && rerolled.contains(chest.drops()) ? chest.afterReroll() : chest;
            });
        }
        refresh(true);
    }

    private void checkCache() {
        for (int i = 0; i < patterns.length; i++) {
            if (patterns[i] != ALL.get(i).compiled()) {
                var previous = menu;
                menu = null;
                change(previous);
                return;
            }
        }
        if (valuation != prices.valuation()) refresh(false);
    }

    private Optional<SlotDecoration> mark(String name, List<String> lore, Menu shown) {
        if (shown != menu || icons.isEmpty()) return Optional.empty();
        checkCache();
        return marks.getOrDefault(lore, Optional.empty());
    }

    /** A run in the list at Vesuvius with nothing left to open. */
    private Optional<SlotDecoration> finished(MenuItem item, Menu shown) {
        if (!settings.get(DIM_FINISHED) || !shown.type().equals("vesuvius") && !shown.type().equals("croesus"))
            return Optional.empty();
        if (shown != runList) {
            runList = shown;
            finishedRuns.clear();
            var done = FINISHED.compiled();
            for (var run : shown.items()) {
                if (RUN.compiled().matcher(run.name().strip()).matches()
                        && run.lore().stream().anyMatch(line -> done.matcher(line.strip()).matches()))
                    finishedRuns.add(run.slot());
            }
        }
        return finishedRuns.contains(item.slot()) ? DIMMED : Optional.empty();
    }

    private Element panel(MenuContents contents) {
        if (menu == null || !menu.equals(contents.menu().orElse(null))) return Element.EMPTY;
        checkCache();
        if (button != null && !contents.equals(snapshot)) {
            snapshot = contents;
            current = stacks(button, contents);
            refresh(true);
        }
        return panel;
    }

    private void refresh(boolean view) {
        valuation = prices.valuation();
        marks.clear();
        if (current == null && icons.isEmpty()) return;
        var leech = values.get(ATTR).map(table -> table.byShard().get("SHARD_LAVA_LEECH"))
                .filter(AttributeLevels.Level::enabled).map(level -> Math.clamp(level.level(), 0, 10)).orElse(0);
        double bonus = Math.max(settings.get(EXTRA), leech);
        if (settings.get(PET_BONUS)) bonus += bonus(Profiles.key(values).flatMap(history::last).orElse(null));
        var options = new Options(settings.get(ESSENCE), bonus, settings.get(KEY_COST),
                settings.get(SALVAGE).equals("compare"), upgrades, settings.get(KISMET_COST), favorites, SaleFees.of(values));
        var results = new ArrayList<Result>();
        Result open = null;
        if (current != null) {
            if (hollow) seen.put(current.kind(), current);
            for (var chest : hollow ? seen.values() : List.of(current)) {
                var result = price(chest, prices, book, options);
                results.add(result);
                if (chest == current) open = result;
            }
        } else {
            for (var chest : icons.values()) results.add(price(chest, prices, book, options));
        }
        long best = Long.MIN_VALUE;
        for (var result : results) if (result.complete()) best = Math.max(best, result.gain());
        if (open == null && settings.get(SLOT_MARKS)) {
            int index = 0;
            for (var lines : icons.keySet())
                marks.put(lines, Optional.of(KuudraProfitCard.mark(results.get(index++), best)));
        }
        panel = settings.get(PANEL) ? KuudraProfitCard.panel(results, open, best,
                settings.get(REROLL_BELOW), KuudraChestValue.feather(prices)) : Element.EMPTY;
        for (var result : results) {
            if (open != null && open != result) continue;
            publish(result);
            if (view && hollow && open != null) recentAt = clock.millis();
            if (hollow && open != null || !hollow && open == null) observe(result, view);
        }
        hud();
    }

    private void publish(Result result) {
        last = result;
        set(CHEST, result.net());
        set(SALVAGE_NET, result.salvageNet());
        set(SALVAGE_GAIN, result.salvageNet() == null ? null : result.salvageNet() - result.net());
        set(CHEST_VALUE, result.value());
        set(COST_VALUE, result.cost());
        set(INCOMPLETE, !result.complete());
        var chest = result.chest();
        if (result.equals(announced.put(chest, result))) return;
        var fields = new HashMap<String, Object>();
        if (chest.tier() != null) fields.put("tier", chest.tier().number);
        fields.put("kind", chest.kind());
        fields.put("complete", result.complete());
        if (result.value() != null) fields.put("value", result.value());
        if (result.cost() != null) fields.put("key_cost", result.cost());
        if (result.kismet() > 0) fields.put("kismet_cost", result.kismet());
        if (!result.favorites().isEmpty()) fields.put("favorite", result.favorites().getFirst().name());
        if (result.net() != null) fields.put("profit", result.net());
        if (result.salvageNet() != null) fields.put("salvage_profit", result.salvageNet());
        triggers.fire(Id.of("combat.kuudra_chest_value"), fields);
    }

    private void observe(Result result, boolean view) {
        var chest = result.chest();
        if (chest.tier() == null || claimed.contains(chest.kind())) return;
        var previous = offered.get(chest.kind());
        if (chest.opened()) {
            if (previous == null || previous.chest().tier() != chest.tier()) return;
            // History entries already marked opened when the menu appeared are never claims.
            if (!hollow && !previous.chest().drops().equals(chest.drops())) return;
            if (result.complete()) claim(result);
            else if (chest.drops().isEmpty()) claim(previous);
        } else if (!chest.blocked() && result.complete()) {
            offered.put(chest.kind(), result);
            if (hollow && chest.paid() && chest.key() != null && (view || previous == null || pending != null)) {
                pending = result;
                if (view || previous == null) armedAt = clock.millis();
            }
        } else if (chest.paid()) pending = null;
    }

    private static int count(InventorySnapshot snapshot, KeyTier tier) {
        int count = 0;
        for (var item : snapshot.slots().values()) if (tier.id.equals(item.id())) count += item.count();
        return count;
    }

    private void inventory(InventorySnapshot next) {
        if (!hollow) return;
        var previous = inventory;
        inventory = next;
        if (previous == null || pending == null) return;
        var tier = pending.chest().key();
        if (clock.millis() - armedAt > 10_000) pending = null;
        else if (count(previous, tier) == count(next, tier) + 1) claim(pending);
    }

    private void claim(Result result) {
        var chest = result.chest();
        if (!claimed.add(chest.kind())) return;
        followReset();
        if (chest.paid()) pending = null;
        recentAt = clock.millis();
        ledger.claim(chest.tier(), result.tracked(), recentAt / 1000);
        if (identified()) ledger.save(tracker);
        else unidentified.add(new UnidentifiedClaim(chest.tier(), result.tracked(), recentAt / 1000));
        totals();
        hud();
        triggers.fire(Id.of("combat.kuudra_run_profit"), Map.of("tier", chest.tier().number,
                "profit", result.tracked(), "session", ledger.session, "runs", ledger.runs));
    }

    private void totals() {
        if (!ledger.empty()) set(TOTAL, ledger.total());
        if (ledger.runs == 0) return;
        set(LAST_RUN, ledger.last);
        set(SESSION, ledger.session);
        set(SESSION_RUNS, ledger.runs);
        set(PER_RUN, Math.round((double) ledger.session / ledger.runs));
        set(PER_HOUR, ledger.perHour(clock.millis() / 1000));
    }

    /** {@code /sbu tracker reset} empties the tracker's session, and the ledger's copy has to follow. */
    private void followReset() {
        if (ledger.runs == 0 || !identified() || tracker.session("runs") > 0) return;
        ledger = KuudraLedger.load(tracker);
        for (var key : List.of(LAST_RUN, SESSION, SESSION_RUNS, PER_RUN, PER_HOUR)) set(key, null);
        hud();
    }

    private void tick() {
        followReset();
        if (last == null && ledger.runs == 0) return;
        var rate = ledger.perHour(clock.millis() / 1000);
        boolean changed = !Objects.equals(rate, values.get(PER_HOUR).orElse(null));
        if (changed) set(PER_HOUR, rate);
        if (values.get(RECENT).isPresent() && (changed || clock.millis() - recentAt >= settings.get(SECONDS) * 1000))
            hud();
    }

    private void hud() {
        boolean visible = hollow && last != null && settings.get(CARD)
                && clock.millis() - recentAt < settings.get(SECONDS) * 1000;
        set(RECENT, visible ? true : null);
        set(HUD, visible ? KuudraProfitCard.hud(last, ledger, values.get(PER_HOUR).orElse(null)) : null);
    }

    @SuppressWarnings("unchecked")
    private <T> void set(ValueKey<T> key, T value) {
        if (Objects.equals(values.get(key).orElse(null), value)) return;
        var publisher = (ValuePublisher<T>) outputs.get(key);
        if (value == null) publisher.clear();
        else publisher.set(value);
    }
}
