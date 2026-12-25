package io.github.maltenn.skyblockultimate.platform.ui;

import io.github.maltenn.skyblockultimate.api.world.Waypoints;
import io.github.maltenn.skyblockultimate.core.ui.widget.Component;
import io.github.maltenn.skyblockultimate.core.world.WaypointsPage;

/** The saved waypoints of an island, to change, import, export and share ({@code /sbu waypoint edit}). */
public final class WaypointsScreen extends PageScreen<WaypointsPage> {
    public WaypointsScreen(HudHost host, Waypoints waypoints, String island, WaypointsPage.Host game) {
        super("Waypoints", host, new WaypointsPage(waypoints, island, game), () -> null);
    }

    @Override
    Component first() {
        return page().first();
    }

    @Override
    void keep() {
        page().finish();
    }
}
