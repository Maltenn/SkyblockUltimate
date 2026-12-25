package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.command.ModCommands;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.*;
import java.time.InstantSource;
import java.util.*;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * A word shortly before a crop milestone, in time to change to the pet that should get its experience,
 * and the way to a tier the player chose. Reads the counts and the rate of {@code garden.farming}.
 */
@RegisterFeature(id = "garden.milestone_alert", islands = {"garden"}, ownOnly = true)
public final class MilestoneAlert implements Feature, ModCommands.Command {
    public static final Setting<Long> GOAL =
            Setting.wholeNumber("garden.milestone_alert.goal", 0, 0, MilestoneTable.MAX);
    /** {@code Wheat 30, Carrot 40}: these crops have a goal of their own. */
    public static final Setting<String> GOALS = Setting.text("garden.milestone_alert.goals", "");
    public static final Setting<String> WARN =
            Setting.choice("garden.milestone_alert.warn", "goal", "goal", "every", "off");
    public static final Setting<Long> LEAD = Setting.wholeNumber("garden.milestone_alert.lead_seconds", 10, 3, 120);
    static final ValueKey<Long> GOAL_TIER = ValueKey.of("garden.milestone.goal", Long.class);
    static final ValueKey<Long> GOAL_LEFT = ValueKey.of("garden.milestone.goal_remaining", Long.class);
    static final ValueKey<Long> GOAL_ETA = ValueKey.of("garden.milestone.goal_eta", Long.class);
    private static final Id SOON = Id.of("garden.milestone.soon");
    private static final Pattern GOAL_TEXT = Pattern.compile("(?<crop>\\p{L}[\\p{L} ]*?)\\s+(?<tier>[0-9]{1,2}|off)");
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
    private Map<String, Integer> goals;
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
        goals = goals(settings.get(GOALS));
        ctx.own(settings.onChange(GOALS, text -> goals = goals(text)));
        ctx.own(ctx.service(ModCommands.class).add(ctx.featureId(), "cropgoal", this));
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
        long goal = goals.containsKey(crop) ? goals.get(crop) : settings.get(GOAL);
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

    /** Crop to tier, in the order typed; what names no crop is left out. */
    static Map<String, Integer> goals(String text) {
        var found = new LinkedHashMap<String, Integer>();
        for (String part : text.split(",")) {
            var match = GOAL_TEXT.matcher(part.strip());
            if (!match.matches()) continue;
            String number = match.group("tier");
            int tier = number.equals("off") ? 0 : Integer.parseInt(number);
            if (tier > 0 && tier <= MilestoneTable.MAX) crop(match.group("crop")).ifPresent(name -> found.put(name, tier));
        }
        return found;
    }

    private static Optional<String> crop(String typed) {
        String text = typed.strip().toLowerCase(Locale.ROOT);
        if (text.isEmpty()) return Optional.empty();
        var fits = MilestoneTable.CROPS.keySet().stream().filter(name -> name.toLowerCase(Locale.ROOT).startsWith(text)).toList();
        return fits.stream().filter(text::equalsIgnoreCase).findFirst().or(() -> fits.size() == 1 ? Optional.of(fits.getFirst()) : Optional.empty());
    }

    @Override
    public List<String> suggest(String typed) {
        return MilestoneTable.CROPS.keySet().stream().sorted().map(name -> name + " ").toList();
    }

    @Override
    public String run(String input) {
        String text = input.strip();
        if (text.isEmpty()) {
            return goals.isEmpty() ? "No goals yet. Try /sbu cropgoal wheat 30"
                    : goals.entrySet().stream().map(goal -> goal.getKey() + " " + goal.getValue()).collect(Collectors.joining(" · "));
        }
        var match = GOAL_TEXT.matcher(text);
        String tier = match.matches() ? match.group("tier") : text;
        String named = match.matches() ? match.group("crop") : "";
        if (!match.matches() && !text.matches("[0-9]{1,2}|off")) {
            throw new IllegalArgumentException("Say the crop and the tier: /sbu cropgoal wheat 30");
        }
        String name = named.isEmpty() ? values.get(FarmingRate.CROP).filter(MilestoneTable.CROPS::containsKey)
                .orElseThrow(() -> new IllegalArgumentException("Say which crop: /sbu cropgoal wheat 30"))
                : crop(named).orElseThrow(() -> new IllegalArgumentException("No crop called \"" + named + "\""));
        int goal = tier.equals("off") ? 0 : Integer.parseInt(tier);
        if (goal > MilestoneTable.MAX) throw new IllegalArgumentException("The last tier is " + MilestoneTable.MAX);
        var next = new LinkedHashMap<>(goals);
        if (goal == 0) next.remove(name);
        else next.put(name, goal);
        settings.set(GOALS, next.entrySet().stream().map(each -> each.getKey() + " " + each.getValue()).collect(Collectors.joining(", ")));
        return goal == 0 ? "No goal for " + name : "Goal: " + name + " " + goal;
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
