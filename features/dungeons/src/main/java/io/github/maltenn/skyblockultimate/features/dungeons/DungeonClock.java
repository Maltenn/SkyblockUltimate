package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.SharedReading;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.SidebarChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.util.List;

/**
 * The floor and the run time from the sidebar, as {@link DungeonRun#FLOOR} and {@link DungeonRun#SECONDS}.
 * Runs for whoever needs it, so the map, the Next card or Discord do not depend on the score card's switch.
 */
final class DungeonClock implements Feature {
    static final SharedReading<DungeonClock> READING = new SharedReading<>(DungeonClock::new);

    private final RunClock clock = new RunClock();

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
    }
}
