package io.github.maltenn.skyblockultimate.features.dungeons;

/**
 * What to expect in a Blood room until we have measured one on the floor. The times and distances are from Odin,
 * BloodCamp.kt (BSD-3-Clause, Copyright (c) 2025, odtheking, notice in blood_times.LICENSE.txt). Not checked in the
 * game by us.
 */
final class BloodTimes {
    /** Server ticks from the greeting until the Watcher moves, when the first mobs can be killed. */
    static final int WATCHER = 410;
    /**
     * Without the Watcher's line we stop waiting for it here. The latest move in the table of the older Odin
     * (OdinLegacy, BloodCamp.kt, same licence) is 36 seconds after the greeting.
     */
    static final int LATEST = 720;
    /** Server ticks from a head's first step until its mob stands, longer for those before the Watcher's line. */
    private static final int LATER = 38, FIRST = LATER + 40;
    /** OdinLegacy gives 37 to 41 ticks for a flight of 38, so this is the least any time can be off. */
    static final int SPREAD = 3;

    /** @param distance blocks a head travels @param ticks server ticks from its first step until its mob stands */
    record Flight(double distance, double ticks) {
        double speed() { return distance / ticks; }
    }

    static final Flight EARLY = new Flight(16.1, FIRST), LATE = new Flight(11.9, LATER);

    private BloodTimes() {}

    /** Mobs in the room, 9 in the Entrance and one more each floor: SkyBlock Wiki quoting a Hypixel developer, 2026-10-06. */
    static int mobs(String floor) {
        if (floor.equals("E")) return 9;
        return floor.matches("[FM][1-7]") ? 9 + floor.charAt(1) - '0' : 0;
    }
}
