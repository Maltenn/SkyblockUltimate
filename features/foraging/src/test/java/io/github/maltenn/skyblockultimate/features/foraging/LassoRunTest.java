package io.github.maltenn.skyblockultimate.features.foraging;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Mob;
import io.github.maltenn.skyblockultimate.api.world.NameTag;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.OptionalLong;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

class LassoRunTest {
    private static final Vec3 EYE = new Vec3(0, 0, 0);
    private static final Vec3 LOOK = new Vec3(1, 0, 0);
    private static final Mob BAT = mob(1, "Bat", 10, 0);
    private final LassoRun run = new LassoRun();

    private static Mob mob(int id, String name, double x, double z) {
        return new Mob(id, name, OptionalInt.empty(), OptionalLong.empty(), OptionalLong.empty(), false,
                Optional.empty(), false, List.of(), new Vec3(x, 0, z), Optional.empty());
    }

    private void hold() {
        run.cast(0, EYE, LOOK, List.of(BAT));
        run.bar(new LassoBar(7, 16, 20), 100, true);
    }

    private void scan(int x, long now, Mob... mobs) {
        run.reelTag(List.of(new NameTag(7, "REEL", new Vec3(x, 2, 0))), Optional.of(EYE),
                List.of(mobs), Pattern.compile("REEL"), now);
    }

    @Test void aim() {
        Mob side = mob(2, "Side", 1.732, 1);
        run.cast(0, EYE, LOOK, List.of(side, mob(3, "Far", 18, 0), BAT));
        assertEquals("Bat", run.name());
        var miss = new LassoRun();
        miss.cast(0, EYE, LOOK, List.of(side, mob(4, "Distant", 25, 0)));
        assertEquals("Unknown", miss.name());
    }

    @Test void claimWindow() {
        run.cast(0, EYE, LOOK, List.of());
        run.bar(new LassoBar(1, 10, 20), 100, true);
        run.bar(new LassoBar(1, 19, 20), 200, false);
        run.bar(new LassoBar(2, 19, 20), 3000, true);
        assertNull(run.progress(3000));
        assertEquals(LassoRun.State.CAST, run.state);
        run.reelSeconds = 5;
        assertEquals(60L, run.progress(3000));
        assertTrue(run.learning());
    }

    @Test void competingBars() {
        hold();
        run.bar(new LassoBar(8, 15, 20), 2500, true);
        assertTrue(run.ambiguous);
        assertNull(run.progress(2500));
        scan(10, 2600, BAT);
        assertNull(run.observedFill());
    }

    @Test void reverse() {
        hold();
        run.reelFill = .1;
        run.bar(new LassoBar(7, 17, 20), 600, false);
        assertEquals(50L, run.progress(600));
        run.bar(new LassoBar(7, 20, 20), 800, false);
        assertEquals(100L, run.progress(800));
    }

    @Test void estimate() {
        hold();
        run.bar(new LassoBar(7, 14, 20), 600, false);
        run.bar(new LassoBar(7, 10, 20), 1100, false);
        assertEquals(50L, run.progress(1100));
        assertTrue(run.learning());
        assertEquals(1.0, run.secondsLeft(1100));
        assertNull(run.secondsLeft(4100));
        run.tick(7100, false);
        assertEquals(LassoRun.Outcome.ESCAPED, run.outcome);
    }

    @Test void average() {
        var avg = new LassoRun.Average("", "", .9);
        avg.add(.1, .9);
        avg.add(.3, .9);
        avg.add(.95, .9);
        assertEquals(.2, avg.mean(), .000001);
        assertTrue(avg.summary().endsWith("|2"));
        var restored = new LassoRun.Average(avg.summary(), avg.history(), .9);
        for (int i = 0; i < 19; i++) restored.add(.3, .9);
        assertEquals(.3, restored.mean(), .00001);
    }

    @Test void earlyRecovery() {
        hold();
        run.attempt(300);
        assertEquals(LassoRun.Outcome.EARLY, run.outcome);
        run.bar(new LassoBar(7, 12, 20), 600, false);
        assertEquals(LassoRun.State.HOLD, run.state);
        assertNull(run.outcome);
    }

    @Test void readyAndCatch() {
        hold();
        scan(16, 500, BAT);
        assertEquals(LassoRun.State.HOLD, run.state);
        scan(10, 700, BAT);
        assertTrue(run.confirmed);
        run.attempt(850);
        scan(10, 900);
        assertEquals(150L, run.reaction);
        assertEquals("gone", run.how);
        assertEquals(LassoRun.Outcome.CAUGHT, run.outcome);
    }

    @Test void nextBar() {
        hold();
        scan(10, 700, BAT);
        run.attempt(850);
        run.bar(new LassoBar(8, 18, 20), 900, true);
        scan(10, 950, BAT);
        assertEquals(2, run.stage);
        assertEquals("Bat", run.name());
        assertEquals(LassoRun.State.HOLD, run.state);
        assertNull(run.reaction);
    }

    @Test void unknownTargetRequiresUniqueCue() {
        run.cast(0, EYE, LOOK, List.of());
        run.reelTag(List.of(new NameTag(3, "REEL", EYE), new NameTag(4, "REEL", LOOK)),
                Optional.of(EYE), List.of(BAT), Pattern.compile("REEL"), 100);
        assertEquals(LassoRun.State.CAST, run.state);
        scan(10, 200, BAT);
        assertEquals("Bat", run.name());
        assertEquals(LassoRun.State.READY, run.state);
    }

    @Test void walkingAwayLosesTheMob() {
        hold();
        run.reelTag(List.of(), Optional.of(new Vec3(-25, 0, 0)), List.of(BAT), Pattern.compile("REEL"), 500);
        assertEquals(LassoRun.Outcome.GONE, run.outcome);
    }

    @Test void aMobThatVanishesWithoutAReelEscaped() {
        hold();
        scan(10, 500);
        assertEquals(LassoRun.Outcome.ESCAPED, run.outcome);
        assertNull(run.how);
    }

    @Test void aReadyReelNobodyPressedRunsOut() {
        hold();
        scan(10, 700, BAT);
        run.tick(6700, false);
        assertEquals(LassoRun.State.READY, run.state);
        run.tick(6701, false);
        assertEquals(LassoRun.Outcome.ESCAPED, run.outcome);
    }

    @Test void aBarOnSomebodyElsesLeashIsGivenBack() {
        hold();
        run.disown();
        assertEquals(LassoRun.State.CAST, run.state);
        assertTrue(run.bar().isEmpty());
        assertNull(run.secondsLeft(200));
        var mine = new LassoBar(9, 18, 20);
        run.own(mine, new LassoBar(9, 15, 20), 300, 800);
        assertEquals(Optional.of(9), run.bar());
        run.disown();
        assertEquals(Optional.of(9), run.bar(), "proven by the own leash");
        run.own(new LassoBar(11, 18, 20), new LassoBar(11, 18, 20), 900, 900);
        assertEquals(Optional.of(9), run.bar(), "the first proof stays");
        run.bar(new LassoBar(12, 18, 20), 1000, true);
        assertEquals(false, run.ambiguous);
    }

    @Test void damagedNotesStartOver() {
        for (String summary : List.of("|3", "a|b", "0.2")) {
            assertTrue(new LassoRun.Average(summary, "", .9).empty(), summary);
        }
        assertTrue(new LassoRun.Average("0.2|3", "0.1,x", .9).empty());
        assertEquals(.2, new LassoRun.Average("0.2|3", "", .9).mean(), .000001);
    }
}
