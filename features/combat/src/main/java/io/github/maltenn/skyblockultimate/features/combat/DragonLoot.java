package io.github.maltenn.skyblockultimate.features.combat;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

record DragonLoot(DragonKind kind, DragonWeight.Gate gate, boolean fight, boolean pearl) {
    private static final Map<String, DragonLoot> ITEMS = items();

    private static Map<String, DragonLoot> items() {
        var map = new HashMap<String, DragonLoot>();
        for (String id : Set.of("CRYSTAL_FRAGMENT", "REMNANT_OF_THE_EYE")) map.put(id, new DragonLoot(null, null, true, false));
        for (String id : Set.of("ENDER_PEARL", "ENCHANTED_ENDER_PEARL", "DYE_PEARLESCENT"))
            map.put(id, new DragonLoot(null, null, false, id.endsWith("PEARL")));
        for (var g : DragonWeight.GATES) {
            if (!g.armor()) map.put(g.id(), new DragonLoot(null, g, false, false));
        }
        for (var k : DragonKind.values()) {
            if (k == DragonKind.UNKNOWN) continue;
            map.put(k + "_FRAGMENT", new DragonLoot(k, null, false, false));
            for (var g : DragonWeight.GATES) {
                if (g.armor()) map.put(k + "_DRAGON_" + g.id(), new DragonLoot(k, g, false, false));
            }
        }
        return Map.copyOf(map);
    }

    static DragonLoot lookup(String id, DragonKind kind, boolean down, boolean zealot) {
        var item = ITEMS.get(id);
        if (item == null || (!down && !item.fight) || (item.pearl && zealot)) return null;
        if (item.kind != null && item.kind != kind) return null;
        return item.gate == null || item.gate.allows(kind) ? item : null;
    }
}
