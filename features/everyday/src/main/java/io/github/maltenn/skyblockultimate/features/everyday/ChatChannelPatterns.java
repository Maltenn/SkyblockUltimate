package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;

/** Outgoing destination evidence. All examples await a live recording. */
final class ChatChannelPatterns {
    private static final String PLAYER = "(?:\\[[^\\]]+\\] )?(?<player>[A-Za-z0-9_]{1,16})";
    /** Source: SkyHanni CurrentChatDisplay.kt; OBSERVED */
    static final TextPattern SWITCHED = TextPattern.anchored("chat.current_channel.switched", "now in the",
            "You are now in the (?<channel>.+) channel[.!]?",
            "You are now in the PARTY channel", "You are now in the SKYBLOCK CO-OP channel",
            "You are now in the OFFICER channel");
    /** Source: SkyHanni CurrentChatDisplay.kt; OBSERVED */
    static final TextPattern MOVED = TextPattern.anchored("chat.current_channel.moved_all", "ALL channel",
            "You are not in a party and were moved to the ALL channel\\."
                    + "|The conversation you were in (?<expired>expired) and you have been moved back to the ALL channel\\.",
            "You are not in a party and were moved to the ALL channel.",
            "The conversation you were in expired and you have been moved back to the ALL channel.");
    /** Source: SkyHanni CurrentChatDisplay.kt; OBSERVED */
    static final TextPattern OPEN = TextPattern.anchored("chat.current_channel.private_open", "chat conversation",
            "Opened a chat conversation with " + PLAYER + " for the next 5 minutes\\. Use /chat a to leave\\.?",
            "Opened a chat conversation with [MVP+] Alex for the next 5 minutes. Use /chat a to leave",
            "Opened a chat conversation with Alex for the next 5 minutes. Use /chat a to leave",
            "Opened a chat conversation with [MVP+] martimavocado for the next 5 minutes. Use /chat a to leave");
    /** Source: no reference; UNVERIFIED */
    static final TextPattern ALREADY = TextPattern.anchored("chat.current_channel.already", "already",
            "You're already in this channel!", "You're already in this channel!");
    /** Source: SkyHanni PlayerChatManager.kt; OBSERVED */
    static final TextPattern DM = TextPattern.anchored("chat.current_channel.dm", ": ",
            "(?!From stash: )(?:From|To) " + PLAYER + ": .*", "From [VIP] Alex: hello", "To Alex: hi",
            "To nea89o: lol",
            "From nea89o: hiii",
            "To [MVP+] Eisengolem: Boop!",
            "From [MVP+] Eisengolem: Boop!",
            "To [MVP+] Eisengolem: danke");
    /** Source: SkyHanni PartyApi.kt; OBSERVED */
    static final TextPattern GONE = TextPattern.anchored("chat.current_channel.party_gone", "party",
            "You left the party\\.|The party was disbanded.*|You have been kicked from the party by .+"
                    + "|(?:\\[[^]]+] )?\\w{1,16} has disbanded the party!|You are not currently in a party\\.",
            "You left the party.", "The party was disbanded by Alex.",
            "You have been kicked from the party by Alex.", "You are not currently in a party.",
            "[MVP+] Throwpo has disbanded the party!",
            "You have been kicked from the party by [MVP+] Throwpo ",
            "The party was disbanded because all invites expired and the party was empty.",
            "The party was disbanded because the party leader disconnected.");
    /** Source: SkyHanni PartyApi.kt; OBSERVED */
    static final TextPattern JOINED = TextPattern.anchored("chat.current_channel.party_joined", "party",
            "(?:You have joined )?" + PLAYER + "(?:'s? party!| joined the party\\.)|You'll be partying with: .+",
            "You have joined [VIP] Alex's party!", "Alex joined the party.",
            "You have joined [MVP+] Throwpo's party!",
            "[MVP+] Throwpo joined the party.",
            "You have joined James' party!",
            "You'll be partying with: [VIP] FungalBeatle550");
    /** Source: SkyHanni TabWidget.kt; OBSERVED */
    static final TextPattern SIZE = TextPattern.of("tab.current_channel.party_size",
            "Party:? \\((?<count>[0-9]{1,4})\\)", "Party (3)", "Party: (0)");

    private ChatChannelPatterns() { }
}
