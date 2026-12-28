package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.item.MenuPanels;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.TooltipLine;
import io.github.maltenn.skyblockultimate.api.item.Tooltips;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.ProfileChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SidebarChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.skyblock.TabWidget;
import io.github.maltenn.skyblockultimate.api.skyblock.TabWidgetChanged;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextMemo;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;

@RegisterFeature(id = "world.rift_motes")
public final class RiftMotes implements Feature {
    private static final String PREFIX = "world.rift_motes.";
    public static final Setting<Boolean> TOOLTIP = Setting.toggle(PREFIX + "tooltip", true);
    public static final Setting<Boolean> STACK_TOTAL = Setting.toggle(PREFIX + "stack_total", true).onlyIf(TOOLTIP);
    public static final Setting<Boolean> MENU_PANEL = Setting.toggle(PREFIX + "menu_panel", true);
    public static final Setting<Long> MENU_ROWS = Setting.wholeNumber(PREFIX + "menu_rows", 5, 0, 12).onlyIf(MENU_PANEL);
    public static final Setting<Boolean> HUD = Setting.toggle(PREFIX + "hud", true);
    public static final Setting<Boolean> SUMMARY = Setting.toggle(PREFIX + "summary", true);
    public static final Setting<Boolean> LEARN_BONUS = Setting.toggle(PREFIX + "learn_bonus", true).more();
    public static final Setting<Double> BONUS_PERCENT = Setting.number(PREFIX + "bonus_percent", 0, 0, 100);

    public static final ValueKey<Long> EARNED = ValueKey.of("world.motes_earned_visit", Long.class);
    public static final ValueKey<Long> SPENT = ValueKey.of("world.motes_spent_visit", Long.class);
    public static final ValueKey<Long> RATE = ValueKey.of("world.motes_per_hour", Long.class);
    public static final ValueKey<Long> INVENTORY = ValueKey.of("world.motes_inventory_value", Long.class);
    public static final ValueKey<Double> BONUS = ValueKey.of("world.motes_bonus_percent", Double.class);
    public static final ValueKey<Long> ORBS = ValueKey.of("world.motes_orbs_visit", Long.class);

    private record Quote(String id, int count, double amount, OptionalDouble base) {}
    private final List<Quote> queue = new ArrayList<>();
    private final List<Subscription> active = new ArrayList<>();
    private final MotesDisplay display = new MotesDisplay();
    private FeatureContext context;
    private InstantSource clock;
    private Settings settings;
    private Values values;
    private Tracker tracker;
    private Prices prices;
    private Triggers triggers;
    private Subscription panel, widget;
    private MotesPricer pricer;
    private MotesLedger visit;
    private List<SkyblockItem> inventory = List.of();
    private ValuePublisher<Long> earned, spent, rate, inventoryValue, orbs;
    private ValuePublisher<Double> bonus;
    private boolean awaitingProfile;
    private double lastEarned, lastSpent, lastOrbs, lastSold;

    @Override
    public void activate(FeatureContext context) {
        this.context = context;
        values = context.service(Values.class);
        context.own(this::release);
        context.own(values.observe(SkyblockValues.ISLAND, this::island));
        island(values.get(SkyblockValues.ISLAND));
        // The switch may have been enabled mid-visit. Only seed from a visible balance.
        if (visit != null) {
            SkyblockState state = context.service(SkyblockState.class);
            if (hasBalance(state.sidebar().lines()))
                balance(values.get(SkyblockValues.MOTES_EXACT));
            state.tabList().widgets().forEach(this::tab);
        }
    }

    private void island(Optional<String> island) {
        boolean here = island.filter(RiftTime.ISLAND::equals).isPresent();
        if (here == (visit != null)) return;
        if (!here) {
            finish();
            release();
            return;
        }
        clock = context.service(InstantSource.class);
        settings = context.service(Settings.class);
        prices = context.service(Prices.class);
        tracker = context.service(Trackers.class).tracker(Id.of("world_rift_motes"));
        triggers = context.service(Triggers.class);
        active.add(earned = values.publish(EARNED));
        active.add(spent = values.publish(SPENT));
        active.add(rate = values.publish(RATE));
        active.add(inventoryValue = values.publish(INVENTORY));
        active.add(orbs = values.publish(ORBS));
        active.add(bonus = values.publish(BONUS));
        start(awaitingProfile && values.get(SkyblockValues.PROFILE_ID).isEmpty());
        active.add(values.observe(SkyblockValues.PROFILE_ID, id -> start(id.isEmpty())));
        active.add(context.on(ProfileChanged.class, event -> {
            if (event.previous().isPresent()) start(true);
        }));
        active.add(values.observe(SkyblockValues.MOTES_EXACT, this::balance));
        active.add(context.on(SidebarChanged.class, event -> {
            // The domain retains the last value across flicker, including an unchanged return.
            if (!hasBalance(event.sidebar().lines()))
                visit.missing(clock.millis());
            else balance(values.get(SkyblockValues.MOTES_EXACT));
        }));
        active.add(context.on(MenuChanged.class, event -> menu(event.menu())));
        active.add(context.on(TabWidgetChanged.class, event -> event.widget().ifPresent(this::tab)));
        active.add(context.on(InventorySnapshot.class, snapshot -> {
            inventory = List.copyOf(snapshot.slots().values());
            priceInventory();
        }));
        active.add(context.service(ChatPatterns.class).on(context.featureId(), MotesPatterns.ORB, match -> {
            visit.orb(MotesPatterns.amount(match.group("amount")), clock.millis());
            publish();
        }));
        active.add(context.service(Tooltips.class).addWithShift(context.featureId(), this::tooltip));
        active.add(triggers.listen(Id.of("world.motes_reset_learned"), fields -> reset()));
        for (var setting : List.of(LEARN_BONUS, BONUS_PERCENT, MENU_PANEL, MENU_ROWS))
            active.add(settings.onChange(setting, ignored -> refresh()));
        active.add(settings.onChange(HUD, ignored -> hud()));
        active.add(context.scheduler().every(20, this::tick));
        hud();
    }

