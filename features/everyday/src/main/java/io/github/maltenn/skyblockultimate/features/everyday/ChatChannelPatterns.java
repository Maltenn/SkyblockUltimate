package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;

/** Outgoing destination evidence. All examples await a live recording. */
final class ChatChannelPatterns {
    private static final String PLAYER = "(?:\\[[^\\]]+\\] )?(?<player>[A-Za-z0-9_]{1,16})";
    static final TextPattern SWITCHED = TextPattern.anchored("chat.current_channel.switched", "now in the",
            "You are now in the (?<channel>.+) channel[.!]?",
            "You are now in the PARTY channel", "You are now in the SKYBLOCK CO-OP channel");
    static final TextPattern MOVED = TextPattern.anchored("chat.current_channel.moved_all", "ALL channel",
            "You are not in a party and were moved to the ALL channel\\."
                    + "|The conversation you were in (?<expired>expired) and you have been moved back to the ALL channel\\.",
            "You are not in a party and were moved to the ALL channel.",
            "The conversation you were in expired and you have been moved back to the ALL channel.");
    static final TextPattern OPEN = TextPattern.anchored("chat.current_channel.private_open", "chat conversation",
            "Opened a chat conversation with " + PLAYER + " for the next 5 minutes\\. Use /chat a to leave\\.?",
            "Opened a chat conversation with [MVP+] Alex for the next 5 minutes. Use /chat a to leave",
            "Opened a chat conversation with Alex for the next 5 minutes. Use /chat a to leave");
    static final TextPattern ALREADY = TextPattern.anchored("chat.current_channel.already", "already",
            "You're already in this channel!", "You're already in this channel!");
    static final TextPattern DM = TextPattern.anchored("chat.current_channel.dm", ": ",
            "(?:From|To) " + PLAYER + ": .*", "From [VIP] Alex: hello", "To Alex: hi");
    static final TextPattern GONE = TextPattern.anchored("chat.current_channel.party_gone", "party",
            "You left the party\\.|The party was disbanded.*|You have been kicked from the party by .+"
                    + "|You are not currently in a party\\.",
            "You left the party.", "The party was disbanded by Alex.",
            "You have been kicked from the party by Alex.", "You are not currently in a party.");
    static final TextPattern JOINED = TextPattern.anchored("chat.current_channel.party_joined", "party",
            "(?:You have joined )?" + PLAYER + "(?:'s party!| joined the party\\.)",
            "You have joined [VIP] Alex's party!", "Alex joined the party.");
    static final TextPattern SIZE = TextPattern.of("tab.current_channel.party_size",
            "Party:? \\((?<count>[0-9]{1,4})\\)", "Party (3)", "Party: (0)");

    private ChatChannelPatterns() { }
}
