package io.github.maltenn.skyblockultimate.core.doing;

import static io.github.maltenn.skyblockultimate.api.skyblock.Activity.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.skyblock.Activity;
import io.github.maltenn.skyblockultimate.api.skyblock.Doing;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.core.Kernel;
import io.github.maltenn.skyblockultimate.core.value.ValueRegistry;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class DoingStateTest {
    private final Kernel kernel = new Kernel(List.of(), (owner, during, error) -> fail(error));
    private final Values values = new ValueRegistry(kernel.clientThread());
    private long now = 1_000_000;
    private final DoingState doing = new DoingState(kernel.clientThread(), kernel.features(),
            kernel.scheduler().scopedTo(Id.of("test.doing")), () -> Instant.ofEpochMilli(now), values);
    private final Doing.Handle handle = doing.follow();

    private void seconds(int count) {
        for (int i = 0; i < count; i++) {
            now += 1000;
            for (int t = 0; t < 20; t++) kernel.tick();
        }
    }

    private void each(int seconds, Activity activity, double proof) {
        for (int i = 0; i < seconds; i++) {
            doing.did(activity, proof);
            seconds(1);
        }
    }

    private void is(Activity activity) { assertEquals(Optional.ofNullable(activity), doing.now()); }

    @Test void oneSignIsNotEnoughButAFewAre() {
        doing.did(TREES, .35);
        is(null);
        each(3, TREES, .35);
        is(TREES);
        assertEquals(Optional.of("trees"), values.get(Doing.NOW));
        assertEquals(Optional.of(false), values.get(Doing.PICKED));
    }

    @Test void signsFarApartDoNotAddUp() {
        for (int i = 0; i < 10; i++) {
            doing.did(TREES, .35);
            seconds(90);
        }
        is(null);
    }

    @Test void endsAWhileAfterTheLastSign() {
        doing.did(TREES, Doing.SURE);
        seconds(5 * 60 - 1);
        is(TREES);
        seconds(3);
        is(null);
        assertTrue(values.get(Doing.NOW).isEmpty());
    }

    @Test void aFightOnTheWayEndsNothing() {
        doing.did(COMMISSIONS, Doing.LIKELY);
        each(110, COMBAT, .35);
        is(COMMISSIONS);
        each(15, COMBAT, .35);
        is(COMBAT);
    }

    @Test void oreIsHowMostCommissionsAreDone() {
        each(10, MINING, .25);
        is(MINING);
        doing.did(COMMISSIONS, Doing.LIKELY);
        is(COMMISSIONS);
        each(5 * 60, MINING, .25);
        is(COMMISSIONS);
        each(70, MINING, .25);
        is(MINING);
    }

    @Test void theHuntForSoulsSurvivesTheMobsOnTheWay() {
        doing.did(SOULS, Doing.SURE);
        each(9 * 60, COMBAT, .35);
        is(SOULS);
        doing.did(HIVES, Doing.SURE);
        is(HIVES);
    }

    @Test void oneSoulOnTheWayIsNoHunt() {
        doing.did(SOULS, Doing.LIKELY);
        is(SOULS);
        each(125, COMBAT, .35);
        is(COMBAT);
        doing.did(SOULS, Doing.LIKELY);
        is(COMBAT);
        doing.did(SOULS, Doing.SURE);
        each(9 * 60, COMBAT, .35);
        is(SOULS);
    }

    @Test void whatThePlayerPicksWinsUntilTheyGoOverForGood() {
        doing.pick(Optional.of(HIVES));
        is(HIVES);
        assertEquals(Optional.of(true), values.get(Doing.PICKED));
        each(100, TREES, .35);
        is(HIVES);
        each(30, TREES, .35);
        is(TREES);
        assertTrue(doing.picked().isEmpty());
    }

    @Test void aPickOutlivesFightsAndWarpsAndEndsWithAuto() {
        handle.arrived("hub");
        doing.pick(Optional.of(COMMISSIONS));
        handle.arrived("dwarven_mines");
        each(200, COMBAT, .35);
        is(COMMISSIONS);
        each(200, MINING, .25);
        is(COMMISSIONS);
        doing.pick(Optional.empty());
        is(MINING);
    }

    @Test void aForgottenPickEnds() {
        doing.pick(Optional.of(HIVES));
        seconds(44 * 60);
        is(HIVES);
        seconds(2 * 60);
        is(null);
    }

    @Test void anotherIslandBeginsAnewButNotForCommissions() {
        handle.arrived("galatea");
        doing.did(TREES, Doing.SURE);
        handle.arrived("");
        handle.arrived("galatea");
        is(TREES);
        handle.arrived("hub");
        is(null);
        doing.did(COMMISSIONS, Doing.SURE);
        handle.arrived("dwarven_mines");
        is(COMMISSIONS);
    }

    @Test void whatLeadsSomewhereWaitsForTheFirstAction() {
        Id hives = Id.of("foraging.honeyhive"), plants = Id.of("foraging.critters"), own = Id.of("world.waypoints");
        assertFalse(doing.wants(hives));
        assertFalse(doing.begun(HIVES));
        assertTrue(doing.wants(plants));
        doing.did(HIVES, Doing.SURE);
        assertTrue(doing.wants(hives));
        assertTrue(doing.begun(HIVES));
        assertFalse(doing.wants(plants));
        assertTrue(doing.wants(own));
        handle.set(true, false);
        assertTrue(doing.wants(plants));
        assertTrue(doing.begun(TREES));
        handle.set(true, true);
        assertFalse(doing.wants(plants));
        handle.close();
        assertTrue(doing.wants(plants));
        is(null);
    }

    @Test void withoutDetectingOnlyThePickCounts() {
        doing.did(TREES, Doing.SURE);
        handle.set(false, true);
        is(null);
        doing.pick(Optional.of(FISHING));
        is(FISHING);
    }

    @Test void saysOnlyChanges() {
        var said = new ArrayList<Optional<Activity>>();
        var listening = doing.onChange(() -> said.add(doing.now()));
        each(20, TREES, .35);
        doing.pick(Optional.of(TREES));
        doing.pick(Optional.of(TREES));
        listening.close();
        doing.pick(Optional.empty());
        assertEquals(List.of(Optional.of(TREES), Optional.of(TREES)), said);
    }
}
