package io.github.maltenn.skyblockultimate.platform.ui;

import io.github.maltenn.skyblockultimate.api.world.Waypoints;
import io.github.maltenn.skyblockultimate.core.world.WaypointsPage;

/** How each waypoint of this island looks ({@code /sbu waypoint edit}). */
public final class WaypointsScreen extends PageScreen<WaypointsPage> {
    public WaypointsScreen(HudHost host, Waypoints waypoints, String island) {
        super("Waypoints", host, new WaypointsPage(waypoints, island), () -> null);
    }
}
