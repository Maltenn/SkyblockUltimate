package io.github.maltenn.skyblockultimate.api.skyblock;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;

/**
 * Raffle of the Century items used on other players. Source: SkyHanni CenturyPartyInvitation.kt
 * (misc.century-party-invitation) and Year400Features.kt (event.anniversary-celebration.400.team-finder); OBSERVED.
 * The whole lore of the invitation and the slices is in Skysoft item_list/items.json.
 */
@Experimental
public final class CenturyPatterns {
    /** The line of a Century Party Invitation before the colours. */
    public static final TextPattern MISSING = TextPattern.of("lore.century.party_missing",
            "Level colors? missing:", "Level colors missing:", "Level color missing:");
    /** One colour with its levels; the last one has no upper end. */
    public static final TextPattern COLOR = TextPattern.of("lore.century.party_color",
            "\\[(?<from>[0-9]{1,4})](?: - \\[(?<to>[0-9]{1,4})]|\\+) (?<color>[A-Z][A-Za-z ]{1,20})",
            "[80] - [119] Yellow", "[440] - [479] Red", "[480]+ Dark Red");
    /** A player's own name plate, with the SkyBlock level in front. */
    public static final TextPattern PLAYER = TextPattern.of("nametag.century.player",
            "[^\\[]*\\[(?<level>[0-9]{1,4})] .*",
            "[136] _Player1_ ⛃", "[172] _Player2 ⛃", "[72] Player345678 ⛃", "[29] player4 ⛃♲");
    /** The part of a name plate that carries the raffle team's colour. */
    public static final TextPattern TEAM = TextPattern.of("nametag.century.team", ".*⛃.*", "⛃", " ⛃");
    /** Answer to a cake slice for somebody who had enough. */
    public static final TextPattern FULL = TextPattern.anchored("chat.century.cake_full", "too much cake",
            "This person has had too much cake today!", "This person has had too much cake today!");

    private CenturyPatterns() {}
}