    private void release() {
        active.forEach(Subscription::close);
        active.clear();
        if (panel != null) panel.close();
        if (widget != null) widget.close();
        panel = widget = null;
        visit = null;
        inventory = List.of();
        queue.clear();
    }

    private void start(boolean waiting) {
        // TrackerStore switches only on a present ID. Do not read or write the old profile in between.
        awaitingProfile = waiting;
        visit = new MotesLedger(clock.millis());
        lastEarned = lastSpent = lastSold = lastOrbs = 0;
        inventory = List.of();
        queue.clear();
        SkyblockState state = context.service(SkyblockState.class);
        menu(state.menu());
        pricer = new MotesPricer(prices);
        if (!waiting) restore();
        refresh();
        publish();
    }

    private void restore() {
        tracker.label("bonus").ifPresent(value -> pricer.restore("bonus", value));
        for (String id : tracker.label("bases").orElse("").split(",")) {
            String key = "base." + id;
            if (!id.isEmpty()) tracker.label(key).ifPresent(value -> pricer.restore(key, value));
        }
    }

    private void refresh() {
        pricer.configure(settings.get(LEARN_BONUS), settings.get(BONUS_PERCENT));
        bonus.set(percent());
        priceInventory();
        if (panel != null) panel.close();
        panel = settings.get(MENU_PANEL) ? context.service(MenuPanels.class).add(context.featureId(),
                contents -> display.panel(contents, pricer, settings.get(MENU_ROWS).intValue())) : null;
    }

    private void priceInventory() {
        inventoryValue.set(Math.round(inventory.stream().mapToDouble(pricer::stack).sum()));
    }

    private double percent() {
        return Math.rint(pricer.bonus() * 1e10) / 1e8;
    }

    private void menu(Optional<Menu> menu) {
        visit.grubberOpen(menu.filter(m -> MotesPatterns.GRUBBER.compiled().matcher(m.title()).matches()).isPresent(),
                clock.millis());
    }

    private void tab(TabWidget widget) {
        if (!MotesPatterns.WIDGET.compiled().matcher(widget.name()).matches()) return;
        for (String line : widget.lines()) {
            var match = MotesPatterns.LIFETIME.compiled().matcher(line);
            if (match.matches()) {
                visit.lifetime(MotesPatterns.amount(match.group("amount")), clock.millis());
                publish();
                return;
            }
        }
    }

    private final TextMemo<Boolean> balances = new TextMemo<>(line ->
            MotesPatterns.BALANCE.compiled().matcher(line).matches());

    private boolean hasBalance(List<String> lines) {
        balances.begin(MotesPatterns.BALANCE.compiled());
        for (String line : lines) if (balances.get(line)) return true;
        return false;
    }

    private void balance(Optional<Double> amount) {
        visit.balance(amount.orElse(Double.NaN), clock.millis());
        publish();
    }

    private List<TooltipLine> tooltip(SkyblockItem item, boolean shift) {
        if (item.id().isBlank() || item.count() <= 0) return List.of();
        OptionalDouble list = prices.motesSell(item.id());
        if (MotesPricer.transferred(item)) {
            return list.isPresent() && settings.get(TOOLTIP)
                    ? List.of(new TooltipLine("Motes: not sellable here", TooltipLine.GRAY)) : List.of();
        }
        if (!awaitingProfile && visit.grubberOpen() && queue.size() < 128) {
            for (String line : item.lore()) {
                var match = MotesPatterns.SELL.compiled().matcher(line);
                if (match.matches()) {
                    queue.add(new Quote(item.id(), item.count(), MotesPatterns.amount(match.group("amount")), list));
                    break;
                }
            }
        }
        if (!settings.get(TOOLTIP)) return List.of();
        return display.lines(pricer.unit(item.id(), list), item.count(), settings.get(STACK_TOTAL),
                shift, list.isPresent(), percent());
    }

