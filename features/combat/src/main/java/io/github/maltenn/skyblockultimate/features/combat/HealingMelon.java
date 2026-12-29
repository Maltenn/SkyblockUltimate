package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.hud.*;
import io.github.maltenn.skyblockultimate.api.item.InventoryQuery;
import io.github.maltenn.skyblockultimate.api.schedule.Scheduler;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import java.time.Duration;
import java.time.InstantSource;
import java.util.List;
import java.util.Map;

@RegisterFeature(id = "combat.melon", islands = {"rift"})
public final class HealingMelon implements Feature {
    private static final String PREFIX = "combat.melon.";
    public static final Setting<Double> THRESHOLD = Setting.number(PREFIX + "hearts", 4, 0.5, 20);
    public static final Setting<String> WHERE = Setting.choice(PREFIX + "where", "chateau", "quest", "chateau", "rift");
    public static final Setting<Boolean> TITLE = Setting.toggle(PREFIX + "title", true);
    public static final Setting<Boolean> SOUND = Setting.toggle(PREFIX + "sound", true);
    public static final Setting<Boolean> WITHOUT = Setting.toggle(PREFIX + "without_melon", true);
    public static final Setting<Long> REPEAT = Setting.wholeNumber(PREFIX + "repeat_seconds", 0, 0, 30);

    public static final ValueKey<Double> HEARTS = ValueKey.of("rift.hearts", Double.class);
    public static final ValueKey<Double> MAX = ValueKey.of("rift.max_hearts", Double.class);
    public static final ValueKey<Boolean> LOW = ValueKey.of("rift.hearts_low", Boolean.class);
    public static final ValueKey<Long> MELONS = ValueKey.of("rift.melons", Long.class);
    public static final ValueKey<Long> HEAL = ValueKey.of("rift.melon_heal", Long.class);

    private Values values;
    private Settings settings;
    private PlayerPosition player;
    private InventoryQuery inventory;
    private Alerts alerts;
    private Triggers triggers;
    private InstantSource clock;
    private Scheduler scheduler;
    private Subscription ticker;
    private ValuePublisher<Double> hearts, max;
    private ValuePublisher<Boolean> low;
    private ValuePublisher<Long> melons, heal;
    private static final Told TOLD = new Told(Duration.ofMinutes(1));
    private Told.News news;
    private HealingMelonState state = HealingMelonState.EMPTY;
    private HealingMelonBag bag;
    private long nextScan;

    @Override
    public void activate(FeatureContext context) {
        SlayerSidebar.READING.join(context);
        news = TOLD.open(context);
        values = context.service(Values.class);
        settings = context.service(Settings.class);
        player = context.service(PlayerPosition.class);
        inventory = context.service(InventoryQuery.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        clock = context.service(InstantSource.class);
        scheduler = context.scheduler();
        hearts = context.own(values.publish(HEARTS));
        max = context.own(values.publish(MAX));
        low = context.own(values.publish(LOW));
        melons = context.own(values.publish(MELONS));
        heal = context.own(values.publish(HEAL));
        context.own(context.service(Hud.class).add(HudWidget.builder("combat.melon").hiddenByDefault().name("hud.combat.melon")
                .placement(Placement.below(Id.of("combat.slayer"), 4)).show(Show.WHEN_ACTIVE)
                .activity(LOW).happening(v -> v.get(LOW).orElse(false)).content(HealingMelonCard::content)
                .preview(HEARTS, 3.5).preview(MAX, 10.0).preview(LOW, true)
                .preview(MELONS, 1L).preview(HEAL, 9L).build()));
        context.own(this::stop);
        for (var key : List.of(SkyblockValues.ISLAND, SkyblockValues.SERVER)) {
            context.own(values.observe(key, ignored -> clear()));
        }
        // An id that goes is another profile; one that comes after a warp changes nothing.
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> {
            if (id.isEmpty()) clear();
        }));
        for (var key : List.of(SkyblockValues.AREA, SkyblockValues.TAB_AREA, SlayerTracker.BOSS)) {
            context.own(values.observe(key, ignored -> scope()));
        }
        context.own(settings.onChange(WHERE, ignored -> {
            scope();
            if (ticker != null) poll();
        }));
        for (var key : List.of(THRESHOLD, REPEAT, TITLE, SOUND, WITHOUT)) {
            context.own(settings.onChange(key, ignored -> {
                if (ticker != null) poll();
            }));
        }
        scope();
    }

    private void scope() {
        String area = values.get(SkyblockValues.AREA).filter(s -> !s.isBlank())
                .or(() -> values.get(SkyblockValues.TAB_AREA)).orElse("");
        if (!HealingMelonState.inScope(settings.get(WHERE), values.get(SlayerTracker.BOSS).orElse(""), area)) {
            stop();
        } else if (ticker == null) {
            ticker = scheduler.every(2, this::poll);
        }
    }

    private void stop() {
        if (ticker != null) ticker.close();
        ticker = null;
        clear();
    }

    private void clear() {
        if (state == HealingMelonState.EMPTY) return;
        state = HealingMelonState.EMPTY;
        bag = null;
        low.clear();
        hearts.clear();
        max.clear();
        melons.clear();
        heal.clear();
    }

    private void poll() {
        long now = clock.millis();
        var previous = state;
        var next = previous.read(player.vitals(), settings.get(THRESHOLD), settings.get(REPEAT), now);
        if (next == HealingMelonState.EMPTY) {
            clear();
            return;
        }
        state = next;
        if (next.hearts() != previous.hearts()) hearts.set(next.hearts());
        if (next.max() != previous.max()) max.set(next.max());
        if (next.dip() || (next.low() && now >= nextScan)) {
            var carried = HealingMelonBag.read(inventory);
            if (bag == null || carried.count() != bag.count()) melons.set(carried.count());
            if (bag == null || carried.heal() != bag.heal()) {
                if (carried.heal() > 0) heal.set(carried.heal());
                else heal.clear();
            }
            bag = carried;
            nextScan = now + 1000;
        }
        if (previous == HealingMelonState.EMPTY || previous.low() != next.low()) low.set(next.low());
        if (next.dip()) {
            triggers.fire(LOW.id(), Map.of("hearts", next.hearts(), "max", next.max(),
                    "melons", bag.count(), "heal", bag.heal(), "where", settings.get(WHERE)));
        }
        if (next.recovered()) triggers.fire(Id.of("rift.hearts_safe"), Map.of("hearts", next.hearts()));
        if (next.alert() && (bag.count() > 0 || settings.get(WITHOUT))) {
            String text = bag.count() > 0 ? "Heal · +" + bag.heal() + "❤" : "Low hearts · no melon";
            if (news.again(text)) return;
            if (settings.get(TITLE)) alerts.title(text, 1.5);
            else alerts.urgent(text, 3);
            if (settings.get(SOUND)) alerts.sound(Alerts.Sound.WARNING);
        }
    }
}
