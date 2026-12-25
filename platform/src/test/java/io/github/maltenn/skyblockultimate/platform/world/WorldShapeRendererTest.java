package io.github.maltenn.skyblockultimate.platform.world;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.maltenn.skyblockultimate.api.world.MarkerLook;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import io.github.maltenn.skyblockultimate.core.world.MarkerLookRegistry;
import io.github.maltenn.skyblockultimate.core.world.MarkerMath;
import io.github.maltenn.skyblockultimate.core.world.WorldShapeRegistry;
import java.util.List;
import java.util.Map;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.SimpleGizmoCollector;
import org.junit.jupiter.api.Test;

class WorldShapeRendererTest {
    @Test
    void labelsKeepTheirSizeOnScreen() {
        double focal = 540 / Math.tan(Math.toRadians(35)); // 1080 pixels high, 70 degrees
        for (double depth : new double[]{0, 2, 4, 8, 64}) {
            assertEquals(2, MarkerMath.labelPixels(MarkerLook.KEEP, depth, focal, 1080));
        }
        assertEquals(1, MarkerMath.labelPixels(MarkerLook.KEEP, 500, focal, 1080));
    }

    /** "Through walls: always" is for places: the dark rim of a line to a pest stays behind walls, as the line does. */
    @Test
    void theRimOfALineToSomethingAliveStaysBehindWalls() {
        assertEquals(List.of(false), rimsOnTop(true));
        assertEquals(List.of(true), rimsOnTop(false));
    }

    @SuppressWarnings("try")
    private static List<Boolean> rimsOnTop(boolean living) {
        ClientThread thread = new ClientThread();
        thread.bindToCurrentThread();
        var shapes = new WorldShapeRegistry(thread);
        var handle = shapes.add(List.of(new Shape.Line(new Vec3(0, 0, 0), new Vec3(4, 0, 0), 0xFFFFFFFF, false)));
        handle.category(MarkerLook.HELPERS);
        if (living) handle.living();
        MarkerLook k = MarkerLook.KEEP;
        var looks = new MarkerLookRegistry(thread);
        looks.apply(Map.of(MarkerLook.HELPERS, new MarkerLook(k.opacity(), k.fadeNear(), k.fadeFar(), k.maxDistance(), k.beam(), k.beamHeight(),
                k.beamHideNear(), k.box(), k.labels(), k.distanceText(), k.labelSize(), k.labelFar(), k.labelHideNear(), "always",
                k.labelOpacity(), k.labelShadow(), k.lineWidth())));
        var drawn = new SimpleGizmoCollector();
        try (var collecting = Gizmos.withCollector(drawn)) {
            new WorldShapeRenderer(shapes, looks, () -> Themes.MODERN, () -> true).rims(shapes.tagged());
        }
        return drawn.drainGizmos().stream().map(SimpleGizmoCollector.GizmoInstance::isAlwaysOnTop).toList();
    }
}
