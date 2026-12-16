package io.github.maltenn.skyblockultimate.domain.actionbar;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.EventPriority;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.skyblock.TreasureDistance;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.SimpleEventBus;
import io.github.maltenn.skyblockultimate.core.value.ValueRegistry;
import io.github.maltenn.skyblockultimate.domain.state.PublishedValues;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class TreasureDistanceTest {
    @Test
    void repeatedSegmentsStillReportDistanceAlongsideHealth() {
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        var events = new SimpleEventBus(thread, (owner, during, error) -> { throw new AssertionError(error); });
        var values = new ValueRegistry(thread);
        var patterns = new PatternCatalog();
        ActionBarState.register(patterns);
        var bar = new ActionBarState(patterns, new PublishedValues(values), events);
        List<Double> seen = new ArrayList<>();
        events.subscribe(Id.of("test"), TreasureDistance.class, EventPriority.NORMAL, e -> seen.add(e.meters()));
        bar.accept("395/3,143     TREASURE: 79.2m");
        bar.accept("395/3,143     TREASURE: 79.2m");
        bar.accept("TREASURE: 5m");
        assertEquals(List.of(79.2, 79.2, 5.0), seen);
        assertEquals(395L, values.get(SkyblockValues.HEALTH).orElseThrow());
    }
}
