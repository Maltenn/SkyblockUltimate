package io.github.maltenn.skyblockultimate.core.doing;

import static io.github.maltenn.skyblockultimate.api.skyblock.Activity.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.skyblock.Activity;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/**
 * Which features' marks and ground lines belong to which activity. What is not listed always shows: dangers, timed
 * events, what the player asked for by name, and what only stands on an island where nothing else is done.
 */
public final class ActivityTable {
    private static final Map<String, Set<Activity>> ONLY = new HashMap<>();
    private static final Map<String, Set<Activity>> WITH = new HashMap<>();

    static {
        // They lead somewhere without having been asked, so they wait for the first real action or the player's pick.
        only("mining.commission_route", COMMISSIONS);
        only("mining.commission_target", COMMISSIONS);
        only("mining.tunnel_gems", COMMISSIONS, MINING);
        only("foraging.honeyhive", HIVES);
        only("foraging.tree_regrow", TREES);
        only("foraging.quests", QUESTS, TREES);
        only("fishing.hotspots", FISHING);
        only("fishing.trophy_spots", FISHING);
        only("fishing.wormholes", FISHING);

        // They show what is there or what was begun, and only rest while the player is busy with something else.
        with("mining.hollows_veins", COMMISSIONS, MINING);
        with("mining.hollows_locations", COMMISSIONS, MINING, COMBAT, FISHING);
        with("mining.monolith", COMMISSIONS, MINING);
        with("mining.spread_map", COMMISSIONS, MINING);
        with("mining.pickobulus", COMMISSIONS, MINING);
        with("mining.puzzler", COMMISSIONS, MINING);
        with("combat.ender_nodes", MINING, COMBAT);
        with("foraging.critters", CRITTERS);
        with("foraging.throwing_axe", TREES);
        with("world.fairy_souls", SOULS);
        with("world.enigma_souls", SOULS);
        with("world.relics", SOULS);
        with("world.glowing_mushrooms", FARMING);
        with("combat.area_minibosses", COMBAT);
    }

    private ActivityTable() {
    }

    private static void only(String feature, Activity first, Activity... more) {
        ONLY.put(feature, EnumSet.of(first, more));
    }

    private static void with(String feature, Activity first, Activity... more) {
        WITH.put(feature, EnumSet.of(first, more));
    }

    /** @param now null while nothing is known */
    public static boolean shows(Id feature, Activity now) {
        var only = ONLY.get(feature.value());
        if (only != null) return now != null && only.contains(now);
        var with = WITH.get(feature.value());
        return with == null || now == null || with.contains(now);
    }

    /** Every listed feature, for the tests. */
    public static Set<String> all() {
        var all = new java.util.TreeSet<>(ONLY.keySet());
        all.addAll(WITH.keySet());
        return all;
    }
}
