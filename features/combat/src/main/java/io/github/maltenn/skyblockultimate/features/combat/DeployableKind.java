package io.github.maltenn.skyblockultimate.features.combat;

/**
 * Ranges (blocks) match SkyHanni Deployable.kt; flare range 40 and three minutes match SkyHanni
 * FlareDisplay.kt. Orb lifetimes set the bar length and the "placed by you" check (timer near full).
 * Zero duration means learn the largest timer seen. The mana number is "Grants +N% base mana regen" in the item's
 * own lore as of patch 0.28 (NotEnoughUpdates-REPO a8b83fa, December 2026); 0 where the lore has no such line.
 */
enum DeployableKind {
    // Orb lifetimes still need a live placement at each tier.
    RADIANT("Radiant", "orb", 1, 18, 30, "RADIANT_POWER_ORB", 0),
    MANA("Mana Flux", "orb", 2, 18, 30, "MANA_FLUX_POWER_ORB", 50),
    OVERFLUX("Overflux", "orb", 3, 18, 60, "OVERFLUX_POWER_ORB", 100),
    PLASMA("Plasmaflux", "orb", 4, 20, 60, "PLASMAFLUX_POWER_ORB", 125),
    // Flares: three minutes from client spawn, as SkyHanni counts it.
    WARNING("Warning Flare", "flare", 1, 40, 180, "WARNING_FLARE", 0),
    ALERT("Alert Flare", "flare", 2, 40, 180, "ALERT_FLARE", 50),
    SOS("SOS Flare", "flare", 3, 40, 180, "SOS_FLARE", 125),
    // Check the Umberella radius separately from the lanterns.
    UMBERELLA("Umberella", "umberella", 1, 30, 0, "UMBERELLA", 0),
    // Check all five in a Mineshaft. The catalogue currently calls LANTERN Golemheart.
    DWARVEN("Dwarven Lantern", "lantern", 1, 30, 0, "LANTERN", 0),
    MITHRIL("Mithril Lantern", "lantern", 2, 30, 0, "MITHRIL_LANTERN", 0),
    TITANIUM("Titanium Lantern", "lantern", 3, 30, 0, "TITANIUM_LANTERN", 0),
    GLACITE("Glacite Lantern", "lantern", 4, 30, 0, "GLACITE_LANTERN", 0),
    WISP("Will-o'-wisp", "lantern", 5, 30, 0, "WILL_O_WISP", 0),
    // Provisional radius and representative icon until a recording identifies the variant.
    BLACK_HOLE("Black Hole", "black_hole", 1, 20, 0, "SMALL_POCKET_BLACK_HOLE", 0);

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