    private void tick() {
        visit.tick(clock.millis());
        publish();
        if (queue.isEmpty()) return;
        var before = pricer.bases();
        boolean confirmed = false;
        for (Quote quote : queue) {
            if (quote.base().isPresent())
                confirmed |= pricer.observe(quote.id(), quote.count(), quote.amount(), quote.base());
        }
        // Use the confirmed bonus for all unlisted prices in the same batch.
        for (Quote quote : queue) {
            if (quote.base().isEmpty())
                pricer.observe(quote.id(), quote.count(), quote.amount(), quote.base());
        }
        queue.clear();
        var after = pricer.bases();
        if (!after.equals(before)) {
            tracker.setLabel("bases", String.join(",", after.keySet()));
            after.forEach((id, price) -> {
                if (!price.equals(before.get(id))) tracker.setLabel("base." + id, price.toString());
            });
        }
        if (confirmed) tracker.setLabel("bonus", Double.toString(pricer.bonus()));
        if (confirmed || !after.equals(before)) refresh();
        if (confirmed) triggers.fire(Id.of("world.motes_bonus_learned"), Map.of("percent", percent()));
    }

    private void reset() {
        if (awaitingProfile) return;
        queue.clear();
        for (String id : pricer.bases().keySet()) tracker.removeLabel("base." + id);
        tracker.removeLabel("bases");
        tracker.removeLabel("bonus");
        pricer = new MotesPricer(prices);
        refresh();
    }

    private void publish() {
        if (!awaitingProfile) {
            tracker.count("earned", visit.earned() - lastEarned);
            tracker.count("spent", visit.spent() - lastSpent);
            tracker.count("orbs", visit.orbs() - lastOrbs);
            tracker.count("sold", visit.sold() - lastSold);
        }
        lastEarned = visit.earned();
        lastSpent = visit.spent();
        lastOrbs = visit.orbs();
        lastSold = visit.sold();
        earned.set(Math.round(lastEarned));
        spent.set(Math.round(lastSpent));
        orbs.set(Math.round(lastOrbs));
        rate.set(visit.perHour(clock.millis()));
    }

    private void finish() {
        long now = clock.millis();
        visit.tick(now);
        publish();
        if (visit.earned() <= 0) return;
        long minutes = visit.elapsed(now) / 60_000;
        triggers.fire(Id.of("world.motes_visit_end"), Map.of("earned", Math.round(visit.earned()),
                "spent", Math.round(visit.spent()), "per_hour", visit.perHour(now), "minutes", minutes,
                "orbs", Math.round(visit.orbs()), "sold", Math.round(visit.sold())));
        if (!settings.get(SUMMARY)) return;
        String text = "Rift visit: +" + display.compact(visit.earned()) + " Motes"
                + (visit.perHour(now) > 0 ? " · " + display.compact(visit.perHour(now)) + "/h" : "")
                + (visit.spent() > 0 ? " · spent " + display.compact(visit.spent()) : "");
        context.service(Alerts.class).chat(text, split(visit.orbs(), visit.sold(), visit.other())
                + " · " + SkyblockCalendar.countdown(visit.elapsed(now) / 1000));
    }

    private String split(double pickups, double sales, double other) {
        return "Orbs " + display.compact(pickups) + " · sold " + display.compact(sales)
                + " · other " + display.compact(other);
    }

    private void hud() {
        if (widget != null) widget.close();
        widget = settings.get(HUD) ? context.service(Hud.class).add(HudWidget.builder("world.rift_motes").hiddenByDefault()
                .name("Motes").show(Show.WHEN_ACTIVE).activity(EARNED).content(this::card)
                .preview(SkyblockValues.MOTES_EXACT, 58200.5).preview(EARNED, 12400L).preview(SPENT, 2000L)
                .preview(RATE, 31000L).preview(INVENTORY, 15408L).preview(ORBS, 2400L)
                .preview(BONUS, 15.0).build()) : null;
    }

    private Element card(ValueReader reader) {
        List<Element> rows = new ArrayList<>();
        boolean preview = reader.get(SkyblockValues.ISLAND).isEmpty();
        reader.get(SkyblockValues.MOTES_EXACT).filter(amount -> preview || visit.hasBalance()).ifPresent(amount ->
                rows.add(Ui.keyRow("Balance", display.compact(amount))));
        long gain = reader.get(EARNED).orElse(0L);
        long hourly = reader.get(RATE).orElse(0L);
        rows.add(Ui.row("This visit", "+" + display.compact(gain)
                + Ui.perHour(hourly, display.compact(hourly))));
        reader.get(SPENT).filter(n -> n > 0).ifPresent(n -> rows.add(Ui.row("Spent", display.compact(n))));
        reader.get(INVENTORY).filter(n -> n > 0).ifPresent(n -> rows.add(Ui.row("Inventory worth", display.compact(n))));
        boolean expanded = reader.get(HudWidget.EXPANDED).orElse(false);
        if (expanded && gain > 0) {
            long pickups = reader.get(ORBS).orElse(0L);
            long sales = preview ? 6000 : Math.round(visit.sold());
            rows.add(Ui.hint(split(pickups, sales, Math.max(0, gain - pickups - sales))));
        }
        if (expanded) reader.get(BONUS).filter(value -> value > 0).ifPresent(value -> rows.add(Ui.hint(display.bonus(value))));
        return Ui.card("Motes", rows.toArray(Element[]::new));
    }
}
