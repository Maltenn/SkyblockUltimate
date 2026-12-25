package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.hud.*;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.track.*;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.*;
import java.time.*;
import java.util.*;
import static io.github.maltenn.skyblockultimate.features.items.FactoryRank.*;

@RegisterFeature(id = "items.chocolate_factory")
public final class ChocolateFactory implements Feature, Tooltips.ShiftProvider {
    private static final String ID = "items.chocolate_factory";
    public static final Setting<Boolean> PANEL = Setting.toggle(ID + ".panel", true);
    public static final Setting<Long> ROWS = Setting.wholeNumber(ID + ".rows", 5, 1, 10);
    public static final Setting<Boolean> SLOT_MARKS = Setting.toggle(ID + ".slot_marks", true);
    public static final Setting<Boolean> TOOLTIP = Setting.toggle(ID + ".tooltip", true);
    public static final Setting<Boolean> RANK_TOWER = Setting.toggle(ID + ".rank_tower", true);
    public static final Setting<Long> TOWER_HOURS = Setting.wholeNumber(ID + ".tower_hours", 8, 4, 8);
    public static final Setting<Long> ESTIMATE_MINUTES = Setting.wholeNumber(ID + ".estimate_minutes", 60, 0, 240);
    public static final Setting<Boolean> NOTIFY = Setting.toggle(ID + ".notify", false);

    /** A line when a new rabbit leaves this little room in the barn, and one when it is full. */
    public static final Setting<Long> BARN_ROOM = Setting.wholeNumber(ID + ".barn_room", 3, 0, 20);

    private static final ValueKey<Long> ACTIVE = ValueKey.of("everyday.time_tower_active", Long.class);
    public static final ValueKey<String> BEST = ValueKey.of("items.chocolate_upgrade_best", String.class);
    public static final ValueKey<Long> BEST_COST = ValueKey.of("items.chocolate_upgrade_best_cost", Long.class);
    public static final ValueKey<Double> BEST_GAIN = ValueKey.of("items.chocolate_upgrade_best_gain", Double.class);
    public static final ValueKey<Long> BEST_PAYBACK = ValueKey.of("items.chocolate_upgrade_best_payback", Long.class);
    public static final ValueKey<Long> BEST_IN = ValueKey.of("items.chocolate_upgrade_best_in", Long.class);
    public static final ValueKey<String> BUY_NOW = ValueKey.of("items.chocolate_upgrade_buy_now", String.class);
    public static final ValueKey<Long> BUY_PAYBACK = ValueKey.of("items.chocolate_upgrade_buy_now_payback", Long.class);
    public static final ValueKey<Long> AFFORDABLE = ValueKey.of("items.chocolate_upgrade_affordable", Long.class);
    public static final ValueKey<Double> MULTIPLIER = ValueKey.of("items.chocolate_multiplier", Double.class);
    public static final ValueKey<Double> BASE = ValueKey.of("items.chocolate_base", Double.class);
    public static final ValueKey<Long> PRESTIGE_IN = ValueKey.of("items.chocolate_prestige_in", Long.class);
    public static final ValueKey<Boolean> READY = ValueKey.of("items.chocolate_prestige_ready", Boolean.class);
    public static final ValueKey<Long> FULL_IN = ValueKey.of("items.chocolate_full_in", Long.class);
    public static final ValueKey<Boolean> CHECKED = ValueKey.of("items.chocolate_upgrade_checked", Boolean.class);
    public static final ValueKey<Long> BARN = ValueKey.of("items.chocolate_barn_room", Long.class);
    public static final ValueKey<Element> CARD = ValueKey.of("items.chocolate_factory_card", Element.class);

