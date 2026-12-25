package io.github.maltenn.skyblockultimate.api.skyblock;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;

/** The Sowdust line of the sidebar, for the balance and for the pace of farming. */
@Experimental
public final class SowdustPatterns {
    private SowdustPatterns() {}

    /**
     * The whole number, or a short one with the last gain while it rises. The sidebar can cut the end off.
     * Source: live recordings 2026-12-14 (whole number); SkyHanni ScoreboardPattern.kt (sowdust, sowdust-gained)
     */
    public static final TextPattern BALANCE = TextPattern.anchored("sidebar.sowdust", "Sowdust: ",
            "Sowdust: (?<amount>\\d[\\d,]*(?:\\.(?<decimals>\\d+))?)(?<unit>[kKmMbB]?)(?: \\(.*)?",
            "Sowdust: 30,210,307", "Sowdust: 116,235,794", "Sowdust: 6.5k (+912)", "Sowdust: 30.1M (+798)",
            "Sowdust: 2.7B (+12)", "Sowdust: 10.7k (+3.3k)", "Sowdust: 10.7k (+1.2M)");
}
