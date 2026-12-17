package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;

final class PlotCostPatterns {
    private PlotCostPatterns() {}

    /** Source: SBU 2026-12-14 live recordings; VERIFIED */
    static final TextPattern ITEM = TextPattern.of("menu.garden.plot_cost_item",
            "(?<item>[\\p{L}][^:]{0,79}?) x(?<amount>[0-9]+(?:,[0-9]{3})*)",
            "Compost Bundle x8", "Compost x64", "Compost x1,000");
    /** Source: SBU 2026-12-14 live recordings; VERIFIED */
    static final TextPattern REQUIREMENT = TextPattern.of("menu.garden.plot_requirement",
            "(?<mark>(?<met>[✔✓])|[✖✗✘×❌]) Garden Level (?<level>[0-9]+|[IVX]+)",
            "✔ Garden Level 7", "✖ Garden Level III");
    /** Source: SBU 2026-12-14 live recordings; VERIFIED */
    static final TextPattern SHORT = TextPattern.of("menu.garden.plot_short",
            "You need more Compost(?: Bundles)? to unlock this(?: plot)?!",
            "You need more Compost to unlock this!", "You need more Compost Bundles to unlock this plot!");
    /** Source: no reference; UNVERIFIED */
    static final TextPattern READY = TextPattern.of("menu.garden.plot_ready",
            "Click to unlock(?: this plot)?!", "Click to unlock!", "Click to unlock this plot!");
}
