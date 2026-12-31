package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.item.SlotOverlays;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.skyblock.ProfileChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.InstantSource;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Uses only the Crop Diagnostics menu the player opened for the timer and crop states.
 * Water low is inferred when neither positive water line appears on the bucket.
 */
@RegisterFeature(id = "garden.greenhouse")
public final class Greenhouse implements Feature {
    private static final String PREFIX = "garden.greenhouse.";
    public static final Setting<Boolean> READY_ALERT = Setting.toggle(PREFIX + "ready_alert", true);
    public static final Setting<Boolean> HIGHLIGHT_HARVEST = Setting.toggle(PREFIX + "highlight_harvest", true);
    public static final Setting<Boolean> HIGHLIGHT_WATER = Setting.toggle(PREFIX + "highlight_water", true);
    public static final Setting<Long> READY_HOURS = Setting.wholeNumber(PREFIX + "ready_hours", 4, 1, 24);

    public static final Setting<Boolean> HIDE_JELLYBEANS = Setting.toggle(PREFIX + "hide_jellybeans", false).more();

    public static final ValueKey<Long> NEXT_STAGE = ValueKey.of("garden.greenhouse_next_stage", Long.class);
    public static final ValueKey<Boolean> READY = ValueKey.of("garden.greenhouse_ready", Boolean.class);
    public static final ValueKey<String> STATUS = ValueKey.of("garden.greenhouse_status", String.class);
    public static final ValueKey<Boolean> HARVESTABLE = ValueKey.of("garden.greenhouse_harvestable", Boolean.class);
    public static final ValueKey<String> WATER = ValueKey.of("garden.greenhouse_water", String.class);

    static final String JELLYBEAN = "c526a56b80f56a6870f891d1d46fa7f8c71494cad24e94326da84b3829417b81";
    private static final int GREEN = 0x8056DF94;
    private static final int AMBER = 0x80FFAC42;
    private static final int RED = 0x60F7768E;

    private final GreenhouseClock clock = new GreenhouseClock();
    private InstantSource time;
    private Settings settings;
    private Tracker tracker;
    private Alerts alerts;
    private Triggers triggers;
    private Values values;
    private ValuePublisher<Long> nextStage;
    private ValuePublisher<Boolean> ready;
    private ValuePublisher<String> status;
    private ValuePublisher<Boolean> harvestable;
    private ValuePublisher<String> water;
    private Subscription marks;
    private boolean told;

