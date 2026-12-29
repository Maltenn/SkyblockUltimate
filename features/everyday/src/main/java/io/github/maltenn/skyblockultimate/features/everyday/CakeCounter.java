package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.api.world.MobsUpdated;
import java.time.Duration;
import java.time.InstantSource;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;

/**
 * Says once, on coming home, how many cakes your Cake Counters counted since the last visit, and points out a Cake
 * Soul you find.
 */
@RegisterFeature(id = "everyday.cake_counter")
public final class CakeCounter implements Feature {
    private static final String ID = "everyday.cake_counter";
    public static final Setting<Boolean> VISIT = Setting.toggle(ID + ".visit", true);
    public static final Setting<Boolean> SOUL = Setting.toggle(ID + ".soul", true);
    static final Id SOUL_FOUND = Id.of("cakes.soul_found");
    private static final String LABEL = "counts";
    /** Shorter trips add to the next line. */
    private static final long AWAY = 3600;
    private static final long DAY = 86400;
    private static final int LOOK_TICKS = 20 * 180;
    /** Both lines of a counter and its neighbours come into view within this. */
    private static final int GATHER_TICKS = 100;

    public static void registerPatterns(BiConsumer<String, TextPattern> observed) {
        for (var pattern : List.of(CakeCounterPatterns.EATEN, CakeCounterPatterns.SOULS, CakeCounterPatterns.SOUL)) {
            observed.accept(CakeCounterPatterns.SOURCE, pattern);
        }
    }

    private FeatureContext context;
    private Values values;
    private Settings settings;
    private Tracker tracker;
    private InstantSource clock;
    private Mobs mobs;
    private Subscription reading, listening, ending;
    private CakeTally now = new CakeTally();
    private boolean looked;

    @Override public void activate(FeatureContext context) {
        this.context = context;
        values = context.service(Values.class);
        settings = context.service(Settings.class);
        tracker = context.service(Trackers.class).tracker(context.featureId());
        clock = context.service(InstantSource.class);
        mobs = context.service(Mobs.class);
        context.own(context.service(ChatPatterns.class).on(context.featureId(), CakeCounterPatterns.SOUL, m -> soul()));
        context.own((Subscription) this::stop);
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> look()));
        context.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> look()));
        context.own(values.observe(SkyblockValues.GUEST, ignored -> look()));
        context.own(settings.onChange(VISIT, ignored -> look()));
        look();
    }

    private boolean home() {
        return settings.get(VISIT) && values.get(SkyblockValues.PROFILE_ID).isPresent()
                && Islands.id(values.get(SkyblockValues.ISLAND).orElse("")).equals("private_island")
                && !values.get(SkyblockValues.GUEST).orElse(true);
    }

    /** Reading name tags costs time, so it ends with the first answer. */
    private void look() {
        if (!home()) {
            stop();
            looked = false;
            return;
        }
        if (looked) return;
        looked = true;
        now = new CakeTally();
        reading = mobs.need();
        listening = context.on(MobsUpdated.class, ignored -> read());
        ending = context.scheduler().after(LOOK_TICKS, this::stop);
    }

    private void read() {
        boolean first = now.isEmpty();
        now.read(mobs.nameTags(), clock.instant().getEpochSecond());
        if (!first || now.isEmpty()) return;
        ending.close();
        ending = context.scheduler().after(GATHER_TICKS, () -> {
            stop();
            report();
        });
    }

    private void stop() {
        if (reading != null) reading.close();
        if (listening != null) listening.close();
        if (ending != null) ending.close();
        reading = listening = ending = null;
    }

    private void report() {
        var before = CakeTally.load(tracker.label(LABEL).orElse(""));
        var gain = now.since(before);
        if (gain.isPresent() && gain.get().seconds() < AWAY) return;
        before.take(now);
        tracker.setLabel(LABEL, before.save());
        gain.ifPresent(this::tell);
    }

    private void tell(CakeTally.Gain gain) {
        var text = new StringBuilder("Cake Counter: ");
        if (gain.cakes() > 0) text.append(Format.signed(gain.cakes())).append(gain.cakes() == 1 ? " cake" : " cakes");
        if (gain.souls() > 0) {
            text.append(gain.cakes() > 0 ? ", " : "").append(Format.signed(gain.souls()))
                    .append(gain.souls() == 1 ? " soul" : " souls");
        }
        text.append(" in ").append(ReminderWords.length(Duration.ofSeconds(gain.seconds())));
        // Shorter than this, a rate per day would be a guess.
        if (gain.seconds() >= 2 * DAY && gain.cakes() > 0) {
            text.append(" · ").append(Format.shortNumber(Math.round((double) gain.cakes() * DAY / gain.seconds())))
                    .append(" a day");
        }
        context.service(Alerts.class).line(text.toString(), 6);
        context.service(Triggers.class).fire(Id.of("cakes.counted"),
                Map.of("cakes", gain.cakes(), "souls", gain.souls(), "seconds", gain.seconds()));
    }

    private void soul() {
        context.service(Triggers.class).fire(SOUL_FOUND, Map.of());
        if (!settings.get(SOUL)) return;
        var alerts = context.service(Alerts.class);
        alerts.notice("CAKE_SOUL|minecraft:cake", "Cake Soul found", 4);
        alerts.sound(Alerts.Sound.RARE);
    }
}
