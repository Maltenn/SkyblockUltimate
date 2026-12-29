package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.*;
import org.junit.jupiter.api.Test;

class CorpseHuntTest {
    private static final Vec3 NEAR = new Vec3(10.5, 80, .5), FAR = new Vec3(60.5, 80, .5);
    private final CorpseHunt hunt = new CorpseHunt();
    private long now = 100_000;

    CorpseHuntTest() { hunt.layout(List.of(NEAR, FAR)); }

    /** The note a corpse this far away gives. */
    private static double pitch(double blocks) { return 2 - Math.pow((blocks + .4) / 20, 2); }

    private void walk(Vec3 at, Vec3 corpse, List<Vec3> seen) {
        now += 600;
        hunt.pass(at, now);
        if (corpse != null) hunt.hear(at, pitch(at.distanceTo(corpse)), now, seen);
    }

    private void wait(Vec3 at, int millis) {
        for (int i = 0; i < millis; i += 200) {
            now += 200;
            hunt.pass(at, now);
        }
    }

    @Test
    void everyLayoutHasSaneAndSeparatePlaces() {
        int count = 0;
        var without = new ArrayList<String>();
        for (var kind : ShaftKind.ALL) {
            var places = new CorpsePlaces("").of(kind.code());
            count += places.size();
            if (places.isEmpty()) without.add(kind.code());
            for (Vec3 a : places) {
                assertEquals(.5, a.x() - Math.floor(a.x()));
                for (Vec3 b : places) assertTrue(a == b || a.distanceTo(b) > CorpsePlaces.SAME, kind + " " + a + b);
            }
        }
        assertEquals(129, count);
        Collections.sort(without);
        assertEquals(List.of("AMBE_2", "AMET_2", "JADE_2", "SAPP_2", "TOPA_2"), without);
    }

    @Test
    void anUnknownPlaceIsLearnedOnce() {
        var places = new CorpsePlaces("");
        assertTrue(places.learn("TOPA_2", new Vec3(-120.5, 11, -160.4)));
        assertFalse(places.learn("TOPA_2", new Vec3(-119.5, 12, -160.4)));
        assertFalse(places.learn("FAIR_1", new Vec3(-138.5, 3, -170.5)), "bundled");
        assertFalse(places.learn("", NEAR));
        assertEquals("TOPA_2,-121,12,-161", places.save());
        assertEquals(List.of(new Vec3(-120.5, 11, -160.5)), new CorpsePlaces(places.save()).of("TOPA_2"));
        assertTrue(new CorpsePlaces("broken;A,b,1,2;;TOPA_2,1").of("TOPA_2").isEmpty());
    }

    @Test
    void onlyALookThatWouldShowACorpseEmptiesAPlace() {
        for (int i = 0; i < 20; i++) hunt.look(NEAR, at -> false);
        for (int i = 0; i < CorpseHunt.LOOKS - 1; i++) hunt.look(NEAR, at -> true);
        hunt.look(NEAR, at -> false);
        hunt.look(NEAR, at -> true);
        assertEquals(List.of(NEAR, FAR), hunt.open());
        for (int i = 0; i < CorpseHunt.LOOKS; i++) hunt.look(NEAR, at -> true);
        assertEquals(List.of(FAR), hunt.open(), "the far one may not be shown by the game yet");
        hunt.more();
        assertEquals(2, hunt.open().size());
        hunt.taken(NEAR.add(.4, 1, 0));
        assertEquals(List.of(FAR), hunt.open());
        hunt.more();
        assertEquals(List.of(FAR), hunt.open(), "a found one stays found");
    }

    @Test
    void pitchIsDistance() {
        assertEquals(19.6, CorpseDing.blocks(1), .01);
        assertEquals(0, CorpseDing.blocks(2), .01);
        assertEquals(12, CorpseDing.blocks(pitch(12)), .001);
    }

