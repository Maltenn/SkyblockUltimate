package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;

final class PlotCostPatterns {
    private PlotCostPatterns() {}

    /**
     * Source: SBU raw recording 2026-12-14_09-51-05 (not committed) ("Compost Bundle x8", "x7"), SkyHanni GardenNextPlotPrice.kt (item line after Cost:);
     * VERIFIED for bundles. Plain "Compost xN" is not in any capture.
     */
    static final TextPattern ITEM = TextPattern.of("menu.garden.plot_cost_item",
            "(?<item>[\\p{L}][^:]{0,79}?) x(?<amount>[0-9]+(?:,[0-9]{3})*)",
            "Compost Bundle x8", "Compost x64", "Compost x1,000");
    /**
     * Source: SBU raw recording 2026-12-14_09-51-05 (not committed) ("✔ Garden Level 7", "5"), no reference mod; VERIFIED for ✔.
     * The unmet ✖ is seen on Anita's requirements in the same recording, not on a plot.
     */
    static final TextPattern REQUIREMENT = TextPattern.anchored("menu.garden.plot_requirement", " Garden Level ",
            "(?<mark>(?<met>[✔✓])|[✖✗✘×❌]) Garden Level (?<level>[0-9]+|[IVX]+)",
            "✔ Garden Level 7", "✖ Garden Level III");
    /**
     * Source: SBU raw recording 2026-12-14_09-51-05 (not committed), no reference mod; VERIFIED for the first example (shown even when the cost is in
     * bundles). The "Bundles ... plot" variant is a guess.
     */
    static final TextPattern SHORT = TextPattern.anchored("menu.garden.plot_short", "You need more Compost",
            "You need more Compost(?: Bundles)? to unlock this(?: plot)?!",
            "You need more Compost to unlock this!", "You need more Compost Bundles to unlock this plot!");
    /** Source: no reference (SkyHanni LoreCostUtils.kt reads "Click to unlock!" in other menus); UNVERIFIED */
    static final TextPattern READY = TextPattern.anchored("menu.garden.plot_ready", "Click to unlock",
            "Click to unlock(?: this plot)?!", "Click to unlock!", "Click to unlock this plot!");
}
