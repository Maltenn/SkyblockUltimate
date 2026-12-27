package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.hud.*;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.*;
import java.time.InstantSource;
import java.util.*;

@RegisterFeature(id = "world.diana_rates")
public final class DianaRates implements Feature {
    private static final String PREFIX = "world.diana_rates.";
    public static final Setting<Boolean> HUD = Setting.toggle(PREFIX + "hud", true);
    public static final Setting<Boolean> STREAK = Setting.toggle(PREFIX + "streak", true);
    public static final Setting<Double> TRACKING = Setting.number(PREFIX + "tracking", -1, -1, 500);
    public static final Setting<Double> BURROW = Setting.number(PREFIX + "burrow_tracking", 0, 0, 100);
    public static final Setting<Double> MF = Setting.number(PREFIX + "magic_find", -1, -1, 2000);
    public static final Setting<String> GRIFFIN = Setting.choice(PREFIX + "griffin", "auto", "auto", "legendary", "mythic");

    static final ValueKey<Double> RATE = ValueKey.of("diana.creatures_per_hour", Double.class);
    static final ValueKey<Double> TOTAL = ValueKey.of("diana.rate_tracking", Double.class);
    static final ValueKey<Double> FIND = ValueKey.of("diana.rate_magic_find", Double.class);
    static final ValueKey<String> TIER = ValueKey.of("diana.rate_griffin", String.class);
    static final ValueKey<DianaRateCard> CARD = ValueKey.of("diana.rates_card", DianaRateCard.class);

    static final Id TRACKER = Id.of("diana_rates");

    private record Rare(ValueKey<Long> since, ValuePublisher<Double> chance, ValuePublisher<Double> dry,
                        ValuePublisher<Double> expected) {}

    private final Map<RareKind, Rare> rares = new EnumMap<>(RareKind.class);
    private final Map<DianaMagicReward, ValuePublisher<Double>> drops = new EnumMap<>(DianaMagicReward.class);
    private FeatureContext context;
    private InstantSource clock;
    private Settings settings;
    private Values values;
    private ValuePublisher<Double> total, find;
    private ValuePublisher<String> tier;
    private ValuePublisher<DianaRateCard> card;
    private Subscription digs, timer;
    private long huntingUntil, nextAge;
    private DianaRateBook book;
    private DianaRateInputs inputs;
    private DianaRateMath odds;

    private <T> ValuePublisher<T> output(ValueKey<T> key) {
        return context.own(values.publish(key));
    }

    private ValuePublisher<Double> number(String name) {
        return output(ValueKey.of("diana." + name, Double.class));
    }

    @Override
    public void activate(FeatureContext context) {
        this.context = context;
        clock = context.service(InstantSource.class);
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        book = new DianaRateBook(values, settings, context.service(Trackers.class).tracker(TRACKER));
        total = output(TOTAL);
        find = output(FIND);
        tier = output(TIER);
        card = output(CARD);
        for (var kind : RareKind.values()) {
            if (kind == RareKind.OTHER_RARE) continue;
            var since = ValueKey.of("diana.since_" + kind.value, Long.class);
            rares.put(kind, new Rare(since, number("chance_" + kind.value), number("dry_" + kind.value),
                    number("expected_" + kind.value + "_per_hour")));
            context.own(values.observe(since, ignored -> updateStreaks()));
        }
        for (var drop : DianaRateTable.TABLE.drops())
            drops.put(drop.reward(), number("drop_chance_" + drop.reward().key));
        context.own(context.service(Hud.class).add(HudWidget.builder("world.diana_rates").hiddenByDefault()
                .name("Diana odds").placement(Placement.below(Id.of("world.diana_magic_find"), 4))
                .happening(r -> r.get(CARD).isPresent())
                .content(r -> r.get(CARD).map(c -> c.render(r.get(HudWidget.EXPANDED).orElse(false)))
                        .orElse(Element.EMPTY))
                .preview(CARD, DianaRateCard.preview()).build()));
        context.own(this::stop);
        context.on(MenuChanged.class, e -> e.menu().ifPresent(this::menu));
        context.on(TabWidgetChanged.class, e -> {
            if (e.name().equals("Stats")) e.widget().ifPresent(this::tab);
        });
        for (var key : List.of(SkyblockValues.PROFILE_ID, SkyblockValues.PROFILE, SkyblockValues.ALPHA))
            context.own(values.observe(key, ignored -> load()));
        for (var key : List.of(SkyblockValues.ISLAND, DianaCreatures.GRIFFIN, DianaCreatures.PET,
                DianaCreatures.RARITY, DianaMagicFind.LAST))
            context.own(values.observe(key, ignored -> refresh()));
        for (var key : List.of(DianaCreatures.SPADE, DianaCreatures.RITUAL))
            context.own(values.observe(key, ignored -> show()));
        context.own(values.observe(SkyblockValues.HELD_ITEM, ignored -> {
            if (values.get(DianaCreatures.SPADE).isEmpty()) show();
        }));
        context.own(values.observe(RATE, ignored -> expected()));
        for (var setting : List.of(TRACKING, BURROW, MF, GRIFFIN))
            context.own(settings.onChange(setting, ignored -> refresh()));
        for (var setting : List.of(HUD, STREAK))
            context.own(settings.onChange(setting, ignored -> show()));
        load();
        var state = context.service(SkyblockState.class);
        state.menu().ifPresent(this::menu);
        state.tabList().widget("Stats").ifPresent(this::tab);
    }

