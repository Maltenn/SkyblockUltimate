package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.skyblock.SidebarChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.lang.ref.WeakReference;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Publishes {@code dungeon.floor} and {@code dungeon.seconds} while any feature that builds on them is on, so that
 * switching the score card off does not take the floor from the map, the copilot and everybody else.
 */
final class RunFacts {
    /** The features that use an entry keep it alive. */
    private static final Map<Values, WeakReference<RunFacts>> SHARED = new WeakHashMap<>();

    private final RunClock clock = new RunClock();
    private final ValuePublisher<String> floor;
    private final ValuePublisher<Long> seconds;
    private int users;

    private RunFacts(Values values) {
        floor = values.publish(DungeonRun.FLOOR);
        seconds = values.publish(DungeonRun.SECONDS);
    }

    private static RunFacts of(Values values) {
        var known = SHARED.get(values);
        var facts = known == null ? null : known.get();
        if (facts == null) {
            facts = new RunFacts(values);
            SHARED.put(values, new WeakReference<>(facts));
        }
        return facts;
    }

    /** Call at the end of an activation, once the feature listens to the two values. */
    static void open(FeatureContext context) {
        var values = context.service(Values.class);
        var state = context.service(SkyblockState.class);
        var facts = of(values);
        facts.users++;
        context.own(() -> facts.release(values));
        context.on(SidebarChanged.class, change -> facts.clock.update(DungeonText.lines(change.sidebar())));
        Runnable publish = () -> facts.publish(DungeonText.lines(state.sidebar()));
        facts.clock.update(DungeonText.lines(state.sidebar()));
        context.scheduler().every(10, publish);
        publish.run();
    }

    private void publish(List<String> side) {
        if (users == 0 || clock.floor() == null || DungeonText.floor(side).isEmpty()) return;
        floor.set(clock.floor());
        seconds.set(clock.seconds());
    }

    private void release(Values values) {
        if (--users > 0) return;
        SHARED.remove(values);
        floor.close();
        seconds.close();
    }
}
