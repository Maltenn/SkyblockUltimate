package io.github.maltenn.skyblockultimate.features.foraging;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.*;
import org.junit.jupiter.api.Test;

class AxeCutTest {
    @Test void measuredAndFallback() {
        var sweep = Optional.of(100.0);
        var cut = AxeCut.estimate("fig", Optional.of(12.1), sweep, .5);
        assertEquals(6.05, cut.predicted());
        assertEquals(6, cut.sure());
        assertEquals(1, cut.maybe());
        assertEquals(0, AxeCut.estimate("fig", Optional.of(12.09), sweep, .5).maybe());
        assertEquals("About 35 logs", AxeCut.estimate("park", Optional.empty(), sweep, 1).label());
        assertEquals("About 17.5 logs", AxeCut.estimate("park", Optional.empty(), sweep, .5).label());
        assertEquals("Logs unknown", AxeCut.estimate("palm", Optional.empty(), sweep, .5).label());
        assertEquals("About 2.5 logs", AxeCut.estimate("helix", Optional.empty(), Optional.of(230.0), .5).label());
        assertEquals(1, AxeCut.estimate("helix", Optional.empty(), sweep, .5).sure());
        assertEquals(18, AxeCut.estimate("park", Optional.empty(), sweep, .5).sure());
        assertEquals(new AxeCut(null, 1, 0), AxeCut.estimate("fig", Optional.empty(), Optional.empty(), .5));
    }
}
