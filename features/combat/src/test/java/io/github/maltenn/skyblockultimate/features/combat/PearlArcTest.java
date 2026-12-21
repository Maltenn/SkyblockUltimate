package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import org.junit.jupiter.api.Test;

class PearlArcTest {
    private final Vec3 eye = new Vec3(0, 1.62, 0);

    @Test
    void crossingsAndLandings() {
        for (int y : new int[]{-2, 0, 2}) {
            for (int z : new int[]{20, 50, 80}) {
                var goal = new Vec3(0, y, z);
                var high = PearlArc.solve(eye, goal, PearlArc.Arc.HIGH);
                var low = PearlArc.solve(eye, goal, PearlArc.Arc.LOW);
                if (z == 80) {
                    // Drag limits level throws to about 53 blocks.
                    assertTrue(high.isEmpty() && low.isEmpty());
                    continue;
                }
                var h = high.orElseThrow();
                var l = low.orElseThrow();
                assertTrue(h.pitch() < l.pitch() && h.ticks() > l.ticks());
                for (var arc : new PearlArc.Throw[]{h, l}) {
                    assertTrue(Math.abs(arc.pitch()) <= 90);
                    var hit = PearlArc.land(eye, arc.direction(), y).orElseThrow();
                    assertTrue(hit.point().distanceTo(goal) < .3);
                    assertEquals(arc.ticks(), hit.ticks(), .01);
                    double height = 1.52, range = 0;
                    double vy = 1.5 * arc.direction().y(), vz = 1.5 * arc.direction().z();
                    for (int i = 0; i < Math.ceil(arc.ticks()); i++) {
                        double step = Math.min(1, arc.ticks() - i);
                        height += vy * step;
                        range += vz * step;
                        vy = vy * .99 - .03;
                        vz *= .99;
                    }
                    assertEquals(z, range, .01);
                    assertEquals(y, height, .02);
                }
            }
        }
    }

    @Test
    void compassAndLimits() {
        for (int yaw : new int[]{-180, -90, 0, 90}) {
            double radians = Math.toRadians(yaw);
            var goal = new Vec3(Math.round(-20 * Math.sin(radians)), 0, Math.round(20 * Math.cos(radians)));
            assertEquals(yaw, PearlArc.solve(eye, goal, PearlArc.Arc.HIGH).orElseThrow().yaw(), .001);
        }
        for (int dy : new int[]{-10, 10}) assertTrue(PearlArc.solve(eye, eye.add(0, dy, 0), PearlArc.Arc.LOW).isEmpty());
        assertTrue(PearlArc.land(eye, new Vec3(0, 0, 1), 3).isEmpty());
    }
}
