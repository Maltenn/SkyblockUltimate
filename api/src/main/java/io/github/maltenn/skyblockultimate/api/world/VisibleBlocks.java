package io.github.maltenn.skyblockultimate.api.world;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import java.util.List;
import java.util.Set;
import java.util.Optional;
import java.util.OptionalInt;

/** Blocks the player can see right now. Client thread only. */
@Experimental
public interface VisibleBlocks {
    /** First Etherwarp target from the player's eyes, up to 61 blocks. Empty without a live view. */
    @Experimental
    default Optional<EtherwarpHit> etherwarp(int range) { return Optional.empty(); }

    /**
     * The corner of the block the player would stand on after a short teleport of {@code range} blocks (clamped to
     * 1..24) the way they look now. Empty when it would end in the air, when nothing would happen, or when unknown.
     */
    @Experimental
    default Optional<Vec3> landing(int range) { return Optional.empty(); }

    /**
     * Parts of this block's faces the crosshair can reach past a dying mob.
     * Empty if no dying mob covers an otherwise visible part, the block is unloaded
     * or outside block reach, or there is no player or service.
     */
    @Experimental
    default Optional<ClickFaces> clickFaces(Vec3 corner) { return Optional.empty(); }

    /** Matching blocks within 1..8 blocks (clamped) of the eyes with a clear ray to an open
     * face, nearest first, at most 200. Counts include unseen neighbours of any requested id.
     * Empty without a player or when unavailable. */
    default List<VisibleBlock> near(Set<String> blockIds, int radius) { return List.of(); }

    /**
     * How many of these blocks around a place have a clear line from the eyes to an open side, counted up to
     * {@code enough} (clamped to 1..64). Middle to middle within {@code radius} blocks (clamped to 1..12). Empty when it
     * cannot be told: without a player or service, where the server does not show the place, or when the look was cut
     * short before enough were found. It never says that something is hidden.
     */
    @Experimental
    default OptionalInt inSight(Set<String> blockIds, Vec3 middle, int radius, int enough) { return OptionalInt.empty(); }

    /** First collision along the look from the eyes raised by 0..1 blocks, reach clamped
     * to 1..24. Ignores fluids. Empty on a miss or without a player or service. */
    default Optional<TargetBlock> aimed(double raise, int reach) { return Optional.empty(); }

    /** Integer corner minus low through corner plus high on each axis (both clamped to
     * 0..4). Only blocks with a clear line from the eyes to an open face are reported,
     * nearest first, with no counts or other information about unseen blocks. The scan
     * stops after 400 rays and may omit farther blocks. Empty for unloaded chunks or without a player or service. */
    default Optional<BlockCube> cube(Vec3 corner, int low, int high) { return Optional.empty(); }

    /**
     * Air cells in front of the vanilla crosshair face and connected faces in its plane.
     * Follows four perpendicular sides, requiring the exact same state and air in front.
     * Only walks faces with a clear line from the eyes to their centre, so nothing unseen
     * is reported, even as a count. Clamps max to 1..256. Empty on a miss, an occupied
     * front cell, an unloaded chunk, or without a player or service.
     */
    @Experimental
    default Optional<FacePlane> facePlane(int max) { return Optional.empty(); }

    /**
     * The aimed block and the ones of the same id connected to it by their sides, at most max (clamped to 1..256). Cells are
     * the blocks themselves, the aimed one first. Only blocks with a clear line from the eyes to one of their sides
     * are reported and lead on. Partial means max was reached, covered that the search was cut short. It never
     * says that something is hidden. Empty on a miss or without a player or service.
     */
    @Experimental
    default Optional<FacePlane> cluster(int max) { return Optional.empty(); }

    /**
     * The level line the Builder's Ruler works on. Standing: free cells from the one in front of the
     * aimed face, the way the player looks. Sneaking: blocks with the aimed block's id, away from the
     * aimed side, or the way the player looks for a top or bottom. Ends at the first cell without a clear
     * line from the eyes, whatever it holds. Clamps max to 1..96. Empty on a miss or with no cell to show.
     */
    @Experimental
    default Optional<BlockLine> line(int max) { return Optional.empty(); }

    /**
     * Looks through the loaded chunks within {@code range} blocks (clamped to 16..160) for these ids, a
     * little every tick, and keeps the ones the player has had a clear line to. A block out of sight is
     * never reported, and one already seen keeps its last seen state until it is in sight again.
     * At most 256 blocks. Close it to stop.
     */
    @Experimental
    default Survey survey(Set<String> blockIds, int range) { return Survey.NONE; }

    /** A running search for far blocks. */
    @Experimental
    interface Survey extends Subscription {
        Survey NONE = new Survey() {
            @Override public List<SightedBlock> sighted() { return List.of(); }
            @Override public void close() {}
        };

        /** The same list instance until something changes. */
        List<SightedBlock> sighted();

        /** Ticks since this block was last in sight, so since when its state is known. Empty when it is not sighted. */
        default OptionalInt age(Vec3 corner) { return OptionalInt.empty(); }
    }

    /** First collision along at most 128 connected points, for example a throw's path. Ignores
     * fluids. Empty when nothing is in the way or without a player or service. */
    @Experimental
    default Optional<PathHit> pathHit(List<Vec3> points) { return Optional.empty(); }

    /**
     * Whether no block stands between a player whose feet are at {@code feet} and this point. False when it
     * cannot be told. A place that comes from a mob or an NPC is only kept once this holds.
     */
    @Experimental
    default boolean clearTo(Vec3 feet, Vec3 point) {
        return available() && shown(point) && pathHit(List.of(feet.add(0, 1.62, 0), point)).isEmpty();
    }

    /**
     * Whether a player-sized figure standing here would be on the screen or behind the player's back with nothing solid in
     * between. Ice and glass do not hide it, nor do the blocks it stands in. The same test as {@link WornItem#inSight}, so an
     * armor stand that is not there although this holds is really not there. False when it cannot be told.
     */
    @Experimental
    default boolean figureInSight(Vec3 feet) { return false; }

    /**
     * Whether the server shows the ground at this point right now. Where it does not, a clear line proves nothing: a
     * part of the world that is not there yet looks like air.
     */
    @Experimental
    default boolean shown(Vec3 point) { return true; }

    default boolean available() { return false; }
}
