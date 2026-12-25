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

    private record Need(String text, String id, int count) {}

    private static final Need BLOWGUN = new Need("Berberis Blowgun", "BERBERIS_BLOWGUN", 1);
    private static final Need SILK = new Need("Larva Silk", "LARVA_SILK", 1);
    private static final Need HORSEZOOKA = new Need("Horsezooka", "HORSEZOOKA", 1);
    private static final Need FRIEND = new Need("a second player", "", 0);
    private static final Map<String, Need> NEEDS = Map.ofEntries(
            Map.entry("Farm Balloons", BLOWGUN), Map.entry("Plaza Balloons", BLOWGUN), Map.entry("Castle Balloons", BLOWGUN),
            Map.entry("Mountain Balloons", BLOWGUN), Map.entry("Between Branches", SILK), Map.entry("Between Roofs", SILK),
            Map.entry("Between Cooler Roofs", SILK), Map.entry("Between Towers", SILK),
            Map.entry("Behind a Living Wall", HORSEZOOKA), Map.entry("Walk of Fame", HORSEZOOKA),
            Map.entry("Tough Bark", new Need("20 Muted Bark", "MUTED_BARK", 20)),
            Map.entry("Two Plates", FRIEND), Map.entry("2 Players Soul", FRIEND));

    private SoulReach() {}

    /** How far in a zone lies, or 0 for one we do not know. */
    static int stage(String zone) {
        for (int i = 1; i < STAGES.size(); i++) if (STAGES.get(i).contains(zone)) return i;
        return 0;
    }

    /** A saved stage. Anything else than one of ours says nothing. */
    static int parse(String text) {
        return text.length() == 1 && text.charAt(0) >= '0' && text.charAt(0) < '0' + STAGES.size() ? text.charAt(0) - '0' : 0;
    }

    /** What the player still has to bring, or null. An inventory not seen yet may hold everything. */
    static String needs(String soul, InventorySnapshot inventory) {
        Need need = inventory == null ? null : NEEDS.get(soul);
        if (need == null) return null;
        if (need.id().isEmpty()) return need.text();
        int have = 0;
        for (SkyblockItem item : inventory.slots().values()) if (item.id().equals(need.id())) have += item.count();
        return have >= need.count() ? null : need.text();
    }

    static java.util.Set<String> souls() {
        return NEEDS.keySet();
    }
}