    private ValuePublisher<String> best;
    private ValuePublisher<Long> bestCost;
    private ValuePublisher<Double> bestGain;
    private ValuePublisher<Long> bestPayback;
    private ValuePublisher<Long> bestIn;
    private ValuePublisher<String> buyNow;
    private ValuePublisher<Long> buyPayback;
    private ValuePublisher<Long> affordable;
    private ValuePublisher<Double> multiplier;
    private ValuePublisher<Double> base;
    private ValuePublisher<Long> prestigeIn;
    private ValuePublisher<Boolean> ready;
    private ValuePublisher<Long> fullIn;
    private ValuePublisher<Boolean> checked;
    private ValuePublisher<Long> barnRoom;
    private RabbitBarn barn;
    private ValuePublisher<Element> card;
    private Id owner;
    private Settings settings;
    private Tracker tracker;
    private Alerts alerts;
    private Triggers triggers;
    private SlotOverlays overlays;
    private Subscription slots, panels;
    private InstantSource clock;
    private String profile;
    private Menu open;
    private MenuContents last;
    private ChocolateWallet wallet;
    private Plan plan;
    private long active;
    private boolean baseline = true, warned;
    private final Set<String> announced = new HashSet<>();
    private final Set<Integer> prestiges = new HashSet<>();
    private Element panel = Element.EMPTY;
    private Map<Integer, Optional<SlotDecoration>> marks = Map.of();
    private record Tips(List<TooltipLine> normal, List<TooltipLine> details) {}
    /** By the button's own lore: these buttons need not carry a SkyBlock id, and then only the lore reaches us. */
    private final Map<List<String>, Tips> tips = new HashMap<>();

