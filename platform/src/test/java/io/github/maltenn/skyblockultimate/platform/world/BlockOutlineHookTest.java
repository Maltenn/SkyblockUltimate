package io.github.maltenn.skyblockultimate.platform.world;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.render.BlockOutlines.Look;
import net.minecraft.client.renderer.gizmos.DrawableGizmoPrimitives;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import org.junit.jupiter.api.Test;

class BlockOutlineHookTest {
    private static final class Probe extends DrawableGizmoPrimitives {
        int lines, faces;
        double top = Double.NEGATIVE_INFINITY;

        @Override public void addLine(Vec3 start, Vec3 end, int color, float width) {
            assertEquals(0x80334455, color);
            assertEquals(4f, width);
            top = Math.max(top, Math.max(start.y, end.y));
            lines++;
        }

        @Override public void addQuad(Vec3 a, Vec3 b, Vec3 c, Vec3 d, int color) {
            assertEquals(0x40665544, color);
            faces++;
        }
    }

    @Test void slabEdgesUseRealHeightAndIndependentFill() {
        var mesh = new Probe();
        var slab = Shapes.box(0, 0, 0, 1, .5, 1);
        BlockOutlineHook.build(mesh, slab, new Look(0x334455, 0x665544, 50, 25, 4, false), 1, 10, 3);
        assertEquals(10.5, mesh.top);
        assertEquals(12, mesh.lines);
        assertEquals(6, mesh.faces);
    }

    @Test void fillOnlyDoesNotAddLines() {
        var mesh = new Probe();
        BlockOutlineHook.build(mesh, Shapes.block(), new Look(0, 0x665544, 0, 25, 2, true), 0, 0, 0);
        assertEquals(0, mesh.lines);
        assertEquals(6, mesh.faces);
    }
}
