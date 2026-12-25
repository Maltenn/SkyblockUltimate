package io.github.maltenn.skyblockultimate.api.world;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import java.util.List;

/**
 * The player's own waypoints, per island (island ids as in {@code GameContext}, such as
 * {@code hub}), saved with the other settings. Added with {@code /sbu waypoint}; a feature draws
 * them. Obtain it with {@code context.service(Waypoints.class)}.
 *
 * <p>Inside a Glacite Mineshaft whose layout is known
 * ({@link io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues#MINESHAFT_LAYOUT}) the island stands for that
 * layout: new places are saved for it and come back with it. {@code mineshaft/TOPA_1} is one layout's own list.
 */
@Experimental
public interface Waypoints {
    /** The waypoints on an island, in the order they were added. */
    List<Waypoint> on(String island);

    /** Persistent markers for the standard renderer. Temporary markers supply their own shapes. */
    List<Waypoint> savedOn(String island);

    /** Include a feature-owned, unsaved marker in on(island) until closed. */
    Subscription temporary(String island, Waypoint waypoint);

    /** Adds a waypoint, or replaces the one with the same name (case ignored) on that island. */
    void put(String island, Waypoint waypoint);

    /** Append all new names with one notification. Refuse the entire batch on collision or unsupported stores. */
    default boolean append(String island, List<Waypoint> additions) {
        return false;
    }

    /**
     * Puts another waypoint in the place of the one with this name, which may give it a new name. False when there is no
     * such waypoint or another one has the new name.
     */
    default boolean replace(String island, String name, Waypoint next) {
        return false;
    }

    /** The islands with saved waypoints. */
    default List<String> islands() {
        return List.of();
    }

    /** Removes a waypoint by name (case ignored); false if there was none. */
    boolean remove(String island, String name);

    /** Calls {@code listener} after every change, until closed. */
    Subscription onChange(Runnable listener);
}
