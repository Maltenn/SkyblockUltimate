package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.item.MenuClick;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.item.TooltipLine;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;

/**
 * The upgrade the player clicked without enough chocolate, and when there will be enough. The time is worked
 * out in the menu, because the factory goes on while nobody looks and the estimate of the balance does not.
 */
final class FactoryGoal {
    /**
     * @param due epoch seconds
     * @param told whether the line was shown, or the player saw it in the menu
     */
    record Goal(String name, int level, String target, long due, boolean told) {
        String encode() {
            return String.join("|", "v1", name, Integer.toString(level), target, Long.toString(due), Boolean.toString(told));
        }

        static Goal decode(String text) {
            String[] parts = text.split("\\|", -1);
            if (parts.length != 6 || !parts[0].equals("v1") || parts[1].isBlank() || parts[3].isBlank()) return null;
            try {
                return new Goal(parts[1], Integer.parseInt(parts[2]), parts[3], Long.parseLong(parts[4]),
                        Boolean.parseBoolean(parts[5]));
            } catch (NumberFormatException damaged) {
                return null;
            }
        }
    }

    private static final int OUTLINE = 0xFF000000 | SlotText.GOLD;
    private static final String LABEL = "goal";

    private final Settings settings;
    private final InstantSource clock;
    private final Tracker tracker;
    private final Alerts alerts;
    private final Runnable changed;
    private String profile;
    private Goal goal;

    /** @param changed called after a click chose or dropped a goal */
    FactoryGoal(FeatureContext context, Tracker tracker, Runnable changed) {
        this.tracker = tracker;
        this.changed = changed;
        settings = context.service(Settings.class);
        clock = context.service(InstantSource.class);
        alerts = context.service(Alerts.class);
        var values = context.service(Values.class);
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> identify(id.orElse(null))));
        values.get(SkyblockValues.PROFILE_ID).ifPresent(this::identify);
        settings.get(ChocolateFactory.GOAL);
    }

    private void identify(String id) {
        if (id == null || id.equals(profile)) {
            if (id == null) {
                profile = null;
                goal = null;
            }
            return;
        }
        // A goal chosen before the profile was known belongs to it.
        boolean early = profile == null && goal != null;
        profile = id;
        if (early) save();
        else goal = tracker.label(LABEL).map(Goal::decode).orElse(null);
    }

    private void set(Goal next) {
        if (Objects.equals(goal, next)) return;
        goal = next;
        save();
    }

    private void save() {
        if (profile != null) tracker.setLabel(LABEL, goal == null ? "" : goal.encode());
    }

    private boolean on() {
        return settings.get(ChocolateFactory.GOAL);
    }

    /** A right click on the Time Tower starts it, so only the left button chooses. */
    void click(MenuClick click, FactoryRank.Ranking ranking) {
        if (!on() || click.button() != 0) return;
        var reading = ranking.plan().reading();
        for (var upgrade : reading.upgrades()) {
            if (upgrade.slot() != click.slot() || upgrade.maxed()) continue;
            Long wait = ranking.until(upgrade.cost());
            if (wait == null || wait == 0 || reading.cap() > 0 && upgrade.cost() > reading.cap()) return;
            set(chosen(upgrade) ? null : new Goal(upgrade.name(), upgrade.level(), upgrade.target(),
                    clock.instant().getEpochSecond() + wait, false));
            changed.run();
            return;
        }
    }

    private boolean chosen(FactoryRead.Upgrade upgrade) {
        return goal != null && goal.name.equals(upgrade.name()) && goal.level == upgrade.level();
    }

    /** What the open menu says: the goal may be bought, or be there sooner or later than worked out before. */
    void read(FactoryRank.Ranking ranking) {
        if (goal == null) return;
        for (var upgrade : ranking.plan().reading().upgrades()) {
            if (!upgrade.name().equals(goal.name)) continue;
            if (upgrade.level() != goal.level || upgrade.maxed()) {
                set(null);
                return;
            }
            Long wait = ranking.until(upgrade.cost());
            if (wait == null) return;
            // The player sees it here, so a goal that is already there needs no line afterwards.
            if (wait == 0) set(new Goal(goal.name, goal.level, goal.target, goal.due, true));
            else {
                long due = clock.instant().getEpochSecond() + wait;
                // Rounding moves it by a second or two on every look.
                if (goal.told || Math.abs(due - goal.due) > 5) {
                    set(new Goal(goal.name, goal.level, goal.target, due, false));
                }
            }
            return;
        }
    }

    void tick(boolean menuOpen) {
        if (goal == null || goal.told || menuOpen || !on() || clock.instant().getEpochSecond() < goal.due) return;
        set(new Goal(goal.name, goal.level, goal.target, goal.due, true));
        alerts.line("You can buy " + goal.target + " · /cf", 4);
    }

    /** The other marks with a gold frame around the goal. */
    Map<Integer, Optional<SlotDecoration>> mark(Map<Integer, Optional<SlotDecoration>> marks, FactoryRead.Reading reading) {
        if (goal == null || !on()) return marks;
        for (var upgrade : reading.upgrades()) {
            if (!chosen(upgrade)) continue;
            var framed = new HashMap<>(marks);
            framed.put(upgrade.slot(), Optional.of(marks.getOrDefault(upgrade.slot(), Optional.empty())
                    .map(mark -> new SlotDecoration(mark.text(), mark.textRgb(), mark.highlight(), mark.corner(),
                            mark.cornerRgb(), OptionalInt.of(OUTLINE)))
                    .orElseGet(() -> SlotDecoration.outline(OUTLINE))));
            return framed;
        }
        return marks;
    }

    List<TooltipLine> explain(List<TooltipLine> lines, int slot, FactoryRead.Reading reading) {
        if (goal == null || !on()) return lines;
        for (var upgrade : reading.upgrades()) {
            if (upgrade.slot() != slot || !chosen(upgrade)) continue;
            long left = goal.due - clock.instant().getEpochSecond();
            var all = new ArrayList<>(lines);
            all.add(new TooltipLine(left > 0 && !goal.told ? "Reminder in " + FactoryCards.duration(left)
                    + " · click to drop" : "Your goal: you can buy it", TooltipLine.GOLD));
            return List.copyOf(all);
        }
        return lines;
    }
}