    @Test
    void theDingPointsAtThePlaceThatFits() {
        walk(new Vec3(0, 80, 0), NEAR, List.of());
        assertTrue(hunt.target().isEmpty(), "one note is a sphere");
        walk(new Vec3(1, 80, 0), NEAR, List.of());
        assertEquals(new CorpseHunt.Target(NEAR, true), hunt.target().orElseThrow());
        assertEquals(9.5, hunt.ding().distance(now).orElseThrow(), .1);
        wait(new Vec3(1, 80, 0), 3000);
        assertTrue(hunt.target().isEmpty());
        assertTrue(hunt.ding().distance(now).isEmpty());
    }

    @Test
    void aSeenCorpseExplainsTheDing() {
        var seen = List.of(NEAR);
        walk(new Vec3(0, 80, 0), NEAR, seen);
        walk(new Vec3(1, 80, 0), NEAR, seen);
        assertTrue(hunt.target().isEmpty());
    }

    @Test
    void twoPlacesThatFitAlikeAreNotGuessed() {
        hunt.layout(List.of(NEAR, new Vec3(10.5, 80, -.5).add(0, 4, 0), new Vec3(10.5, 76, .5)));
        walk(new Vec3(0, 80, 0), NEAR.add(0, 2, 0), List.of());
        walk(new Vec3(1, 80, 0), NEAR.add(0, 2, 0), List.of());
        assertTrue(hunt.target().isEmpty());
    }

    @Test
    void silenceEmptiesAPlaceOnlyOnceTheAccessoryWasHeard() {
        wait(NEAR.add(5, 0, 0), 10_000);
        assertEquals(2, hunt.open().size(), "no accessory, no news");
        walk(FAR.add(10, 0, 0), FAR, List.of());
        wait(FAR.add(10, 0, 0), 2000);
        assertEquals(2, hunt.open().size());
        // Coming by a teleport: what was silent elsewhere says nothing about here.
        wait(NEAR.add(5, 0, 0), 2000);
        assertEquals(2, hunt.open().size());
        wait(NEAR.add(5, 0, 0), 3000);
        assertEquals(List.of(FAR), hunt.open());
        // Wrong all the same: the notes bring it back.
        for (int i = 0; i < 6; i++) walk(new Vec3(i, 80, 0), NEAR, List.of());
        assertEquals(NEAR, hunt.target().orElseThrow().feet());
        assertEquals(2, hunt.open().size());
    }

    @Test
    void withoutAPlaceTheNotesAloneFindIt() {
        hunt.layout(List.of());
        Vec3 corpse = new Vec3(7.5, 84, 9.5);
        var path = List.of(new Vec3(0, 80, 0), new Vec3(3, 80, 0), new Vec3(6, 80, 1), new Vec3(8, 81, 3), new Vec3(8, 82, 5),
                new Vec3(5, 83, 6), new Vec3(3, 85, 8), new Vec3(5, 87, 11));
        for (int i = 0; i < 4; i++) walk(path.get(i), corpse, List.of());
        assertTrue(hunt.target().isEmpty());
        for (int i = 4; i < path.size(); i++) walk(path.get(i), corpse, List.of());
        var target = hunt.target().orElseThrow();
        assertFalse(target.known());
        assertTrue(target.feet().distanceTo(corpse) < 1.5, target.toString());
    }

    @Test
    void walkingAStraightLineLeavesARingAndNoGuess() {
        hunt.layout(List.of());
        for (int i = 0; i < 10; i++) walk(new Vec3(i, 80, 0), new Vec3(5, 80, 9), List.of());
        assertTrue(hunt.target().isEmpty());
    }

    @Test
    void lootingStartsOverForTheNextOne() {
        walk(new Vec3(8, 80, 0), NEAR, List.of());
        walk(new Vec3(9, 80, 0), NEAR, List.of());
        hunt.looted(now);
        assertTrue(hunt.target().isEmpty());
        assertEquals(0, hunt.ding().readings());
        wait(NEAR, 2800);
        assertEquals(2, hunt.open().size(), "right after a loot the silence is no news yet");
    }
}