    private void load() {
        huntingUntil = 0;
        book.load(clock.millis());
        refresh();
    }

    private void menu(Menu menu) {
        if (book.menu(menu, clock.millis())) refresh();
    }

    private void tab(TabWidget stats) {
        if (book.read(stats.lines(), true, clock.millis())) refresh();
    }

    private void refresh() {
        var next = book.inputs();
        boolean changed = !next.equals(inputs);
        inputs = next;
        if (changed) {
            total.set(inputs.tracking());
            find.set(inputs.mf());
            tier.set(inputs.word());
        }
        if (!Islands.id(values.get(SkyblockValues.ISLAND).orElse("")).equals("hub")) {
            if (odds != null) {
                stop();
                odds = null;
                card.clear();
                rares.values().forEach(r -> {
                    r.chance.clear();
                    r.dry.clear();
                    r.expected.clear();
                });
                drops.values().forEach(ValuePublisher::clear);
            }
            return;
        }
        if (digs == null) digs = context.service(Triggers.class).listen(DianaCreatures.DUG, ignored -> {
            huntingUntil = clock.millis() + 600_000;
            show();
        });
        if (!changed && odds != null) return;
        odds = DianaRateMath.calculate(inputs.griffin(), inputs.tracking(), inputs.mf());
        rares.forEach((kind, r) -> publish(r.chance, odds.rares().get(kind)));
        drops.forEach((reward, publisher) -> publish(publisher, odds.kills().get(reward)));
        expected();
        updateStreaks();
    }

    private static void publish(ValuePublisher<Double> publisher, Double probability) {
        if (probability == null) publisher.clear();
        else publisher.set(100 * probability);
    }

    private void expected() {
        if (odds == null) return;
        double rate = values.get(RATE).orElse(0.0);
        rares.forEach((kind, r) -> {
            var chance = odds.rares().get(kind);
            if (chance != null && rate > 0) r.expected.set(chance * rate);
            else r.expected.clear();
        });
    }

    private final Map<RareKind, DianaRateCard.Streak> streaks = new EnumMap<>(RareKind.class);

    private void updateStreaks() {
        if (odds == null) return;
        streaks.clear();
        rares.forEach((kind, r) -> {
            var chance = odds.rares().get(kind);
            long since = values.get(r.since).orElse(0L);
            var dry = chance == null ? OptionalDouble.empty() : DianaRateMath.dry(chance, since);
            if (dry.isPresent()) {
                r.dry.set(100 * dry.getAsDouble());
                streaks.put(kind, new DianaRateCard.Streak(since, dry.getAsDouble()));
            } else r.dry.clear();
        });
        show();
    }

    private void show() {
        long now = clock.millis();
        if (odds == null || odds.rares().isEmpty() || !settings.get(HUD)
                || !values.get(DianaCreatures.RITUAL).orElse(true)
                || (now >= huntingUntil && !DianaCreatures.holdsSpade(values))) {
            card.clear();
            if (timer != null) timer.close();
            timer = null;
            return;
        }
        long unit = now - inputs.at() < 3_600_000 ? 60_000 : 3_600_000;
        nextAge = inputs.at() <= 0 ? Long.MAX_VALUE : now + unit - (now - inputs.at()) % unit;
        card.set(new DianaRateCard(inputs, odds, settings.get(STREAK) ? Map.copyOf(streaks) : Map.of(),
                DianaRateCard.age(now, inputs.at())));
        if (timer == null) timer = context.scheduler().every(20, this::expire);
    }

    private void expire() {
        long now = clock.millis();
        if (now >= nextAge || (now >= huntingUntil && !DianaCreatures.holdsSpade(values))) show();
    }

    private void stop() {
        if (digs != null) digs.close();
        if (timer != null) timer.close();
        digs = timer = null;
        huntingUntil = 0;
    }
}
