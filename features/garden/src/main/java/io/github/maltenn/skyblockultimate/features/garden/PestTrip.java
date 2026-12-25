package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.Optional;

/**
 * Whether the player left the farm for pests and has not come back. The farm is the plot whose crops they broke last.
 * Kept for one visit only: after a warp to another island nobody waits to be brought back.
 */
final class PestTrip {
    /** A few crops on the way do not make another plot the farm. */
    static final int NEW_FARM = 10;
    /** Farther between two looks than anybody runs or flies: a warp. */
    static final double WARPED = 40;

    private Optional<PlotGrid.Cell> farm = Optional.empty();
    private Optional<PlotGrid.Cell> other = Optional.empty();
    private int broken;
    private boolean called;
    private boolean away;
    private Vec3 last;

    void forget() {
        farm = Optional.empty();
        other = Optional.empty();
        broken = 0;
        called = false;
        away = false;
        last = null;
    }

    void crop(Vec3 at) {
        var cell = PlotGrid.locate(at.x(), at.z());
        if (cell.isEmpty()) return;
        if (farm.isPresent() && !farm.equals(cell)) {
            broken = other.equals(cell) ? broken + 1 : 1;
            other = cell;
            if (broken < NEW_FARM) return;
        }
        farm = cell;
        other = Optional.empty();
        broken = 0;
        called = false;
        away = false;
    }

    /** There are pests to go to. */
    void call() {
        if (farm.isPresent()) called = true;
    }

    /**
     * @param offered whether the way back was on offer: a warp then was the way back, wherever the spawn is
     * @param barnPests whether there are pests in the barn, which makes it a place to go to
     */
    void at(Vec3 feet, boolean offered, boolean barnPests) {
        boolean warped = last != null && last.distanceTo(feet) > WARPED;
        last = feet;
        if (!called) return;
        // The Garden spawn is in the barn until the player sets another. The tab list may tell only later that the
        // last pest is gone, and somebody who warped there meanwhile is back already.
        boolean home = !barnPests && PlotGrid.middle(feet.x(), feet.z());
        if (away && (warped && (offered || home) || farm.equals(PlotGrid.locate(feet.x(), feet.z())))) {
            called = false;
            away = false;
        } else if (!home && !farm.equals(PlotGrid.locate(feet.x(), feet.z()))) {
            away = true;
        }
    }

    /** The pests are gone while the player never left. */
    void done() {
        if (!away) called = false;
    }

    boolean away() {
        return away;
    }
}
