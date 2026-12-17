package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.*;

/** Retain all feasible extents until the returning grid pins down the origin. */
final class SimonBoard {
    private final Set<Vec3> cells = new HashSet<>();
    private final Set<Vec3> pending = new HashSet<>();
    private Vec3 normal;
    private int stray;

    void reset() {
        cells.clear();
        pending.clear();
        normal = null;
        stray = 0;
    }

    int stray() { return stray; }
    boolean known() { return !cells.isEmpty(); }
    Vec3 normal() { return normal; }

    private boolean fits(Vec3 point) {
        boolean sameX = normal == null || normal.x() != 0;
        boolean sameZ = normal == null || normal.z() != 0;
        for (var cell : cells) {
            if (!near(cell, point, 3)) return false;
            sameX &= point.x() == cell.x();
            sameZ &= point.z() == cell.z();
        }
        return sameX || sameZ;
    }

    private static boolean near(Vec3 a, Vec3 b, int limit) {
        return Math.abs(a.x() - b.x()) <= limit && Math.abs(a.y() - b.y()) <= limit
                && Math.abs(a.z() - b.z()) <= limit;
    }

    boolean flash(Vec3 cell) {
        if (!fits(cell)) {
            stray++;
            return false;
        }
        cells.add(cell);
        return true;
    }

    boolean button(Vec3 pos) {
        if (!known()) return false;
        if (normal == null) {
            inferFromSpan(pos);
            // A sparse showing may still fit either axis. Wait for a button directly over a flash.
            for (var cell : cells) {
                if (normal != null) break;
                double dx = pos.x() - cell.x(), dz = pos.z() - cell.z();
                if (Math.abs(dx) + Math.abs(dz) != 1 || cell.y() != pos.y()) continue;
                if (cells.stream().allMatch(c -> dx != 0 ? c.x() == cell.x() : c.z() == cell.z())) {
                    normal = new Vec3(dx, 0, dz);
                    break;
                }
            }
            if (normal == null) {
                if (cells.stream().anyMatch(c -> near(c, pos, 3))) pending.add(pos);
                return false;
            }
            for (var other : pending) cellOf(other).ifPresent(cells::add);
            pending.clear();
        }
        var cell = cellOf(pos);
        cell.ifPresent(cells::add);
        return cell.isPresent();
    }

    private void inferFromSpan(Vec3 pos) {
        var first = cells.iterator().next();
        boolean xPlane = cells.stream().anyMatch(c -> c.z() != first.z());
        boolean zPlane = cells.stream().anyMatch(c -> c.x() != first.x());
        if (!xPlane && !zPlane) return;
        double dx = xPlane ? pos.x() - first.x() : 0;
        double dz = zPlane ? pos.z() - first.z() : 0;
        if (Math.abs(dx) + Math.abs(dz) == 1 && fits(pos.add(-dx, 0, -dz))) {
            normal = new Vec3(dx, 0, dz);
        }
    }

    Vec3 buttonOf(Vec3 cell) {
        return normal == null ? cell : cell.add(normal.x(), 0, normal.z());
    }

    Optional<Vec3> cellOf(Vec3 button) {
        if (normal == null) return Optional.empty();
        var cell = button.add(-normal.x(), 0, -normal.z());
        return fits(cell) ? Optional.of(cell) : Optional.empty();
    }

    boolean start(Vec3 pos) {
        return cellOf(pos).isEmpty() && cells.stream().anyMatch(c -> near(c, pos, 2));
    }

    private double column(Vec3 c) {
        return c.x() * normal.z() - c.z() * normal.x();
    }

    String name(Vec3 cell) {
        if (normal == null || !fits(cell)) return "";
        double left = cells.stream().mapToDouble(this::column).min().orElseThrow();
        double top = cells.stream().mapToDouble(Vec3::y).max().orElseThrow();
        return "" + (char) ('A' + column(cell) - Math.min(left, column(cell)))
                + (1 + (int) Math.max(0, top - cell.y()));
    }
}
