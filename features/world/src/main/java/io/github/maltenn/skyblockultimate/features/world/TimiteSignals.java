package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import java.util.Map;
import java.util.Set;

final class TimiteSignals {
    /** Source: SkyHanni RiftApi.inMountainTop, Skysoft SkyBlockLocationCatalog. */
    static final Set<String> AREAS = Set.of("Continuum", "The Mountaintop", "Trial Grounds",
            "Time-Torn Isles", "Wizardman Bureau", "Wizard Brawl", "Walk of Fame", "Time Chamber");
    /** Source: SkyHanni TimiteHelper. */
    static final String TIME_GUN = "TIME_GUN";
    /** Source: SkyHanni TimiteTracker.timiteItems and Skysoft items.json lore. Highest ore per tool. */
    static final Map<String, Ore> PICKAXES = Map.of("ANTI_SENTIENT_PICKAXE", Ore.YOUNGITE,
            "EON_PICKAXE", Ore.TIMITE, "CHRONO_PICKAXE", Ore.OBSOLITE);
    /** Source: SkyHanni TimiteHelper, starting and reverted pane. */
    static final String YOUNG_BLOCK = "minecraft:light_blue_stained_glass_pane";
    /** Source: SkyHanni TimiteHelper, aged pane. */
    static final String TIMITE_BLOCK = "minecraft:blue_stained_glass_pane";
    /** Source: no reference. Purple is provisional until recorded. */
    static final String OBSOLITE_BLOCK = "minecraft:purple_stained_glass_pane";
    static final Set<String> BLOCKS = Set.of(YOUNG_BLOCK, TIMITE_BLOCK, OBSOLITE_BLOCK);
    static final Set<String> AGED = Set.of(TIMITE_BLOCK, OBSOLITE_BLOCK);

    /** Source: SkyHanni TimiteTracker.validItems. Ordered by required tool reach. */
    enum Ore {
        YOUNGITE("youngite"), TIMITE("timite"), OBSOLITE("obsolite");

        final String counter;

        Ore(String counter) { this.counter = counter; }
    }

    /** Source: SkyHanni TimiteTracker.validItems, Skysoft items.json. */
    static final Map<String, Ore> ORES = Map.of("YOUNGITE", Ore.YOUNGITE, "TIMITE", Ore.TIMITE,
            "OBSOLITE", Ore.OBSOLITE);
    /** Source: no reference in code. Check the Highlite recipe in game. */
    static final int YOUNG_COST = 32, TIMITE_COST = 32, OBSOLITE_COST = 16;

    static boolean inMountaintop(String area) { return AREAS.contains(area); }

    static Ore ore(String block) {
        return switch (block) {
            case YOUNG_BLOCK -> Ore.YOUNGITE;
            case TIMITE_BLOCK -> Ore.TIMITE;
            case OBSOLITE_BLOCK -> Ore.OBSOLITE;
            default -> null;
        };
    }

    static boolean evolves(Ore from, Ore to) {
        return from == Ore.YOUNGITE && to == Ore.TIMITE || from == Ore.TIMITE && to == Ore.OBSOLITE;
    }

    static boolean chrono(InventorySnapshot inventory) {
        for (var item : inventory.slots().values())
            if (PICKAXES.get(item.id()) == Ore.OBSOLITE) return true;
        return false;
    }

    private TimiteSignals() {}
}