    @Override
    public void activate(FeatureContext context) {
        time = context.service(InstantSource.class);
        settings = context.service(Settings.class);
        tracker = context.service(Trackers.class).tracker(context.featureId());
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        values = context.service(Values.class);
        nextStage = context.own(values.publish(NEXT_STAGE));
        ready = context.own(values.publish(READY));
        status = context.own(values.publish(STATUS));
        harvestable = context.own(values.publish(HARVESTABLE));
        water = context.own(values.publish(WATER));

        context.own((Subscription) this::closeMarks);
        context.own(settings.onChange(HIGHLIGHT_HARVEST, ignored -> renewMarks(context)));
        context.own(settings.onChange(HIGHLIGHT_WATER, ignored -> renewMarks(context)));
        renewMarks(context);
        var limits = context.own(context.service(RenderLimits.class).apply(RenderLimits.Limits.NONE));
        context.own(settings.onChange(HIDE_JELLYBEANS, ignored -> jellybeans(limits)));
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> jellybeans(limits)));
        jellybeans(limits);
        load();
        context.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> load()));
        context.on(ProfileChanged.class, ignored -> load());
        context.on(MenuChanged.class, event -> {
            if (event.opened() || event.menu().isEmpty() || event.menu().get().items().isEmpty()) told = false;
            event.menu().ifPresent(this::diagnose);
        });
        context.service(SkyblockState.class).menu().ifPresent(this::diagnose);
        context.scheduler().every(20, this::tick);
    }

    /**
     * They stand for days between crops of a few hours and hide them. Only the drawing: the plant is there as before.
     * Idea: SkyHanni #6423. Its head is the one of the layout's picture, greenhouse_crops.csv.
     */
    private void jellybeans(RenderLimits.Handle limits) {
        boolean hide = settings.get(HIDE_JELLYBEANS) && values.get(SkyblockValues.ISLAND).filter("garden"::equals).isPresent();
        limits.set(!hide ? RenderLimits.Limits.NONE : RenderLimits.Limits.of(
                new RenderLimits.Props(Set.of(), Set.of(JELLYBEAN), Set.of(), Set.of())));
    }

    private void closeMarks() {
        if (marks != null) marks.close();
        marks = null;
    }

    private void renewMarks(FeatureContext context) {
        closeMarks();
        if (settings.get(HIGHLIGHT_HARVEST) || settings.get(HIGHLIGHT_WATER)) {
            marks = context.service(SlotOverlays.class).addMenuSlots(context.featureId(), this::mark);
        }
    }

    private Optional<SlotDecoration> mark(MenuItem item, Menu menu) {
        if (!item.itemId().equals("minecraft:beacon") && !item.itemId().equals("minecraft:water_bucket")) {
            return Optional.empty();
        }
        if (!GreenhouseRead.isDiagnostics(menu)) return Optional.empty();
        if (settings.get(HIGHLIGHT_HARVEST) && item.itemId().equals("minecraft:beacon")
                && GreenhouseRead.beacon(menu).filter(b -> b.slot() == item.slot()).isPresent()) {
            return Optional.of(SlotDecoration.highlight(switch (GreenhouseRead.harvest(item)) {
                case READY -> GREEN;
                case DROPS -> AMBER;
                case GROWING -> RED;
            }));
        }
        if (settings.get(HIGHLIGHT_WATER) && item.itemId().equals("minecraft:water_bucket")
                && GreenhouseRead.bucket(menu).filter(b -> b.slot() == item.slot()).isPresent()) {
            return GreenhouseRead.water(item).map(w -> SlotDecoration.highlight(
                    w == GreenhouseRead.Water.OK ? GREEN : AMBER));
        }
        return Optional.empty();
    }

    private void clearDiagnosis() {
        status.clear();
        harvestable.clear();
        water.clear();
    }

    private void load() {
        clearDiagnosis();
        clock.restore(tracker.label(GreenhouseClock.DUE).orElse(""),
                tracker.label(GreenhouseClock.NOTIFIED).orElse("false"));
        publish(time.millis());
    }

    private void diagnose(Menu menu) {
        // Another player's crops are not the ones to wait for.
        if (values.get(SkyblockValues.GUEST).orElse(false)) return;
        if (menu.items().isEmpty() || !GreenhouseRead.isDiagnostics(menu)) return;
        var read = GreenhouseRead.read(menu);
        var state = read.status().map(s -> s.toLowerCase(Locale.ROOT).replace(' ', '_'));
        var moisture = read.water().map(GreenhouseRead.Water::id);
        state.ifPresentOrElse(status::set, status::clear);
        harvestable.set(read.harvestable());
        moisture.ifPresentOrElse(water::set, water::clear);
        read.nextStageSeconds().ifPresent(seconds -> {
            long now = time.millis();
            boolean moved = clock.read(now, seconds);
            clock.labels().forEach(tracker::setLabel);
            publish(now);
            if (moved) triggers.fire(Id.of("garden.greenhouse_stage_read"), Map.of("seconds", seconds));
        });
        // The first look at a menu can lack the lower slots; the beacon with the status is the last of them.
        if (told || GreenhouseRead.beacon(menu).isEmpty()) return;
        told = true;
        triggers.fire(Id.of("garden.greenhouse_diagnosed"), Map.of("status", state.orElse("unknown"),
                "harvestable", read.harvestable(), "water", moisture.orElse("unknown")));
    }

    private void publish(long now) {
        if (clock.stale(now, settings.get(READY_HOURS))) {
            clearDiagnosis();
            nextStage.clear();
            ready.clear();
            return;
        }
        clock.left(now).ifPresentOrElse(seconds -> {
            nextStage.set(seconds);
            ready.set(clock.dueNow(now));
        }, () -> {
            nextStage.clear();
            ready.clear();
        });
    }

    private void tick() {
        long now = time.millis();
        publish(now);
        if (!clock.takeAlert(now)) return;
        clock.labels().forEach(tracker::setLabel);
        if (settings.get(READY_ALERT)) {
            alerts.notice("minecraft:white_stained_glass", "Greenhouse ready", 3);
            alerts.sound(Alerts.Sound.PING);
        }
        triggers.fire(Id.of("garden.greenhouse_stage_ready"), Map.of("overdue_seconds", clock.overdueSeconds(now)));
    }
}
