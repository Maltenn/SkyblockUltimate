package io.github.maltenn.skyblockultimate.core.doing;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.skyblock.Activity;
import io.github.maltenn.skyblockultimate.api.world.GuideLines;
import io.github.maltenn.skyblockultimate.core.Kernel;
import io.github.maltenn.skyblockultimate.core.world.GuideLineOrder;
import java.util.List;
import java.util.function.Predicate;
import org.junit.jupiter.api.Test;

/** What the activity hides, and what it never does. */
class ShownWithTest {
    private final Kernel kernel = new Kernel(List.of(), (owner, during, error) -> fail(error));
    private final GuideLineOrder order = new GuideLineOrder(kernel.clientThread(), kernel.features(),
            kernel.scheduler().scopedTo(Id.of("test.order")));

    private GuideLines.Line join(String feature, GuideLines.Rank rank) {
        var made = new GuideLines.Line[1];
        made[0] = order.join(Id.of(feature), rank, () -> { if (made[0] != null && !made[0].waits()) made[0].lead(true); });
        if (!made[0].waits()) made[0].lead(true);
        return made[0];
    }

    private void shown(Predicate<Id> shown) {
        order.setShown(shown);
        for (int i = 0; i < 40; i++) kernel.tick();
    }

    @Test void aGuideOfSomethingElseGivesTheLineAway() {
        // By rank the commission would keep it.
        var commission = join("mining.commission_route", GuideLines.Rank.STARTED);
        var hives = join("foraging.honeyhive", GuideLines.Rank.STARTED);
        shown(id -> ActivityTable.shows(id, Activity.HIVES));
        assertTrue(commission.waits());
        assertTrue(hives.leads());
        shown(id -> ActivityTable.shows(id, Activity.COMMISSIONS));
        assertTrue(commission.leads());
        assertTrue(hives.waits());
        shown(id -> ActivityTable.shows(id, null));
        assertTrue(commission.waits());
        assertTrue(hives.waits());
    }

    @Test void whatNoActivityOwnsAlwaysShows() {
        for (var activity : Activity.values()) assertTrue(ActivityTable.shows(Id.of("combat.rescue"), activity));
        assertTrue(ActivityTable.shows(Id.of("combat.rescue"), null));
    }

    @Test void everyFeatureOfTheTableShowsWithSomething() {
        for (var id : ActivityTable.all()) {
            assertTrue(java.util.Arrays.stream(Activity.values()).anyMatch(a -> ActivityTable.shows(Id.of(id), a)), id);
        }
    }
}
