package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.*;
import java.time.InstantSource;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * A word shortly before a crop milestone, in time to change to the pet that should get its experience,
 * and the way to a tier the player chose. Reads the counts and the rate of {@code garden.farming}.
 */
@RegisterFeature(id = "garden.milestone_alert", islands = {"garden"}, ownOnly = true)
public final class MilestoneAlert implements Feature {
    public static final Setting<Long> GOAL =
            Setting.wholeNumber("garden.milestone_alert.goal", 0, 0, MilestoneTable.MAX);
    public static final Setting<String> WARN =
            Setting.choice("garden.milestone_alert.warn", "goal", "goal", "every", "off");
    public static final Setting<Long> LEAD = Setting.wholeNumber("garden.milestone_alert.lead_seconds", 10, 3, 120);
    static final ValueKey<Long> GOAL_TIER = ValueKey.of("garden.milestone.goal", Long.class);
    static final ValueKey<Long> GOAL_LEFT = ValueKey.of("garden.milestone.goal_remaining", Long.class);
    static final ValueKey<Long> GOAL_ETA = ValueKey.of("garden.milestone.goal_eta", Long.class);
    private static final Id SOON = Id.of("garden.milestone.soon");
    /** The first counts of a run give a wild rate. */
    private static final long STEADY = 5_000;
    /** Crop and tier already announced: a corrected count or a warp does not repeat them. */
    private static final Kept<Set<String>> TOLD = new Kept<>(HashSet::new);

    private Values values;
    private Settings settings;
    private Alerts alerts;
    private Triggers triggers;
    private InstantSource clock;
    private ValuePublisher<Long> goalTier;
    private ValuePublisher<Long> goalLeft;
    private ValuePublisher<Long> goalEta;
    private Set<String> told;
    private String crop;
    private long since;

    @Override
    public void activate(FeatureContext ctx) {
        GardenReadings.FARMING.join(ctx);
        values = ctx.service(Values.class);
        settings = ctx.service(Settings.class);
        alerts = ctx.service(Alerts.class);
        triggers = ctx.service(Triggers.class);
        clock = ctx.service(InstantSource.class);
        goalTier = ctx.own(values.publish(GOAL_TIER));
        goalLeft = ctx.own(values.publish(GOAL_LEFT));
        goalEta = ctx.own(values.publish(GOAL_ETA));
        crop = "";
        told = TOLD.open(ctx);
        ctx.own(values.observe(SkyblockValues.PROFILE_ID, id -> told = TOLD.of(values)));
        ctx.scheduler().every(10, this::update);
    }

    private void update() {
        String now = values.get(FarmingRate.CROP).orElse("");
        if (!now.equals(crop)) {
            crop = now;
            since = clock.millis();
        }
        MilestoneTable table = MilestoneTable.CROPS.get(crop);
        long tier = values.get(FarmingRate.TIER).orElse((long) MilestoneTable.MAX);
        long left = values.get(FarmingRate.LEFT).orElse(0L);
        if (table == null || tier >= MilestoneTable.MAX || left <= 0) {
            goalTier.clear();
            goalLeft.clear();
            goalEta.clear();
            return;
        }
        long next = tier + 1;
        long rate = values.get(FarmingRate.PER_HOUR).orElse(0L);
        long goal = settings.get(GOAL);
        String warn = settings.get(WARN);
        if (warn.equals("every")) soon(next, left, rate);
        if (goal < next) {
            goalTier.clear();
            goalLeft.clear();
            goalEta.clear();
            return;
        }
        long toGoal = left + table.total((int) goal) - table.total((int) next);
        goalTier.set(goal);
        goalLeft.set(toGoal);
        if (rate > 0) goalEta.set(seconds(toGoal, rate));
        else goalEta.clear();
        if (!warn.equals("off")) soon(goal, toGoal, rate);
    }

    private void soon(long tier, long crops, long rate) {
        if (rate <= 0 || clock.millis() - since < STEADY) return;
        long seconds = seconds(crops, rate);
        if (seconds > settings.get(LEAD) || !told.add(crop + " " + tier)) return;
        triggers.fire(SOON, Map.of("crop", crop, "tier", tier, "seconds", seconds));
        alerts.notice("minecraft:" + values.get(FarmingRate.CROP_ICON).orElse("wheat"),
                crop + " " + tier + " in " + seconds + "s", 3);
        alerts.sound(Alerts.Sound.BELL);
    }

    private static long seconds(long crops, long perHour) {
        return (long) Math.ceil(crops * 3600.0 / perHour);
    }
}
