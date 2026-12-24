package io.github.maltenn.skyblockultimate.features.dungeons;

/**
 * What to expect in a Blood room until we have measured one on the floor. Numbers from Odin, BloodCamp.kt (BSD-3-Clause,
 * Copyright (c) 2025, odtheking, notice in blood_times.LICENSE.txt). Not checked in the game by us.
 */
final class BloodTimes {
    /** Server ticks from the greeting until the Watcher moves, when the first mobs can be killed. */
    static final int WATCHER = 410;
    /** Server ticks from a head's first step until its mob stands, longer for those before the Watcher's line. */
    private static final int LATER = 38, FIRST = LATER + 40;

    private BloodTimes() {}

    /** Blocks a head travels. */
    static double distance(boolean first) { return first ? 16.1 : 11.9; }

    static int ticks(boolean first) { return first ? FIRST : LATER; }
}
