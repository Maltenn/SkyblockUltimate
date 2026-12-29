package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.skyblock.PartyFinderLines;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class PartyPatterns {
    private PartyPatterns() {}

    /** Source: SkyHanni PartyApi.kt (you.joined), SBO PartyFinderManager.kt; OBSERVED */
    static final TextPattern YOU_JOINED = TextPattern.anchored("chat.party.you_joined", "You have joined",
            "You have joined (?:\\[[^\\]]{1,20}] )?(?<player>\\w{1,16})'?s? party!",
            "You have joined [MVP+] Throwpo's party!",
            "You have joined James' party!");

    /** Source: SkyHanni PartyApi.kt (others.joined), SBO PartyFinderManager.kt; OBSERVED */
    static final TextPattern MEMBER_JOINED = TextPattern.anchored("chat.party.member_joined", "joined the party",
            "(?:\\[[^\\]]{1,20}] )?(?<player>\\w{1,16}) joined the party\\.",
            "[MVP+] Throwpo joined the party.",
            "Alex joined the party.");

    /** Source: SkyHanni PartyApi.kt (others.inparty); OBSERVED */
    static final TextPattern PARTYING_WITH = TextPattern.anchored("chat.party.partying_with", "partying with",
            "You'll be partying with: (?<names>.{1,400})",
            "You'll be partying with: [VIP] FungalBeatle550",
            "You'll be partying with: [MVP+] Alex, Bob");

    static final TextPattern FINDER_JOINED = PartyFinderLines.JOINED;

    /**
     * Your group is open. For the Catacombs it says dungeon finder, for Kuudra party finder.
     * Source: SBO HypixelPartyFinder.kt, Odin PartyUtils.kt (dungeon finder); OBSERVED
     */
    static final TextPattern FINDER_QUEUED = TextPattern.anchored("chat.party.finder_queued", "Party Finder",
            "Party Finder > Your (?:party|group) has been queued in the (?<finder>party|dungeon) finder!",
            "Party Finder > Your party has been queued in the dungeon finder!",
            "Party Finder > Your party has been queued in the party finder!");

    /** Your group is closed again. Source: SBO HypixelPartyFinder.kt; OBSERVED */
    static final TextPattern FINDER_DELISTED = TextPattern.anchored("chat.party.finder_delisted", "Party Finder",
            "Party Finder > Your group has been de-listed!", "Party Finder > Your group has been de-listed!");

    /** Source: SkyHanni PartyApi.kt (others.left, others.kicked, others.disconnect), SBO PartyFinderManager.kt; OBSERVED */
    static final TextPattern MEMBER_LEFT = TextPattern.anchored("chat.party.member_left", "party",
            "(?:\\[[^\\]]{1,20}] )?(?<player>\\w{1,16}) (?<how>has left the party|has been removed from the party|was removed from your party because they disconnected)\\.",
            "246sweets has left the party.",
            "riblets has been removed from the party.",
            "[MVP+] Throwpo was removed from your party because they disconnected.");

    /** Source: SkyHanni PartyApi.kt (others.offline), SBO PartyFinderManager.kt; OBSERVED */
    static final TextPattern MEMBER_OFFLINE = TextPattern.anchored("chat.party.member_offline", "Kicked",
            "Kicked (?:\\[[^\\]]{1,20}] )?(?<player>\\w{1,16}) because they were offline\\.",
            "Kicked [MVP+] Throwpo because they were offline.");

    /**
     * Five minutes to come back.
     * Source: Odin PartyUtils.kt (leaderDisconnected), noammaddons PartyUtils.kt (memberDisconnected),
     * Skysoft ChatTabMessageRouter.kt; OBSERVED
     */
    static final TextPattern DISCONNECTED = TextPattern.anchored("chat.party.disconnected", "has disconnected",
            "(?:The party leader, )?(?:\\[[^\\]]{1,20}] )?(?<player>\\w{1,16}) has disconnected, they have \\d{1,2} minutes? to rejoin before (?:they are removed from the party|the party is disbanded)\\.",
            "[MVP+] Alex has disconnected, they have 5 minutes to rejoin before they are removed from the party.",
            "The party leader, [VIP] Bob has disconnected, they have 5 minutes to rejoin before the party is disbanded.");

    /** Source: Odin PartyUtils.kt (leaderRejoined), noammaddons PartyUtils.kt (rejoined), Skysoft ChatTabMessageRouter.kt; OBSERVED */
    static final TextPattern REJOINED = TextPattern.anchored("chat.party.rejoined", "has rejoined",
            "(?:The party leader,? )?(?:\\[[^\\]]{1,20}] )?(?<player>\\w{1,16}) has rejoined\\.",
            "[MVP+] Alex has rejoined.",
            "The party leader [VIP] Bob has rejoined.");

    /** Source: SkyHanni PartyApi.kt (others.transfer.leave, others.transfer.voluntary), SBO PartyFinderManager.kt; OBSERVED */
    static final TextPattern TRANSFERRED = TextPattern.anchored("chat.party.transferred", "transferred",
            "The party was transferred to (?:\\[[^\\]]{1,20}] )?(?<leader>\\w{1,16}) (?:because (?:\\[[^\\]]{1,20}] )?(?<left>\\w{1,16}) left|by (?:\\[[^\\]]{1,20}] )?(?<by>\\w{1,16}))\\.?",
            "The party was transferred to [MVP+] CalMWolfs because [MVP+] Throwpo left",
            "The party was transferred to [MVP+] Throwpo by [MVP+] CalMWolfs");

    // Example constructed from SBO's leader change pattern.
    /** Source: SBO PartyFinderManager.kt (leaderChangeRegexes); OBSERVED */
    static final TextPattern LEADER_PROMOTED = TextPattern.anchored("chat.party.leader_promoted", "has promoted",
            "(?:\\[[^\\]]{1,20}] )?(?<by>\\w{1,16}) has promoted (?:\\[[^\\]]{1,20}] )?(?<leader>\\w{1,16}) to Party Leader\\.?",
            "[MVP+] Alex has promoted [VIP] Bob to Party Leader");

    // Examples constructed from Skysoft's routing pattern; nobody has a captured line.
    /** Source: Skysoft ChatTabMessageRouter.kt (has promoted .+ to Party Moderator, has demoted .+ to Party Member); OBSERVED */
    static final TextPattern ROLE_CHANGED = TextPattern.anchored("chat.party.role_changed", "to Party",
            "(?:\\[[^\\]]{1,20}] )?(?<by>\\w{1,16}) has (?<change>promoted|demoted) (?:\\[[^\\]]{1,20}] )?(?<target>\\w{1,16}) to Party (?<role>Moderator|Member)\\.?",
            "[MVP+] Alex has promoted Bob to Party Moderator",
            "Alex has demoted [VIP] Bob to Party Member");

    /** Source: SkyHanni PartyApi.kt (members.start); OBSERVED */
    static final TextPattern LIST_HEADER = TextPattern.anchored("chat.party.list_header", "Party Members",
            "Party Members \\((?<count>\\d{1,3})\\)",
            "Party Members (2)");

    /** Source: SkyHanni PartyApi.kt (members.list.withkind); OBSERVED */
    static final TextPattern LIST_ROW = TextPattern.anchored("chat.party.list_row", "Party ",
            "Party (?<kind>Leader|Moderators|Members): (?<names>.{1,400})",
            "Party Members: [MVP+] Throwpo ●",
            "Party Leader: [MVP+] CalMWolfs ●",
            "Party Moderators: Alex ● [VIP] Bob ●");

    /** Source: SkyHanni PartyApi.kt (cleanPlayerName over others.inparty and members.list); OBSERVED */
    static final TextPattern NAME_IN_LIST = TextPattern.of("chat.party.name_in_list",
            "(?:\\[[^\\]]{1,20}] )?(?<player>\\w{1,16})",
            "[VIP] FungalBeatle550",
            "Bob");

    static final List<TextPattern> ALL = List.of(YOU_JOINED, MEMBER_JOINED, PARTYING_WITH, FINDER_JOINED, FINDER_QUEUED, FINDER_DELISTED,
            MEMBER_LEFT, MEMBER_OFFLINE, DISCONNECTED, REJOINED, TRANSFERRED, LEADER_PROMOTED,
            ROLE_CHANGED, LIST_HEADER, LIST_ROW, NAME_IN_LIST);
}
