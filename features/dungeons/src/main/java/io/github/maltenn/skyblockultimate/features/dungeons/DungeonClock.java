package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.SharedReading;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.SidebarChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.util.List;
import java.util.Map;

/**
 * The floor and the run time from the sidebar, as {@link DungeonRun#FLOOR} and {@link DungeonRun#SECONDS}.
 * Runs for whoever needs it, so the map, the Next card or Discord do not depend on the score card's switch.
 * While the run statistics are off it also says that a run ended, for the chest count, the arrow check and to-dos.
 */
final class DungeonClock implements Feature {
    static final SharedReading<DungeonClock> READING = new SharedReading<>(DungeonClock::new);

    private final RunClock clock = new RunClock();
    private boolean defeated;
    /** The floor of a run that ended below S, until the defeat line proves it was a win. */
    private String unproven;

    @Override
    public void activate(FeatureContext context) {
        Values values = context.service(Values.class);
        SkyblockState state = context.service(SkyblockState.class);
        ValuePublisher<String> floor = context.own(values.publish(DungeonRun.FLOOR));
        ValuePublisher<Long> seconds = context.own(values.publish(DungeonRun.SECONDS));
        context.on(SidebarChanged.class, change -> clock.update(DungeonText.lines(change.sidebar())));
        clock.update(DungeonText.lines(state.sidebar()));
        Runnable read = () -> {
            // A feature that runs on every island can be the one that keeps this going.
            if (!values.get(SkyblockValues.ISLAND).map(Islands::id).orElse("").equals("dungeon")) {
                floor.clear();
                seconds.clear();
                return;
            }
            List<String> side = DungeonText.lines(state.sidebar());
            if (clock.floor() == null || DungeonText.floor(side).isEmpty()) return;
            floor.set(clock.floor());
            seconds.set(clock.seconds());
        };
        context.scheduler().every(10, read);
        read.run();
        ends(context, values);
    }

    /** {@link DungeonStats} says it itself while it runs, together with the best time. */
    private void ends(FeatureContext context, Values values) {
        Triggers triggers = context.service(Triggers.class);
        ChatPatterns chat = context.service(ChatPatterns.class);
        context.own(chat.on(context.featureId(), DungeonStats.TEAM_SCORE, m -> {
            if (values.get(DungeonStats.RUNS).isPresent()) return;
            String floor = clock.floor() == null ? "" : clock.floor();
            String rank = m.group("rank");
            boolean won = defeated || rank.startsWith("S");
            defeated = false;
            unproven = won ? null : floor;
            triggers.fire(Id.of("dungeon.run_finished"), Map.of("floor", floor, "score", m.number("score"),
                    "rank", rank, "seconds", clock.seconds(), "best", false));
            if (won) triggers.fire(DungeonStats.BOSS_DEFEATED, Map.of("floor", floor));
        }));
        context.own(chat.on(context.featureId(), SplitCues.END, m -> {
            if (values.get(DungeonStats.RUNS).isPresent()) return;
            defeated = unproven == null;
            if (unproven != null) triggers.fire(DungeonStats.BOSS_DEFEATED, Map.of("floor", unproven));
            unproven = null;
        }));
    }
}
