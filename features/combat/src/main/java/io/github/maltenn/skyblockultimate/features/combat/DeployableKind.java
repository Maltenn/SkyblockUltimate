package io.github.maltenn.skyblockultimate.features.combat;

import java.util.HashMap;
import java.util.Map;

/**
 * Ranges (blocks) match SkyHanni Deployable.kt; flare range 40 and three minutes match SkyHanni
 * FlareDisplay.kt. The mana number is "Grants +N% base mana regen" in the item's
 * own lore as of patch 0.28 (NotEnoughUpdates-REPO a8b83fa, December 2026); 0 where the lore has no such line.
 * Durations are what a new one starts at: 60 s for every orb (lore of patch 0.28; Mana Flux, Overflux and Plasmaflux
 * live on 2026-12-17), 180 s for a Black Hole (live, same day), 300 s for Umberella (lore) and lanterns (Feesh
 * DeployablesTimer.kt). Feesh also knows 120 s orbs and 600 s lanterns and Umberellas, twice the normal time.
 */
enum DeployableKind {
    RADIANT("Radiant", "orb", 1, 18, 60, "RADIANT_POWER_ORB", 0),
    MANA("Mana Flux", "orb", 2, 18, 60, "MANA_FLUX_POWER_ORB", 50),
    OVERFLUX("Overflux", "orb", 3, 18, 60, "OVERFLUX_POWER_ORB", 100),
    PLASMA("Plasmaflux", "orb", 4, 20, 60, "PLASMAFLUX_POWER_ORB", 125),
    // Flares: three minutes from client spawn, as SkyHanni counts it.
    WARNING("Warning Flare", "flare", 1, 40, 180, "WARNING_FLARE", 0),
    ALERT("Alert Flare", "flare", 2, 40, 180, "ALERT_FLARE", 50),
    SOS("SOS Flare", "flare", 3, 40, 180, "SOS_FLARE", 125),
    // Check the Umberella radius separately from the lanterns.
    UMBERELLA("Umberella", "umberella", 1, 30, 300, "UMBERELLA", 0),
    // Check all five in a Mineshaft. The first was the Dwarven Lantern before patch 0.28.
    DWARVEN("Golemheart Lantern", "lantern", 1, 30, 300, "LANTERN", 0),
    MITHRIL("Mithril Lantern", "lantern", 2, 30, 300, "MITHRIL_LANTERN", 0),
    TITANIUM("Titanium Lantern", "lantern", 3, 30, 300, "TITANIUM_LANTERN", 0),
    GLACITE("Glacite Lantern", "lantern", 4, 30, 300, "GLACITE_LANTERN", 0),
    WISP("Will-o'-wisp", "lantern", 5, 30, 300, "WILL_O_WISP", 0),
    // Provisional radius. Its name tag does not say which of the three sizes it is; the icon is the small one.
    BLACK_HOLE("Black Hole", "black_hole", 1, 20, 180, "SMALL_POCKET_BLACK_HOLE", 0);

    private static final Map<String, DeployableKind> ITEMS = new HashMap<>();

    static {
        for (var kind : values()) {
            ITEMS.put(kind.item, kind);
        }
        ITEMS.put("MEDIUM_POCKET_BLACK_HOLE", BLACK_HOLE);
        ITEMS.put("LARGE_POCKET_BLACK_HOLE", BLACK_HOLE);
    }

    final String label;
    final String category;
    final int tier;
    final int range;
    final int duration;
    final String item;
    /** Per cent of base mana regeneration it adds. */
    final int mana;

    /** A flare has no timer to read: its time is counted from when it appeared. */
    boolean flare() {
        return category.equals("flare");
    }

    /** The kind you place with this item, or null. */
    static DeployableKind of(String item) {
        return ITEMS.get(item);
    }

    DeployableKind(String label, String category, int tier, int range, int duration, String item, int mana) {
        this.label = label;
        this.category = category;
        this.tier = tier;
        this.range = range;
        this.duration = duration;
        this.item = item;
        this.mana = mana;
    }
}
