package io.github.maltenn.skyblockultimate.platform.world;

import net.minecraft.gizmos.Gizmo;
import net.minecraft.gizmos.GizmoPrimitives;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The game's box with the same faces and edges in the same order. The game makes 48 points for a filled box; here all
 * faces and edges share its eight corners. {@code BoxGizmoTest} holds the two against each other.
 */
record BoxGizmo(AABB box, GizmoStyle style) implements Gizmo {
    @Override
    public void emit(GizmoPrimitives out, float alpha) {
        boolean filled = style.hasFill(), stroked = style.hasStroke();
        if (!filled && !stroked) return;
        // Named by which end they are at: x, y, z.
        Vec3 a000 = new Vec3(box.minX, box.minY, box.minZ), a001 = new Vec3(box.minX, box.minY, box.maxZ);
        Vec3 a010 = new Vec3(box.minX, box.maxY, box.minZ), a011 = new Vec3(box.minX, box.maxY, box.maxZ);
        Vec3 a100 = new Vec3(box.maxX, box.minY, box.minZ), a101 = new Vec3(box.maxX, box.minY, box.maxZ);
        Vec3 a110 = new Vec3(box.maxX, box.maxY, box.minZ), a111 = new Vec3(box.maxX, box.maxY, box.maxZ);
        if (filled) {
            int color = style.multipliedFill(alpha);
            out.addQuad(a100, a110, a111, a101, color);
            out.addQuad(a000, a001, a011, a010, color);
            out.addQuad(a000, a010, a110, a100, color);
            out.addQuad(a001, a101, a111, a011, color);
            out.addQuad(a010, a011, a111, a110, color);
            out.addQuad(a000, a100, a101, a001, color);
        }
        if (stroked) {
            int color = style.multipliedStroke(alpha);
            float width = style.strokeWidth();
            out.addLine(a000, a100, color, width);
            out.addLine(a000, a010, color, width);
            out.addLine(a000, a001, color, width);
            out.addLine(a100, a110, color, width);
            out.addLine(a110, a010, color, width);
            out.addLine(a010, a011, color, width);
            out.addLine(a011, a001, color, width);
            out.addLine(a001, a101, color, width);
            out.addLine(a101, a100, color, width);
            out.addLine(a011, a111, color, width);
            out.addLine(a101, a111, color, width);
            out.addLine(a110, a111, color, width);
        }
    }
}
