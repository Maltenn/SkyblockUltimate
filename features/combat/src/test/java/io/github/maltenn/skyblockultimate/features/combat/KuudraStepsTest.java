package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class KuudraStepsTest {
    @Test
    void routesAndOrdering() {
        for (int tier = 1; tier <= 5; tier++) {
            var run = new KuudraSteps();
            run.tier(tier);
            run.phase("done");
            assertEquals("", run.step(), "an end alone is no run");
            run.elle(KuudraPrePatterns.START.examples().getFirst());
            assertEquals(tier == 5 ? List.of("supplies", "build", "eaten", "pods", "dps", "lair")
                    : List.of("supplies", "build", tier < 3 ? "fuel" : "stun"), run.remaining());
            run.phase("build");
            run.phase("supplies");
            run.eaten("TooSoon");
            run.pod();
            assertEquals("build", run.step());
            run.phase("fuel");
            assertEquals(tier == 5 ? "eaten" : tier < 3 ? "fuel" : "stun", run.step());
            run.eaten("Alex");
            run.eaten("Other");
            if (tier >= 3) {
                assertEquals("Alex", run.inside());
                assertEquals("pods", run.step());
            }
            run.pod();
            run.phase("fuel");
            run.eaten("Late");
            assertEquals(tier < 3 ? "fuel" : "dps", run.step());
            run.elle(KuudraPatterns.CLEARED.examples().getFirst());
            assertEquals(tier == 5 ? "lair" : "done", run.step());
            run.phase("done");
            run.phase("boss");
            assertEquals("done", run.step());
            assertTrue(run.remaining().isEmpty());
        }
    }

    @Test
    void whoeverComesLateStartsAtTheNextStep() {
        for (String phase : List.of("supplies", "build")) {
            var run = new KuudraSteps();
            run.tier(5);
            run.phase(phase);
            assertEquals(phase, run.step());
        }
        var run = new KuudraSteps();
        run.tier(5);
        run.elle(KuudraPatterns.LAIR.examples().getFirst());
        assertEquals("lair", run.step());
    }

    @Test
    void lateTierRefinesReady() {
        var run = new KuudraSteps();
        run.elle(KuudraPrePatterns.START.examples().getFirst());
        run.phase("fuel");
        assertEquals("dps", run.step());
        run.tier(5);
        assertEquals("eaten", run.step());
        run = new KuudraSteps();
        run.elle(KuudraPrePatterns.START.examples().getFirst());
        run.phase("fuel");
        run.tier(2);
        assertEquals("fuel", run.step());
    }
}
