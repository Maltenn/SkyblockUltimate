package io.github.maltenn.skyblockultimate.features.combat;

import java.util.Locale;

/**
 * SkyHanni PabloHelper.kt leaves Pablo ungated despite the wiki listing a Mage reward.
 * SirihHelper.kt and AvoriusHelper.kt restrict the other two by faction and island.
 */
enum NpcAsk {
    PABLO("Pablo", "", "", ""),
    SIRIH("Sirih", "SULPHUR_ORE", "Sulphur", "barbarian"),
    AVORIUS("Avorius", "CUP_OF_BLOOD", "Cup of Blood", "mage");

    final String display;
    final String id;
    final String item;
    final String faction;

    NpcAsk(String display, String id, String item, String faction) {
        this.display = display;
        this.id = id;
        this.item = item;
        this.faction = faction;
    }

    String key() {
        return name().toLowerCase(Locale.ROOT);
    }

    boolean heardEverywhere() {
        return this == PABLO;
    }
}
