package io.github.maltenn.skyblockultimate.platform.world;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.gizmos.CuboidGizmo;
import net.minecraft.gizmos.Gizmo;
import net.minecraft.gizmos.GizmoPrimitives;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.TextGizmo;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class BoxGizmoTest {
    /** When this fails after a game update, the game draws its boxes differently now. */
    @Test
    void drawsWhatTheGameDraws() {
        var box = new AABB(-3.5, 60, 7, -2, 61.25, 9);
        for (var style : List.of(GizmoStyle.stroke(0xFF102030, 2.5f), GizmoStyle.fill(0x40AABBCC),
                GizmoStyle.strokeAndFill(0x80FF0000, 1.5f, 0x3300FF00), GizmoStyle.strokeAndFill(0, 2, 0))) {
            for (float alpha : new float[] {1, .4f, 0}) {
                assertEquals(parts(new CuboidGizmo(box, style, false), alpha), parts(new BoxGizmo(box, style), alpha));
            }
        }
    }

    private static List<String> parts(Gizmo gizmo, float alpha) {
        var parts = new ArrayList<String>();
        gizmo.emit(new GizmoPrimitives() {
            @Override
            public void addPoint(Vec3 pos, int color, float size) {
                parts.add("point " + pos + color + " " + size);
            }

            @Override
            public void addLine(Vec3 start, Vec3 end, int color, float width) {
                parts.add("line " + start + end + color + " " + width);
            }

            @Override
            public void addTriangleFan(Vec3[] points, int color) {
                parts.add("fan " + Arrays.toString(points) + color);
            }

            @Override
            public void addQuad(Vec3 a, Vec3 b, Vec3 c, Vec3 d, int color) {
                parts.add("quad " + a + b + c + d + color);
            }

            @Override
            public void addText(Vec3 pos, String text, TextGizmo.Style style) {
                parts.add("text " + pos + text + style);
            }
        }, alpha);
        return parts;
    }
}
