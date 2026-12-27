package io.github.maltenn.skyblockultimate.api.skyblock;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;

/** Party Finder chat lines that more than one module listens to. */
@Experimental
public final class PartyFinderLines {
    private PartyFinderLines() {}

    /** Somebody joined through the Party Finder. Source: SkyHanni PartyApi.kt (dungeonfinder.join, kuudrafinder.join); OBSERVED */
    public static final TextPattern JOINED = TextPattern.anchored("chat.party.finder_joined", "Party Finder",
            "Party Finder > (?:\\[[^\\]]{1,20}] )?(?<player>\\w{1,16}) joined the (?:dungeon )?group! \\((?<detail>[^)]{1,40})\\)",
            "Party Finder > GhostsTM joined the dungeon group! (Archer Level 9)",
            "Party Finder > Alex joined the group! (Combat Level 30)");
}
