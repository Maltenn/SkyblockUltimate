package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.hud.*;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.price.*;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.track.*;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.*;
import java.util.*;

@RegisterFeature(id = "combat.kuudra_keys", islands = {"crimson_isle", "kuudras_hollow", "kuudra"})
public final class KuudraKeys implements Feature {
    private static final String ID = "combat.kuudra_keys";
    public static final Setting<Boolean> HUD = Setting.toggle(ID + ".hud", true);
    public static final Setting<Boolean> PANEL = Setting.toggle(ID + ".panel", true);
    public static final Setting<String> TARGET = Setting.choice(ID + ".tier", "auto",
            "auto", "basic", "hot", "burning", "fiery", "infernal");
    public static final Setting<Long> KEEP = Setting.wholeNumber(ID + ".keep", 1, 0, 64).more();
    public static final Setting<Boolean> COUNT_SACKS = Setting.toggle(ID + ".count_sacks", true).more();
    public static final Setting<Boolean> COST = Setting.toggle(ID + ".cost", true).more();
    public static final Setting<Boolean> RUN_WARNING = Setting.toggle(ID + ".run_warning", true);
    public static final Setting<Boolean> SOUND = Setting.toggle(ID + ".sound", false);

    public static final ValueKey<String> FACTION = ValueKey.of(ID + "_faction", String.class);
    public static final ValueKey<Long> REPUTATION = ValueKey.of(ID + "_reputation", Long.class);
    public static final ValueKey<Long> TIER = ValueKey.of(ID + "_tier", Long.class);
    public static final ValueKey<Long> HELD = ValueKey.of(ID + "_held", Long.class);
    public static final ValueKey<Long> HELD_TOTAL = ValueKey.of(ID + "_held_total", Long.class);
    public static final ValueKey<Long> AFFORDABLE = ValueKey.of(ID + "_affordable", Long.class);
    public static final ValueKey<Long> BEST_TIER = ValueKey.of(ID + "_best_tier", Long.class);
    public static final ValueKey<String> MISSING = ValueKey.of(ID + "_missing", String.class);
    public static final ValueKey<Double> MISSING_COST = ValueKey.of(ID + "_missing_cost", Double.class);
    public static final ValueKey<Double> KEY_COST = ValueKey.of(ID + "_key_cost", Double.class);
    public static final ValueKey<Long> REP_SHORT = ValueKey.of(ID + "_rep_short", Long.class);
    static final ValueKey<Element> CARD = ValueKey.of(ID + "_card", Element.class);

    private ValuePublisher<String> factionOut;
    private ValuePublisher<Long> reputationOut;
    private ValuePublisher<Long> tierOut;
    private ValuePublisher<Long> heldOut;
    private ValuePublisher<Long> heldTotalOut;
    private ValuePublisher<Long> affordableOut;
    private ValuePublisher<Long> bestTierOut;
    private ValuePublisher<String> missingOut;
    private ValuePublisher<Double> missingCostOut;
    private ValuePublisher<Double> keyCostOut;
    private ValuePublisher<Long> repShortOut;
    private ValuePublisher<Element> cardOut;
    private Values values;
    private Settings settings;
    private SkyblockState state;
    private Tracker tracker;
    private Prices prices;
    private Triggers triggers;
    private Alerts alerts;
    private MenuPanels panels;
    private Subscription registration;
    private Element panel = Element.EMPTY;
    private KeyBook book;
    private Map<String, Long> inventory;
    private KeyTier run;
    private KeyBook.Plan previous;
    private Shown shown;
    private boolean hollow, checked, profileKnown;
    private String server;

    /** Everything the values, the card and the panel follow from. */
    private record Shown(List<KeyBook.Plan> plans, KeyTier target, KeyTier run, boolean hollow, boolean stock, Long reputation,
            boolean shop, boolean hud, boolean panel, long keep, boolean cost, boolean runsKuudra) {}

