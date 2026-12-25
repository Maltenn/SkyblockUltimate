package io.github.maltenn.skyblockultimate.core.world;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.Set;
import org.junit.jupiter.api.Test;

class ReelMatchTest {
    private static final Vec3 ME = new Vec3(0, 65, 0);
    private static final Vec3 HOOK = new Vec3(10, 63, 0);
    private static final Vec3 HOME = new Vec3(-.5, .3, 0);
    private final ReelMatch match = new ReelMatch();

    private Set<Integer> out(int ticks) {
        Set<Integer> result = Set.of();
        for (int i = 0; i < ticks; i++) result = match.tick(7, HOOK, ME);
        return Set.copyOf(result);
    }

    private Set<Integer> in(int ticks) {
        Set<Integer> result = Set.of();
        for (int i = 0; i < ticks; i++) result = match.tick(-1, null, ME);
        return Set.copyOf(result);
    }

    @Test
    void takesTheCatchWhicheverArrivesFirst() {
        out(3);
        match.appeared(1, HOOK, HOME);
        assertEquals(Set.of(), out(1));
        assertEquals(Set.of(1), in(1));
        match.appeared(2, new Vec3(11, 63, 1), HOME);
        assertEquals(Set.of(1, 2), in(1));
    }

    @Test
    void leavesWhatIsNotYours() {
        out(1);
        match.appeared(1, HOOK, HOME);
        out(ReelMatch.BEFORE);
        in(1);
        match.appeared(2, new Vec3(14, 63, 0), HOME);
        match.appeared(3, HOOK, new Vec3(.5, .3, 0));
        assertEquals(Set.of(), in(1));
        in(ReelMatch.AFTER);
        match.appeared(4, HOOK, HOME);
        assertEquals(Set.of(), in(2));
    }

    @Test
    void anItemWithoutMotionCounts() {
        out(1);
        in(1);
        match.appeared(1, HOOK, new Vec3(0, 0, 0));
        assertEquals(Set.of(1), in(1));
    }

    @Test
    void endsWithTheItemTheTimeAndTheWorld() {
        out(1);
        match.appeared(1, HOOK, HOME);
        match.appeared(2, HOOK, HOME);
        assertEquals(Set.of(1, 2), in(1));
        match.gone(1);
        assertEquals(Set.of(2), in(1));
        assertEquals(Set.of(), in(ReelMatch.SHOWN));
        out(1);
        match.clear();
        match.appeared(3, HOOK, HOME);
        assertEquals(Set.of(), in(1));
    }
}
