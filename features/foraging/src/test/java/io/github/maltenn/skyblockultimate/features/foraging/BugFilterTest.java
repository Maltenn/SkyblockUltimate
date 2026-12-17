package io.github.maltenn.skyblockultimate.features.foraging;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.*;
import org.junit.jupiter.api.Test;

class BugFilterTest {
    @Test void excludeOnlyExplainedParticles() {
        var p = new Vec3(0, 64, 0);
        assertTrue(BugFilter.blocked(p, List.of(Box.around(p.add(1, 0, 0), 1, 1)),
                List.of(), List.of(), Optional.empty()));
        assertTrue(BugFilter.blocked(p, List.of(), List.of(p.add(.7, 3, 0)), List.of(), Optional.empty()));
        assertTrue(BugFilter.blocked(p, List.of(), List.of(), List.of(p.add(0, 1.4, 0)), Optional.empty()));
        assertTrue(BugFilter.blocked(p, List.of(), List.of(), List.of(), Optional.of(p.add(2, 0, 0))));
        assertFalse(BugFilter.blocked(p, List.of(Box.block(2, 64, 0)), List.of(p.add(.9, 1, 0)),
                List.of(p.add(0, 0, 2)), Optional.of(p.add(3, 0, 0))));
    }
}