    @Override
    public void activate(FeatureContext context) {
        shown = null;
        values = context.service(Values.class);
        settings = context.service(Settings.class);
        state = context.service(SkyblockState.class);
        tracker = context.service(Trackers.class).tracker(context.featureId());
        prices = context.service(Prices.class);
        triggers = context.service(Triggers.class);
        alerts = context.service(Alerts.class);
        panels = context.service(MenuPanels.class);
        context.own(this::closePanel);
        factionOut = context.own(values.publish(FACTION));
        reputationOut = context.own(values.publish(REPUTATION));
        tierOut = context.own(values.publish(TIER));
        heldOut = context.own(values.publish(HELD));
        heldTotalOut = context.own(values.publish(HELD_TOTAL));
        affordableOut = context.own(values.publish(AFFORDABLE));
        bestTierOut = context.own(values.publish(BEST_TIER));
        missingOut = context.own(values.publish(MISSING));
        missingCostOut = context.own(values.publish(MISSING_COST));
        keyCostOut = context.own(values.publish(KEY_COST));
        repShortOut = context.own(values.publish(REP_SHORT));
        cardOut = context.own(values.publish(CARD));
        context.own(context.service(Hud.class).add(HudWidget.builder(ID).hiddenByDefault().name("Kuudra keys")
                .placement(Placement.below(Id.of("combat.kuudra_poison"), 4)).show(Show.WHEN_ACTIVE)
                .happening(reader -> reader.get(CARD).isPresent())
                .content(reader -> reader.get(CARD).orElse(Element.EMPTY)).preview(CARD, KeyCard.preview()).build()));
        context.on(ProfileChanged.class, change -> reload(change.previous().isPresent()));
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> reload(id.isEmpty() || profileKnown)));
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> arrive()));
        context.own(values.observe(SkyblockValues.SERVER, id -> id.ifPresent(next -> {
            if (hollow && server != null && !next.equals(server)) arrive();
            server = next;
        })));
        context.on(SidebarChanged.class, event -> sidebar(event.sidebar()));
        context.on(InventorySnapshot.class, this::inventory);
        context.on(MenuChanged.class, event -> menu(event.menu()));
        context.on(TabWidgetChanged.class, event -> {
            if (event.name().equals("Mage Reputation") || event.name().equals("Barbarian Reputation")) tab();
        });
        context.own(values.observe(SackStock.STOCK, ignored -> refresh()));
        context.own(values.observe(SkyblockValues.PURSE, this::purse));
        context.on(PricesUpdated.class, ignored -> refresh());
        for (var setting : List.of(HUD, PANEL, TARGET, KEEP, COUNT_SACKS, COST, RUN_WARNING, SOUND))
            context.own(settings.onChange(setting, ignored -> refresh()));
        reload(true);
        tab();
        menu(state.menu());
        if (values.get(SkyblockValues.AREA).isPresent()) sidebar(state.sidebar());
    }

    private boolean known() {
        return values.get(SkyblockValues.PROFILE_ID).isPresent();
    }

    private void reload(boolean resetStock) {
        profileKnown = known();
        var loaded = profileKnown ? KeyBook.decode(tracker.label("book").orElse("")) : new KeyBook();
        previous = null;
        if (resetStock) {
            book = loaded;
            arrive();
        } else {
            boolean currentTab = book.source() == KeyBook.Source.TAB;
            boolean currentShop = book.source() == KeyBook.Source.SHOP;
            book = loaded;
            if (run != null) book.lastRun = run;
            if (currentTab) tab();
            if (currentShop) menu(state.menu());
            save();
            refresh();
        }
    }

    private void save() {
        if (known()) tracker.setLabel("book", book.encode());
    }

    private void arrive() {
        hollow = values.get(SkyblockValues.ISLAND).map(Islands::id).filter("kuudras_hollow"::equals).isPresent();
        // SERVER can still be the Isle's until the first Hollow sidebar arrives.
        server = null;
        run = null;
        inventory = null;
        previous = null;
        checked = false;
        refresh();
    }

    private void tab() {
        for (var widget : state.tabList().widgets()) {
            var header = LineMatcher.once(KuudraKeyPatterns.HEADER, widget.header());
            if (header == null) continue;
            book.widget(KeyFaction.fromName(header.group("faction")), KuudraKeyPatterns.reputation(widget.lines()));
            save();
            refresh();
            return;
        }
        book.widget(null, null);
        refresh();
    }

    private void menu(Optional<Menu> menu) {
        var reading = menu.flatMap(KeyShop::read).orElse(null);
        // Nothing in the book or the panel follows from a menu that is not the shop.
        if (reading == null && book.source() != KeyBook.Source.SHOP) return;
        var changes = book.learn(reading);
        changes.forEach((tier, old) -> triggers.fire(Id.of("combat.kuudra_key_price"),
                Map.of("tier", tier.number, "coins", reading.offers().get(tier).coins(), "previous", old)));
        if (reading != null) save();
        refresh();
    }

    private void sidebar(Sidebar sidebar) {
        if (!hollow || run != null) return;
        for (String line : sidebar.lines()) {
            var match = KuudraPatterns.TIER.compiled().matcher(line);
            if (!match.matches()) continue;
            run = KeyTier.byNumber(Integer.parseInt(match.group("tier")));
            server = values.get(SkyblockValues.SERVER).orElse(null);
            book.lastRun = run;
            save();
            refresh();
            return;
        }
    }

    private void inventory(InventorySnapshot snapshot) {
        var counts = new HashMap<String, Long>();
        for (int slot = 0; slot < 36; slot++) {
            var item = snapshot.slots().get(slot);
            if (item != null && KeyBook.STOCK.contains(item.id())) counts.merge(item.id(), (long) item.count(), Long::sum);
        }
        if (counts.equals(inventory)) return;
        inventory = counts;
        refresh();
    }

    private void checkRun() {
        if (!hollow || checked || run == null || inventory == null) return;
        checked = true;
        if (inventory.getOrDefault(run.id, 0L) > 0) return;
        triggers.fire(Id.of("combat.kuudra_key_missing"), Map.of("tier", run.number, "tier_name", run.label));
        if (settings.get(RUN_WARNING)) {
            alerts.line("No " + run.label + " key · paid chest stays shut", 4);
            if (settings.get(SOUND)) alerts.sound(Alerts.Sound.PING);
        }
    }

    private void closePanel() {
        if (registration != null) registration.close();
        registration = null;
        panel = Element.EMPTY;
    }

    private void show(Element next) {
        if (next.equals(panel)) return;
        closePanel();
        panel = next;
        if (!panel.equals(Element.EMPTY))
            registration = panels.add(Id.of(ID), contents -> contents.menu().equals(state.menu()) ? panel : Element.EMPTY);
    }

    private <T> void update(ValueKey<T> key, ValuePublisher<T> publisher, T next) {
        if (Objects.equals(values.get(key).orElse(null), next)) return;
        if (next == null) publisher.clear();
        else publisher.set(next);
    }

    /** Everyone visits the Isle; only someone who has run Kuudra or chose a tier needs keys. */
    private boolean runsKuudra() {
        return book.lastRun != null || !settings.get(TARGET).equals("auto");
    }

    /** Coins come and go with every kill. Most changes leave every key as affordable as it was. */
    private void purse(Optional<Long> coins) {
        if (shown != null && coins.isPresent()) {
            boolean same = true;
            for (int i = 0; same && i < shown.plans.size(); i++) {
                var plan = shown.plans.get(i);
                // How many coins a tier is short shows only for the chosen one and in the shop.
                boolean visible = shown.shop || plan.tier() == shown.target || plan.tier() == shown.run;
                same = visible ? plan.sameWith(coins.get()) : plan.sameCount(coins.get());
            }
            if (same) return;
        }
        refresh();
    }

    private void refresh() {
        var target = book.target(settings.get(TARGET));
        var resources = new KeyBook.Resources(inventory == null ? Map.of() : inventory,
                values.get(SackStock.STOCK).orElse(new SackStock(List.of())), settings.get(COUNT_SACKS),
                values.get(SkyblockValues.PURSE).orElse(null), prices);
        var plans = new ArrayList<KeyBook.Plan>(5);
        for (var tier : KeyTier.values()) plans.add(book.plan(tier, resources));
        var p = plans.get(target.ordinal());
        boolean stock = inventory != null;
        boolean cost = settings.get(COST);
        var next = new Shown(plans, target, run, hollow, stock, book.reputation(), book.source() == KeyBook.Source.SHOP,
                settings.get(HUD), settings.get(PANEL), settings.get(KEEP), cost, runsKuudra());
        if (next.equals(shown)) {
            previous = stock ? p : null;
            checkRun();
            return;
        }
        shown = next;
        int best = KeyBook.best(plans);
        update(FACTION, factionOut, p.faction() == null ? null : p.faction().name().toLowerCase(Locale.ROOT));
        update(REPUTATION, reputationOut, book.reputation());
        update(TIER, tierOut, (long) target.number);
        update(HELD, heldOut, stock ? p.held() : null);
        update(HELD_TOTAL, heldTotalOut, stock ? plans.stream().mapToLong(KeyBook.Plan::held).sum() : null);
        update(AFFORDABLE, affordableOut, stock ? p.affordable() : null);
        update(BEST_TIER, bestTierOut, stock ? (long) best : null);
        update(MISSING, missingOut, stock ? p.missing() : null);
        update(MISSING_COST, missingCostOut, stock ? p.buyCost() : null);
        update(KEY_COST, keyCostOut, p.keyCost());
        update(REP_SHORT, repShortOut, p.repShort());
        var key = hollow && run != null ? plans.get(run.ordinal()) : p;
        boolean visible = stock && next.hud && (hollow ? run != null && key.held() == 0
                : next.runsKuudra && key.held() < next.keep);
        update(CARD, cardOut, visible ? KeyCard.hud(key, hollow, cost) : null);
        show(stock && next.panel && next.shop
                ? KeyCard.panel(plans, p, best, cost) : Element.EMPTY);
        if (stock && previous != null && previous.tier() == target && previous.affordable() == 0 && p.affordable() > 0)
            triggers.fire(Id.of("combat.kuudra_keys_ready"), Map.of("tier", target.number, "count", p.affordable()));
        previous = stock ? p : null;
        checkRun();
    }
}
