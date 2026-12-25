package io.github.maltenn.skyblockultimate.features.everyday;

import static io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.hud.VanillaElement;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.PetReading;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.TabWidget;
import io.github.maltenn.skyblockultimate.api.skyblock.TabWidgetChanged;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Anchor;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.PlayerVitals;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.OptionalLong;

/** Read-only speed, oxygen, vitality and absorption from what the game shows and the client knows. */
@RegisterFeature(id = "everyday.extra_stats")
public final class ExtraStats implements Feature {
    private static final String PREFIX = "everyday.extra_stats.";
    public static final Setting<Boolean> SHOW_SPEED = Setting.toggle(PREFIX + "speed", true);
    /** Off by default so the card stays away while nothing is happening. */
    public static final Setting<Boolean> SPEED_ALWAYS = Setting.toggle(PREFIX + "speed_always", false).onlyIf(SHOW_SPEED);
    public static final Setting<Boolean> OXYGEN = Setting.toggle(PREFIX + "oxygen", true);
    public static final Setting<Boolean> MEASURED = Setting.toggle(PREFIX + "measured_air", true).onlyIf(OXYGEN);
    public static final Setting<Boolean> SHOW_VITALITY = Setting.toggle(PREFIX + "vitality", true);
    public static final Setting<Boolean> SHOW_ABSORPTION = Setting.toggle(PREFIX + "absorption", true);
    public static final Setting<Long> CAP = Setting.wholeNumber(PREFIX + "speed_cap", 0, 0, 1000);
    public static final Setting<Boolean> AIR_ALERT = Setting.toggle(PREFIX + "air_alert", true);
    public static final Setting<Long> AIR_SECONDS = Setting.wholeNumber(PREFIX + "air_alert_seconds", 3, 1, 15).onlyIf(AIR_ALERT);
    public static final Setting<Boolean> AIR_SOUND = Setting.toggle(PREFIX + "air_sound", true).onlyIf(AIR_ALERT);
    public static final Setting<Long> VITALITY_ALERT = Setting.wholeNumber(PREFIX + "vitality_alert_percent", 0, 0, 99);

    public static final ValueKey<Long> SPEED = ValueKey.of("extra_stats.speed", Long.class);
    public static final ValueKey<Long> SPEED_CAP = ValueKey.of("extra_stats.speed_cap", Long.class);
    public static final ValueKey<Long> AIR_TENTHS = ValueKey.of("extra_stats.air_tenths", Long.class);
    public static final ValueKey<Long> AIR_PERCENT = ValueKey.of("extra_stats.air_percent", Long.class);
    public static final ValueKey<Long> VITALITY_PERCENT = ValueKey.of("extra_stats.vitality_percent", Long.class);
    public static final ValueKey<Long> ABSORPTION = ValueKey.of("extra_stats.absorption", Long.class);

    private static final List<ValueKey<SkyblockItem>> ARMOR = List.of(ARMOR_HELMET, ARMOR_CHESTPLATE,
            ARMOR_LEGGINGS, ARMOR_BOOTS);
    private final StatMath.Arm dive = new StatMath.Arm();
    private long airLife = Long.MIN_VALUE;
    private final StatMath.Arm debuff = new StatMath.Arm();
    private Settings settings;
    private Values values;
    private Alerts alerts;
    private Triggers triggers;
    private PlayerPosition position;
    private SkyblockState state;
    private ValuePublisher<Long> speed, cap, tenths, airPercent, vitalityPercent, absorption;
    private ValuePublisher<ExtraStatsCard.View> card;
    private ExtraStatsCard.View previous;
    private Optional<PlayerVitals> vitals = Optional.empty();
    private OptionalLong live = OptionalLong.empty();
    private OptionalLong tabSpeed = OptionalLong.empty();
    private String pet = "";
    private long lastAbsorption;

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        position = context.service(PlayerPosition.class);
        state = context.service(SkyblockState.class);
        speed = context.own(values.publish(SPEED));
        cap = context.own(values.publish(SPEED_CAP));
        tenths = context.own(values.publish(AIR_TENTHS));
        airPercent = context.own(values.publish(AIR_PERCENT));
        vitalityPercent = context.own(values.publish(VITALITY_PERCENT));
        absorption = context.own(values.publish(ABSORPTION));
        card = context.own(values.publish(ExtraStatsCard.CARD));
        context.own(context.service(Hud.class).add(HudWidget.builder("everyday.extra_stats").hiddenByDefault().name("Extra stats")
                .placement(new Placement(new Placement.Target.Vanilla(VanillaElement.HOTBAR),
                        Anchor.TOP_RIGHT, Anchor.BOTTOM_LEFT, 4, -4, 1f))
                .show(Show.WHEN_ACTIVE).activity(ExtraStatsCard.CARD).rows(2)
                .happening(v -> v.get(ExtraStatsCard.CARD).isPresent())
                .content(ExtraStatsCard::content).preview(ExtraStatsCard.CARD, ExtraStatsCard.PREVIEW).build()));

