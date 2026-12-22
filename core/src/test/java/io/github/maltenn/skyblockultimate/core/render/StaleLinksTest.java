package io.github.maltenn.skyblockultimate.core.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Stale;
import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

class StaleLinksTest {
    private static final Stale BOTH = new Stale(true, true, false, 40);
    private final StaleLinks links = new StaleLinks();

    private void finish(Integer... ids) {
        links.end(BOTH);
        var actual = new HashSet<Integer>();
        links.forEachHidden(actual::add);
        assertEquals(Set.of(ids), actual);
        assertEquals(ids.length, links.hiddenNow());
    }

    private void tagOnly(long tick, double x, Integer... ids) {
        links.begin(tick);
        links.tag(101, x, 2, 0);
        finish(ids);
    }

    private void paired(long tick) {
        links.begin(tick);
        links.tag(101, 0, 2, 0);
        links.body(100, 0, 0, 0, 40, false);
        finish();
    }

    @Test
    void requiresContinuousStillnessAndCountsOnlyOnce() {
        paired(0);
        tagOnly(5, 0);
        tagOnly(44, 0.04);
        tagOnly(45, 0.05, 101);
        assertEquals(1, links.newlyHidden());
        tagOnly(50, 0.06);
        tagOnly(89, 0.06);
        tagOnly(90, 0.06, 101);
        assertEquals(0, links.newlyHidden());
        paired(95);
        tagOnly(100, 0);
        tagOnly(139, 0);
    }

    @Test
    void aStandCountedDuringItsFlashIsNotCountedAgainAsAnOrphan() {
        var counted = new HashSet<Integer>();
        counted.add(101);
        var scan = new StaleLinks(counted::add);
        for (int tick : new int[]{0, 5, 45}) {
            scan.begin(tick);
            if (tick == 0) scan.body(100, 0, 0, 0, 10, false);
            scan.tag(101, 0, 2, 0);
            scan.tag(102, 0, 3, 0);
            scan.end(BOTH);
        }
        assertEquals(2, scan.hiddenNow());
        assertEquals(1, scan.newlyHidden());
        assertEquals(Set.of(101, 102), counted);
    }

    @Test
    void ignoresUnpairedLabelsAndForgetsAfterOneMissingScan() {
        tagOnly(0, 0);
        tagOnly(200, 0);
        paired(205);
        tagOnly(210, 0);
        links.begin(215);
        finish();
        assertEquals(0, links.tracked());
        tagOnly(260, 0);
        tagOnly(310, 0);
    }

    @Test
    void usesLastBodyDistanceUnlessDead() {
        paired(0);
        links.begin(5);
        for (int id : new int[]{100, 200}) {
            links.body(id, 0, 0, 0, 60, id == 200);
            links.tag(id + 1, 0, 2, 0);
        }
        finish();
        for (int tick : new int[]{10, 50}) {
            links.begin(tick);
            links.tag(101, 0, 2, 0);
            links.tag(201, 0, 2, 0);
            if (tick == 10) finish();
            else finish(201);
        }
    }

    @Test
    void nearestEligibleBodyWinsAndGeometryIsBounded() {
        links.begin(0);
        for (int gap = 1; gap <= 5; gap++) {
            links.body(gap * 100, 0, 0, 0, 10, false);
            links.tag(gap * 100 + gap, 1.5, 4, 0);
        }
        links.body(299, 0, 0, 0, 60, false);
        links.body(600, 0, 0, 0, 10, false);
        links.tag(601, 0, -0.1, 0);
        links.tag(602, 0, 4.1, 0);
        links.tag(603, 1, 1, 1.2);
        finish();
        for (int tick : new int[]{5, 45}) {
            links.begin(tick);
            for (int gap = 1; gap <= 5; gap++) links.tag(gap * 100 + gap, 1.5, 4, 0);
            links.tag(601, 0, -0.1, 0);
            links.tag(602, 0, 4.1, 0);
            links.tag(603, 1, 1, 1.2);
            if (tick == 5) finish();
            else finish(101, 202, 303, 404);
        }
    }

    @Test
    void modelsNeedLostLabelOrSustainedHealthProfile() {
        links.begin(0);
        links.model(100, 0, 0, 0, false);
        links.tag(101, 0, 2, 0);
        finish();
        for (int tick : new int[]{5, 25, 44, 45, 50}) {
            links.begin(tick);
            links.model(100, 0, 0, 0, false);
            links.model(200, tick == 50 ? 0.1 : 0, 0, 0, true);
            links.model(300, 0, 0, 0, false);
            if (tick == 50) links.tag(101, 0, 2, 0);
            if (tick == 45) finish(100, 200);
            else finish();
        }
    }

    @Test
    void stillLoadedPartnersOutsideGeometryDoNotCountAsGone() {
        paired(0);
        for (int tick : new int[]{5, 50}) {
            links.begin(tick);
            links.model(100, 10, 0, 0, false);
            links.tag(101, 0, 2, 0);
            finish();
        }
    }

    @Test
    void stableSizeClearAndOverflowFailOpen() {
        for (int tick = 0; tick < 20; tick += 5) {
            links.begin(tick);
            for (int id = 10000; id < 14096; id++) links.model(id, 0, 0, 0, true);
            finish();
            assertEquals(4096, links.tracked());
        }
        links.begin(60);
        for (int id = 10000; id <= 14096; id++) links.model(id, 0, 0, 0, true);
        finish();
        assertEquals(0, links.tracked());
        paired(65);
        tagOnly(70, 0);
        tagOnly(110, 0, 101);
        links.clear();
        assertEquals(0, links.hiddenNow());
        assertEquals(0, links.newlyHidden());
        assertEquals(0, links.tracked());
        tagOnly(160, 0);
    }

    @Test
    void rejectsUnsafeGrace() {
        assertThrows(IllegalArgumentException.class, () -> new Stale(true, true, true, 19));
        assertThrows(IllegalArgumentException.class, () -> new Stale(true, true, true, 201));
    }
}