    @Override public void activate(FeatureContext context) {
        owner = context.featureId();
        settings = context.service(Settings.class);
        tracker = context.service(Trackers.class).tracker(owner);
        clock = context.service(InstantSource.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        overlays = context.service(SlotOverlays.class);
        var values = context.service(Values.class);
        best = context.own(values.publish(BEST));
        bestCost = context.own(values.publish(BEST_COST));
        bestGain = context.own(values.publish(BEST_GAIN));
        bestPayback = context.own(values.publish(BEST_PAYBACK));
        bestIn = context.own(values.publish(BEST_IN));
        buyNow = context.own(values.publish(BUY_NOW));
        buyPayback = context.own(values.publish(BUY_PAYBACK));
        affordable = context.own(values.publish(AFFORDABLE));
        multiplier = context.own(values.publish(MULTIPLIER));
        base = context.own(values.publish(BASE));
        prestigeIn = context.own(values.publish(PRESTIGE_IN));
        ready = context.own(values.publish(READY));
        fullIn = context.own(values.publish(FULL_IN));
        checked = context.own(values.publish(CHECKED));
        card = context.own(values.publish(CARD));
        barnRoom = context.own(values.publish(BARN));
        context.own(context.service(ChatPatterns.class).on(owner, RabbitBarn.NEW_RABBIT, match -> rabbit()));
        context.own(context.service(Hud.class).add(HudWidget.builder(ID).name("Chocolate Factory")
                .placement(Placement.below(Id.of("items.hoppity_rabbits"), 4)).hiddenByDefault()
                .show(Show.WHEN_ACTIVE).happening(v -> v.get(CARD).isPresent())
                .content(v -> v.get(CARD).orElse(Element.EMPTY)).preview(CARD, FactoryCards.preview()).build()));
        context.own(context.service(Tooltips.class).addWithShift(owner, this));
        panels = context.service(MenuPanels.class).add(owner, this::panel);
        context.own(() -> {
            close();
            panels.close();
        });
        context.on(MenuChanged.class, e -> {
            if (e.opened() || e.menu().isEmpty()) close();
            e.menu().ifPresent(this::read);
        });
        context.on(GameContextChanged.class, e -> {
            close();
            baseline = true;
            if (plan != null) refresh(true);
        });
        for (var setting : List.of(PANEL, ROWS, SLOT_MARKS, TOOLTIP, RANK_TOWER, TOWER_HOURS, ESTIMATE_MINUTES, BARN_ROOM)) {
            context.own(settings.onChange(setting, ignored -> {
                if (plan != null) update(plan.reading(), true);
                panels.close();
                panels = context.service(MenuPanels.class).add(owner, this::panel);
            }));
        }
        active = values.get(ACTIVE).orElse(0L);
        context.own(values.observe(ACTIVE, value -> {
            long previous = active;
            active = value.orElse(0L);
            if (previous == 0 && active > 0 && open != null && plan != null && plan.reading().active() == 0)
                FactoryRead.read(open, active).ifPresent(r -> {
                    update(r, true);
                    save();
                });
        }));
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> identify(id.orElse(null))));
        values.get(SkyblockValues.PROFILE_ID).ifPresent(this::identify);
        context.service(SkyblockState.class).menu().ifPresent(this::read);
        context.scheduler().every(20, () -> {
            if (plan != null) refresh(false);
        });
    }

    private void identify(String id) {
        if (Objects.equals(id, profile)) return;
        baseline = true;
        announced.clear();
        prestiges.clear();
        if (profile != null) {
            close();
            plan = null;
            wallet = null;
            for (var value : List.of(best, bestCost, bestGain, bestPayback, bestIn, buyNow, buyPayback,
                    affordable, multiplier, base, prestigeIn, ready, fullIn, checked, card)) value.clear();
        }
        if (profile != null) barn(null);
        profile = id;
        if (profile == null) return;
        if (barn == null) barn(tracker.label("barn").flatMap(RabbitBarn::decode).orElse(null));
        else tracker.setLabel("barn", barn.toString());
        if (plan != null) {
            save();
            refresh(true);
            baseline = false;
        } else {
            wallet = tracker.label("wallet").flatMap(ChocolateWallet::decode).orElse(null);
            if (wallet != null) tracker.label("factory").flatMap(FactoryRank::decode).ifPresent(r -> update(r, true));
        }
    }

    private void save() {
        if (profile == null) return;
        tracker.setLabel("wallet", wallet.encode());
        tracker.setLabel("factory", FactoryRank.encode(plan.reading()));
    }

    private void barn(RabbitBarn next) {
        barn = next;
        put(barnRoom, next == null ? null : (long) next.room());
        if (next != null && profile != null) tracker.setLabel("barn", next.toString());
    }

    /** Counts on from the last look into the menu, so the warning comes before the next rabbit is crushed. */
    private void rabbit() {
        if (barn == null) return;
        int before = barn.room();
        barn(barn.another());
        long low = settings.get(BARN_ROOM);
        if (before == 0 || low == 0 || barn.room() != 0 && barn.room() != low) return;
        triggers.fire(Id.of("items.chocolate_barn_low"), Map.of("room", (long) barn.room()));
        alerts.line(barn.room() == 0 ? "Rabbit Barn full · upgrade it" : "Rabbit Barn " + barn + " · upgrade it", 3);
    }

    private boolean barnLow() {
        return barn != null && settings.get(BARN_ROOM) > 0 && barn.room() <= settings.get(BARN_ROOM)
                && plan.reading().upgrades().stream().noneMatch(u -> u.name().equals("Rabbit Barn") && u.maxed());
    }

    private void close() {
        open = null;
        last = null;
        tips.clear();
        panel = Element.EMPTY;
        updateMarks(Map.of());
    }

    private Element panel(MenuContents contents) {
        if (contents.equals(last)) return panel;
        var menu = contents.menu().orElse(null);
        if (menu == null || !menu.type().equals("chocolate_factory")) {
            if (open != null) close();
            return Element.EMPTY;
        }
        read(menu);
        last = contents;
        return panel;
    }

    private void read(Menu menu) {
        if (!menu.type().equals("chocolate_factory") || menu.equals(open)) return;
        last = null;
        var balance = ChocolateRead.factory(menu);
        if (balance.isEmpty()) {
            close();
            return;
        }
        var reading = FactoryRead.read(menu, active).orElseThrow();
        if (reading.upgrades().isEmpty() && reading.prestige() == null) {
            close();
            return;
        }
        open = menu;
        RabbitBarn.read(menu).ifPresent(this::barn);
        if (!baseline && plan != null) bought(reading);
        if (!warned && reading.upgrades().stream().anyMatch(FactoryRead.Upgrade::mismatch)) {
            warned = true;
            System.getLogger(ID).log(System.Logger.Level.DEBUG, "Rabbit preview disagrees with recorded production step");
        }
        wallet = new ChocolateWallet(balance.get(), clock.instant(), 0);
        update(reading, baseline);
        baseline = false;
        save();
    }

    private void bought(FactoryRead.Reading reading) {
        for (var old : plan.reading().upgrades()) {
            if (old.maxed()) continue;
            for (var u : reading.upgrades()) {
                if (u.name().equals(old.name()) && u.level() > old.level())
                    triggers.fire(Id.of("items.chocolate_upgrade_bought"), Map.of("upgrade", u.name(),
                            "level", (long) u.level(), "cost", old.cost(),
                            "gain", old.gain(plan.reading(), settings.get(TOWER_HOURS))));
            }
        }
    }

    private void update(FactoryRead.Reading reading, boolean quiet) {
        plan = FactoryRank.plan(reading, settings.get(RANK_TOWER), settings.get(TOWER_HOURS));
        put(multiplier, reading.multiplier() > 0 ? reading.multiplier() : null);
        put(base, reading.base() > 0 ? reading.base() : null);
        checked.set(reading.checked());
        refresh(quiet);
    }

    private static <T> void put(ValuePublisher<T> value, T next) {
        if (next == null) value.clear();
        else value.set(next);
    }

    private void refresh(boolean quiet) {
        var r = rank(plan, wallet, clock.instant(), settings.get(ESTIMATE_MINUTES));
        var first = r.best();
        put(best, first == null ? null : first.target());
        put(bestCost, first == null ? null : first.cost());
        put(bestGain, first == null ? null : first.gain());
        put(bestPayback, first == null ? null : first.payback());
        put(bestIn, r.in(first));
        put(buyNow, r.buyNow() == null ? null : r.buyNow().target());
        put(buyPayback, r.buyNow() == null ? null : r.buyNow().payback());
        put(affordable, r.balance() == null ? null : r.affordable());
        put(prestigeIn, r.prestigeIn());
        put(ready, r.prestigeIn() == null ? null : r.ready());
        put(fullIn, r.fullIn());
        var hud = FactoryCards.hud(r);
        put(card, hud == Element.EMPTY ? null : hud);
        if (quiet && r.balance() != null) {
            for (var row : plan.rows()) if (row.cost() <= r.balance()) announced.add(row.target());
        }
        if (first != null && first == r.buyNow() && announced.add(first.target()) && !quiet) {
            triggers.fire(Id.of("items.chocolate_upgrade_affordable"), Map.of("upgrade", first.target(),
                    "cost", first.cost(), "gain", first.gain(), "payback", first.payback()));
            if (open == null && settings.get(NOTIFY)) alerts.line("Can afford " + first.target() + " · /cf", 3);
        }
        var p = plan.reading().prestige();
        if (r.ready() && prestiges.add(p.level()) && !quiet)
            triggers.fire(Id.of("items.chocolate_prestige_ready"), Map.of("level", (long) p.level()));
        if (open == null) return;
        panel = settings.get(PANEL) ? FactoryCards.panel(r, settings.get(ROWS), barnLow() ? barn : null)
                : Element.EMPTY;
        updateMarks(settings.get(SLOT_MARKS) ? FactoryCards.marks(r) : Map.of());
        tips.clear();
        if (settings.get(TOOLTIP)) for (var item : open.items()) {
            var lines = FactoryCards.tooltip(r, item.slot(), false);
            if (!lines.isEmpty()) tips.put(item.lore(), new Tips(lines, FactoryCards.tooltip(r, item.slot(), true)));
        }
    }

    @Override public List<TooltipLine> lines(SkyblockItem item, boolean shift) {
        return iconLines(item.lore(), shift);
    }

    @Override public List<TooltipLine> iconLines(List<String> lore, boolean shift) {
        if (tips.isEmpty()) return List.of();
        var tip = tips.get(lore);
        return tip == null ? List.of() : shift ? tip.details() : tip.normal();
    }

    private void updateMarks(Map<Integer, Optional<SlotDecoration>> next) {
        if (marks.equals(next)) return;
        marks = next;
        if (slots != null) slots.close();
        slots = marks.isEmpty() ? null : overlays.addMenuSlots(owner, (item, menu) ->
                menu.equals(open) ? marks.getOrDefault(item.slot(), Optional.empty()) : Optional.empty());
    }
}
