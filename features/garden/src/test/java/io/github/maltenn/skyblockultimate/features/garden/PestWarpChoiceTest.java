package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.features.garden.PestFinder.Plot;
import io.github.maltenn.skyblockultimate.features.garden.PestWarpChoice.Spawn;
import java.util.List;
import org.junit.jupiter.api.Test;

class PestWarpChoiceTest {
    private final Plot near = new Plot("3", "", 4, 1, true, false);
    private final Plot far = new Plot("11", "S 4", 40, 3, true, false);
    private final List<Plot> route = List.of(near, far);

    @Test
    void latestAndOfflineTies() {
        var old = new Spawn("3", 1, 1, 0);
        var newest = new Spawn("S 4", 1, 2, 0);
        assertEquals(new PestWarpChoice("S 4", 3, "latest"),
                PestWarpChoice.pick(route, "", List.of(old, newest), "latest", false));
        assertEquals("3", PestWarpChoice.pick(route, "",
                List.of(newest, new Spawn("3", 1, 2, 0)), "latest", false).plot());
        assertEquals(new PestWarpChoice("3", 1, "nearest"),
                PestWarpChoice.pick(route, "", List.of(), "latest", false));
    }

    @Test
    void distanceAndCountsBreakTies() {
        assertEquals("S 4", PestWarpChoice.pick(route, "", List.of(), "most", false).plot());
        var tied = new Plot("1", "", 4, 3, false, false);
        assertEquals("1", PestWarpChoice.pick(List.of(near, tied), "", List.of(), "nearest", false).plot());
        assertEquals("1", PestWarpChoice.pick(List.of(far, tied), "", List.of(), "most", false).plot());
    }

    @Test
    void exclusionsAndNames() {
        for (String mode : List.of("nearest", "latest", "most")) {
            assertNull(PestWarpChoice.pick(List.of(near), "", List.of(), mode, true));
            assertNull(PestWarpChoice.pick(List.of(new Plot("3", "", 0, 3, true, true)), "",
                    List.of(new Spawn("3", 1, 1, 0)), mode, false));
            for (int count : List.of(1, 2)) {
                assertEquals("barn", PestWarpChoice.pick(List.of(new Plot("The Barn", "", 1, count, false, false)),
                        "", List.of(), mode, true).plot());
            }
        }
        assertEquals("barn", PestWarpChoice.normalize("Barn"));
        assertNull(PestWarpChoice.pick(List.of(new Plot("bad;", "", 1, 2, true, false)), "",
                List.of(), "most", false));
    }
}
