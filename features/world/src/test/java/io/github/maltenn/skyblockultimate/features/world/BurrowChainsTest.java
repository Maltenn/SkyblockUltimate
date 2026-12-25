package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.features.world.BurrowTracker.Burrow;
import io.github.maltenn.skyblockultimate.features.world.SpadeCurve.Fit;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class BurrowChainsTest {
    private final BurrowChains book = new BurrowChains();
    private final Fit a = new Fit(0, 70, 0), b = new Fit(100, 70, 0);
    private final Vec3 origin = new Vec3(0, 70, 0);
    private final List<String> failures = new ArrayList<>();

    BurrowChainsTest() {
        book.onFailure((chain, reason) -> failures.add(chain.id() + " " + reason));
    }

    private BurrowChains.Step step(int x) {
        return book.stepAt(origin.add(x, 0, 0), BurrowKind.TREASURE);
    }

    private static BurrowTracker.Burrow found(int x, BurrowKind kind) {
        return new BurrowTracker.Burrow("b" + x, x, 70, 0, kind, new Vec3(x + .5, 71, .5), 0, 0);
    }

    @Test void onlyTheClosestBurrowIsTheChainEnd() {
        book.dug(3, 4, new Vec3(50, 70, 0), 0);
        book.linkArrow(List.of(a), 50);
        var end = found(1, BurrowKind.TREASURE);
        var other = found(7, BurrowKind.MOB);
        var all = List.of(other, found(0, BurrowKind.START), end);
        assertTrue(book.stepAt(end, all).end());
        assertNull(book.stepAt(other, all));
        assertTrue(book.stepAt(other, List.of(other)).end());
    }

    /** SBO 96c1a1be: the arrow still points beside it, so this burrow is not the end. */
    @Test void aCloserArrowGuessKeepsTheChainEnd() {
        book.dug(3, 4, new Vec3(50, 70, 0), 0);
        book.linkArrow(List.of(a), 50);
        var guess = found(0, BurrowKind.GUESS);
        var near = found(6, BurrowKind.MOB);
        var on = found(0, BurrowKind.TREASURE);
        assertNull(book.stepAt(near, List.of(guess, near)));
        assertTrue(book.stepAt(guess, List.of(guess, near)).end());
        assertTrue(book.stepAt(near, List.of(near)).end());
        assertTrue(book.stepAt(on, List.of(guess, on)).end());
    }

    @Test void aCastsGuessTakesNoStepAway() {
        book.dug(3, 4, new Vec3(50, 70, 0), 0);
        book.linkSpade(a, 50);
        var near = found(6, BurrowKind.MOB);
        assertTrue(book.stepAt(near, List.of(found(0, BurrowKind.GUESS), near)).end());
    }

    @Test void aBurrowOfAnotherStepTakesNoStepAway() {
        book.dug(3, 4, new Vec3(50, 70, 0), 0);
        book.linkArrow(List.of(new SpadeCurve.Fit(0, 70, 0)), 50);
        book.dug(1, 4, new Vec3(90, 70, 0), 100);
        book.linkArrow(List.of(new SpadeCurve.Fit(8, 70, 0)), 150);
        var mine = found(-6, BurrowKind.TREASURE);
        var other = found(5, BurrowKind.MOB);
        var all = List.of(mine, other);
        assertEquals(2, book.stepAt(other, all).step());
        assertTrue(book.stepAt(mine, all).end(), "the closer one belongs to the other chain");
    }

    @Test void candidatesAdvanceAndFinish() {
        var start = book.dug(1, 4, origin, 0);
        assertTrue(start.started());
        assertEquals(1, start.active());
        book.linkArrow(List.of(a, b), 50);
        assertEquals(2, step(110).step());
        assertEquals(4, step(10).length());
        assertNull(step(11));
        assertNull(book.stepAt(origin, BurrowKind.START));
        var second = book.dug(2, 4, b.top(), 100);
        assertEquals(start.chain(), second.chain());
        assertFalse(second.started());
        assertNull(step(0));
        assertNull(step(100));
        book.dug(3, 4, origin, 200);
        book.linkSpade(a, 300);
        assertTrue(step(0).end());
        var done = book.dug(4, 4, origin, 120_000);
        assertTrue(done.finished());
        assertEquals(2, done.minutes());
        assertEquals(0, done.active());
        book.linkSpade(b, 121_000);
        assertNull(step(100));
    }

    @Test void nearestEvenOutsideToleranceRefreshesOnlyThatChain() {
        int first = book.dug(1, 4, origin, 0).chain();
        book.linkArrow(List.of(a), 1);
        int second = book.dug(1, 4, origin, 100).chain();
        book.linkSpade(b, 150);
        assertEquals(second, book.dug(2, 4, origin.add(130, 0, 0), 500).chain());
        book.prune(List.of(), BurrowChains.EXPIRE + 200);
        assertEquals(List.of(first + " expired"), failures);
        assertEquals(1, book.active());
    }

    @Test void capAndOldestFallback() {
        for (int i = 0; i < 8; i++) book.dug(1, 4, origin, i);
        assertEquals(7, book.active());
        assertEquals(2, book.dug(2, 4, origin, 10).chain());
        assertTrue(failures.isEmpty());
    }

    @Test void missingPredictionsAndMixedLengths() {
        var mid = book.dug(2, 8, origin, 0);
        book.dug(2, 4, origin, 1);
        assertEquals(mid.chain(), book.dug(3, 8, origin, 2).chain());
        assertTrue(book.dug(3, 8, origin, 3).started());
    }

    @Test void predictionsReplaceAndDeduplicate() {
        book.linkSpade(a, 0);
        assertNull(step(0));
        book.dug(1, 4, origin, 1);
        book.linkSpade(a, 2);
        book.linkSpade(b, 3);
        assertNull(step(0));
        assertNotNull(step(100));
        book.linkArrow(List.of(new Fit(90, 70, 0)), 4);
        assertNull(step(101));
        book.linkSpade(b, 5);
        assertNull(step(101));
        book.linkArrow(List.of(a), 5001);
        assertNull(step(0));
    }

    @Test void pruneRequiresANonStartAndFreshDig() {
        book.dug(1, 4, origin, 0);
        book.linkSpade(a, 1);
        book.prune(List.of(new Burrow("start", 0, 70, 0, BurrowKind.START, a.top(), 0, 0)), 2);
        assertNull(step(0));
        book.linkSpade(a, 3);
        var shown = List.of(new SpadeGuess(a, 0, 2, 3).stop);
        book.prune(shown, 4);
        assertNotNull(step(0));
        book.prune(shown, BurrowChains.EXPIRE + 4);
        assertNull(step(0));
        assertEquals(0, book.active());
    }

    @Test void onlyFreshUnresolvedMobFailsItsChain() {
        book.dug(1, 4, origin, 0);
        int second = book.dug(1, 4, origin, 1).chain();
        book.linkSpade(b, 2);
        book.death(3);
        book.mob(b.top(), 4);
        book.death(5);
        assertEquals(List.of(second + " death"), failures);
        book.mob(origin, 6);
        book.dug(2, 4, origin, 7);
        book.death(8);
        book.mob(origin, 9);
        book.death(300_009);
        assertEquals(1, book.active());
        book.mob(origin, 300_010);
        book.death(300_011);
        assertEquals(0, book.active());
    }

    @Test void lobbyKeepsProgressAndPredictions() {
        book.dug(1, 8, origin, 0);
        book.linkSpade(a, 1);
        book.mob(origin, 2);
        book.forgetLobby();
        assertEquals(0, book.linkSpade(b, 3), "a cast after a lobby change points at the nearest burrow");
        assertEquals(0, book.current());
        book.death(4);
        assertEquals(2, step(0).step());
        assertNull(step(100));
        assertEquals(1, book.active());
        assertTrue(book.running(step(0).chain()));
        book.clear();
        assertEquals(0, book.active());
        assertNull(step(0));
        assertTrue(failures.isEmpty());
    }

    @Test void openChainsComeBackAfterARestart() {
        var before = new BurrowChains();
        before.dug(1, 4, new Vec3(0, 70, 0), 1000);
        before.dug(3, 8, new Vec3(50, 70, 0), 5000);
        var after = new BurrowChains();
        after.restore(before.encode() + ",x/2/3/4,9/4/1/1", 6000);
        assertEquals(2, after.active());
        // The next step of either is known again, without a guess of where it lies.
        var dig = after.dug(4, 8, new Vec3(90, 70, 0), 65_000);
        assertFalse(dig.started());
        assertEquals(1, dig.minutes());
        after.restore(before.encode(), 1000 + BurrowChains.EXPIRE);
        assertEquals(1, after.active());
        after.restore("", 0);
        assertEquals(0, after.active());
    }

    @Test void aSpadeUseAtAChainThatRanOutCountsOnce() {
        var chains = new BurrowChains();
        var place = new Fit(30, 70, 40);
        chains.dug(1, 4, new Vec3(0, 70, 0), 1000);
        chains.linkArrow(List.of(place, new Fit(31, 70, 41)), 1500);
        assertFalse(chains.ranOut(place, 60_000));
        var later = new BurrowChains();
        later.restore(chains.encode(), 1000 + BurrowChains.EXPIRE);
        assertEquals(0, later.active());
        assertFalse(later.ranOut(new Fit(32, 70, 40), 1000 + BurrowChains.EXPIRE));
        assertTrue(later.ranOut(place, 1000 + BurrowChains.EXPIRE));
        assertFalse(later.ranOut(place, 1000 + BurrowChains.EXPIRE));
        // A chain that went on leaves nothing behind.
        chains.dug(2, 4, new Vec3(30, 70, 40), 2000);
        assertFalse(chains.ranOut(place, 2000 + BurrowChains.EXPIRE));
    }
}