        context.own(values.observe(ISLAND, ignored -> islandChanged()));
        for (var key : List.of(HEALTH, MAX_HEALTH, VITALITY, MAX_VITALITY, ARMOR_HELMET, ARMOR_CHESTPLATE,
                ARMOR_LEGGINGS, ARMOR_BOOTS, HELD_ITEM)) {
            context.own(values.observe(key, ignored -> update()));
        }
        for (var setting : List.of(SHOW_SPEED, SPEED_ALWAYS, OXYGEN, SHOW_VITALITY, SHOW_ABSORPTION, CAP, AIR_ALERT,
                AIR_SECONDS, AIR_SOUND, MEASURED, VITALITY_ALERT)) {
            context.own(settings.onChange(setting, ignored -> update()));
        }
        context.on(PetReading.class, event -> {
            if (values.get(ISLAND).isEmpty()) return;
            pet = event.dismissed() ? "" : event.name();
            update();
        });
        context.on(TabWidgetChanged.class, event -> {
            if (event.name().equals("Stats") && values.get(ISLAND).isPresent()) {
                tabSpeed = tab(event.widget());
                update();
            }
        });
        context.scheduler().every(5, this::poll);
        islandChanged();
    }

    private void islandChanged() {
        if (values.get(ISLAND).isPresent()) {
            tabSpeed = tab(state.tabList().widget("Stats"));
            poll(true);
            return;
        }
        for (var publisher : List.of(speed, cap, tenths, airPercent, vitalityPercent, absorption, card)) {
            publisher.clear();
        }
        previous = null;
        lastAbsorption = 0;
        pet = "";
        live = tabSpeed = OptionalLong.empty();
        vitals = Optional.empty();
        dive.update(false, true);
        airLife = Long.MIN_VALUE;
        debuff.update(false, true);
    }

    private static OptionalLong tab(Optional<TabWidget> widget) {
        if (widget.isEmpty()) return OptionalLong.empty();
        for (String line : widget.get().lines()) {
            var match = ExtraStatPatterns.SPEED.compiled().matcher(line);
            if (match.matches()) {
                try {
                    return OptionalLong.of(Long.parseLong(match.group("value").replace(",", "")));
                } catch (NumberFormatException ignored) {
                    // Ignore an overflowing stat.
                }
            }
        }
        return OptionalLong.empty();
    }

    private void poll() {
        poll(false);
    }

    private void poll(boolean islandChanged) {
        if (values.get(ISLAND).isEmpty()) return;
        double reading = position.walkSpeed().orElse(-1);
        long rounded = reading >= 0 && Double.isFinite(reading) ? Math.round(reading) : -1;
        var nextVitals = position.vitals();
        // Equipment, pet, settings and sidebar values already call update through their observers.
        if (!islandChanged && rounded == live.orElse(-1) && nextVitals.equals(vitals)) return;
        live = rounded < 0 ? OptionalLong.empty() : OptionalLong.of(rounded);
        vitals = nextVitals;
        update();
    }

    private void update() {
        String island = values.get(ISLAND).orElse(null);
        if (island == null) return;
        OptionalLong reading = live.isPresent() ? live : tabSpeed;
        long limit = SpeedCap.of(settings.get(CAP), values.get(ARMOR_HELMET).map(SkyblockItem::id),
                ARMOR.stream().flatMap(key -> values.get(key).stream()).map(SkyblockItem::id).toList(),
                values.get(HELD_ITEM).map(SkyblockItem::id), island, pet, reading.orElse(0));
        reading.ifPresentOrElse(speed::set, speed::clear);
        cap.set(limit);
        OptionalInt air = updateAir();
        long maxVitality = values.get(MAX_VITALITY).orElse(0L);
        OptionalLong vitality = updateVitality(maxVitality);
        long max = values.get(MAX_HEALTH).orElse(0L);
        long amount = updateAbsorption(island, max);

        boolean showAir = settings.get(OXYGEN) && air.isPresent();
        boolean showVitality = settings.get(SHOW_VITALITY) && vitality.isPresent();
        boolean showAbsorption = settings.get(SHOW_ABSORPTION) && amount > 0;
        boolean diving = showAir && (vitals.get().underwater() || air.getAsInt() < vitals.get().maxAir());
        boolean showSpeed = settings.get(SHOW_SPEED) && reading.isPresent()
                && (settings.get(SPEED_ALWAYS) || diving || showVitality || showAbsorption);
        var view = new ExtraStatsCard.View(showSpeed ? reading : OptionalLong.empty(), showSpeed ? limit : 0,
                showSpeed ? (live.isPresent() ? "Client" : "Tab") : "", showAir ? air : OptionalInt.empty(),
                showAir ? vitals.get().maxAir() : 0, showAir && vitals.get().underwater(),
                showVitality ? vitality : OptionalLong.empty(), showVitality ? maxVitality : 0,
                showAbsorption ? amount : 0, showAbsorption ? max : 0, settings.get(MEASURED));
        if (!view.equals(previous)) {
            previous = view;
            if (view.active()) card.set(view);
            else card.clear();
        }
    }

    private OptionalInt updateAir() {
        if (vitals.isEmpty() || vitals.get().maxAir() <= 0) {
            airLife = Long.MIN_VALUE;
            tenths.clear();
            airPercent.clear();
            return OptionalInt.empty();
        }
        var player = vitals.get();
        int air = player.air();
        boolean full = air == player.maxAir();
        long time = StatMath.airTenths(air);
        airPercent.set(StatMath.percent(air, player.maxAir()));
        // Extra Stats can activate before Low air. Never announce the first reading of a life.
        boolean baseline = airLife != player.life();
        airLife = player.life();
        boolean low = player.underwater() && !player.airProtected() && player.health() > 0 && air > 0
                && settings.get(AIR_ALERT) && air <= settings.get(AIR_SECONDS) * 20;
        if (dive.update(low, full && !low) && !baseline && values.get(LOW_AIR).isEmpty()) {
            alerts.title("Air: " + ExtraStatsCard.seconds(time) + " left", 1.5);
            if (settings.get(AIR_SOUND)) alerts.sound(Alerts.Sound.PING);
            triggers.fire(Id.of("extra_stats.low_air"), Map.of("tenths", time));
        }
        if (full && !player.underwater()) {
            tenths.clear();
            return OptionalInt.empty();
        }
        tenths.set(time);
        return OptionalInt.of(air);
    }

    private OptionalLong updateVitality(long max) {
        var current = values.get(VITALITY);
        if (current.isEmpty() || max <= 0) {
            vitalityPercent.clear();
            debuff.update(false, true);
            return OptionalLong.empty();
        }
        long value = current.get();
        long percent = StatMath.percent(value, max);
        vitalityPercent.set(percent);
        long threshold = settings.get(VITALITY_ALERT);
        double ratio = 100.0 * value / max;
        if (debuff.update(threshold > 0 && ratio <= threshold, ratio >= threshold + 10)) {
            alerts.title("Vitality " + percent + "%", 1.5);
            triggers.fire(Id.of("extra_stats.vitality_low"), Map.of("percent", percent, "vitality", value, "max", max));
        }
        return OptionalLong.of(value);
    }

    private long updateAbsorption(String island, long max) {
        if (island.equals("rift")) {
            absorption.clear();
            lastAbsorption = 0;
            return 0;
        }
        long amount = StatMath.absorption(values.get(HEALTH).orElse(0L), max, vitals);
        absorption.set(amount);
        boolean gained = lastAbsorption == 0 && amount > 0;
        lastAbsorption = amount;
        if (gained) triggers.fire(Id.of("extra_stats.absorption_gained"), Map.of("amount", amount));
        return amount;
    }
}
