package io.github.maltenn.skyblockultimate.bench;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Half an hour of play with every feature on: nothing may fail, and the second half may not keep more memory than the first. */
@Order(1) // before anything else in this JVM has loaded what the mod keeps
class LongSessionTest {
    private static final int QUARTER_OF_AN_HOUR = 18_000;
    /** A list that gains one text of 100 characters each second keeps about 0.2 MB in that time. */
    private static final double MAY_GROW_MB = 2;
    /**
     * Every feature with its recipes and the ways of one island: 23 MB on 2026-12-25, 30 MB on 2027-01-02, the same within 1 MB with any
     * number of cores, heap size and collector that keeps short references. A feature adds about 0.03 MB.
     */
    private static final double MAY_KEEP_MB = 32;

    @TempDir
    Path folder;

    @Test
    void memoryStaysFlatAndNothingFails() {
        double alone = LongSession.used();
        var session = new LongSession(folder, Bench.modules().toArray(ModuleDescriptor[]::new));
        session.play(QUARTER_OF_AN_HOUR);
        double first = session.kept();
        session.play(QUARTER_OF_AN_HOUR);
        double second = session.kept();
        assertEquals(List.of(), session.game().errors().stream().distinct().toList());
        assertTrue(second - first < MAY_GROW_MB, "kept " + first + " MB, then " + second + " MB: something grows; see"
                + " which class with ./gradlew :bench:longSession (docs/testing.md)");
        assertTrue(second - alone < MAY_KEEP_MB, "the mod keeps " + (second - alone) + " MB (docs/own-cost.md)");
        System.out.println("kept " + first + " MB, then " + second + " MB, " + alone + " MB of it before the game");
    }
}
