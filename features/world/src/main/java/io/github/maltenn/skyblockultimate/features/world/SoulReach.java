package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import java.util.List;
import java.util.Map;

/**
 * Which Enigma Souls a player can get: how far into the Rift they have been, and what a soul asks for. Each part of the
 * Rift opens with a Timecharm, so a place behind the furthest one is not open yet. From docs/game/guides/rift.md.
 */
final class SoulReach {
    /** The zones of the soul list, in the order in which they open. The first two are open from the start. */
    private static final List<List<String>> STAGES = List.of(List.of("Wyld Woods", "Black Lagoon"),
            List.of("West Village", "Dreadfarm"), List.of("Village Plaza"), List.of("Living Cave"), List.of("Colosseum"),
            List.of("Stillgore Château"), List.of("Mountaintop"));

    /**
     * Places the sidebar names instead of their zone, and how far in they lie: inside a zone, or behind the same Timecharm.
     * Only those the Rift guide places for certain. A name that is missing proves nothing, which hides souls a little longer;
     * a name too far in would show souls behind a closed gate.
     */
    private static final Map<String, Integer> WITHIN = Map.ofEntries(Map.entry("Mirrorverse", 1), Map.entry("Infested House", 1),
            Map.entry("Barry Center", 2), Map.entry("Half-Eaten Cave", 2), Map.entry("Living Stillness", 3),
            Map.entry("Photon Pathway", 5), Map.entry("Oubliette", 5), Map.entry("Walk of Fame", 6),
            Map.entry("Cerebral Citadel", 6), Map.entry("Wizardman Bureau", 6));

    private record Need(String text, String id, int count) {}

    private static final Need BLOWGUN = new Need("Berberis Blowgun", "BERBERIS_BLOWGUN", 1);
    private static final Need STICK = new Need("Silkwire Stick", "SILKWIRE_STICK", 1);
    private static final Need SILK = new Need("2 Larva Silk", "LARVA_SILK", 2);
    private static final Need HORSEZOOKA = new Need("Horsezooka", "HORSEZOOKA", 1);
    private static final Need FRIEND = new Need("a second player", "", 0);
    /** The stick spans the wire, and each wire takes its silk. */
    private static final List<Need> WIRE = List.of(STICK, SILK);
    private static final Map<String, List<Need>> NEEDS = Map.ofEntries(
            Map.entry("Farm Balloons", List.of(BLOWGUN)), Map.entry("Plaza Balloons", List.of(BLOWGUN)), Map.entry("Castle Balloons", List.of(BLOWGUN)),
            Map.entry("Mountain Balloons", List.of(BLOWGUN)), Map.entry("Between Branches", WIRE), Map.entry("Between Roofs", WIRE),
            Map.entry("Between Cooler Roofs", WIRE), Map.entry("Between Towers", WIRE),
            Map.entry("Behind a Living Wall", List.of(HORSEZOOKA)), Map.entry("Walk of Fame", List.of(HORSEZOOKA)),
            Map.entry("Tough Bark", List.of(new Need("20 Muted Bark", "MUTED_BARK", 20))),
            Map.entry("Two Plates", List.of(FRIEND)), Map.entry("2 Players Soul", List.of(FRIEND)));

    private SoulReach() {}

    /** How far in a zone lies, or 0 for one we do not know. */
    static int stage(String zone) {
        for (int i = 1; i < STAGES.size(); i++) if (STAGES.get(i).contains(zone)) return i;
        return 0;
    }

    /** How far in the player is who stands in this area: a zone, or a place we know to lie in one. 0 for any other name. */
    static int reached(String area) {
        int zone = stage(area);
        return zone > 0 ? zone : WITHIN.getOrDefault(area, 0);
    }

    /** A saved stage. Anything else than one of ours says nothing. */
    static int parse(String text) {
        return text.length() == 1 && text.charAt(0) >= '0' && text.charAt(0) < '0' + STAGES.size() ? text.charAt(0) - '0' : 0;
    }

    /** What the player still has to bring, or null. An inventory not seen yet may hold everything. */
    static String needs(String soul, InventorySnapshot inventory) {
        var needs = inventory == null ? null : NEEDS.get(soul);
        if (needs == null) return null;
        StringBuilder missing = null;
        for (Need need : needs) {
            if (has(need, inventory)) continue;
            if (missing == null) missing = new StringBuilder();
            else missing.append(" and ");
            missing.append(need.text());
        }
        return missing == null ? null : missing.toString();
    }

    private static boolean has(Need need, InventorySnapshot inventory) {
        if (need.id().isEmpty()) return false;
        int have = 0;
        for (SkyblockItem item : inventory.slots().values()) if (item.id().equals(need.id())) have += item.count();
        return have >= need.count();
    }

    static java.util.Set<String> souls() {
        return NEEDS.keySet();
    }
}
