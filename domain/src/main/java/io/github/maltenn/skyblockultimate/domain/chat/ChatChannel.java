package io.github.maltenn.skyblockultimate.domain.chat;

/** The conversation a chat message belongs to. */
public enum ChatChannel {
    /** Party and co-op chat. */
    PARTY,
    /** Guild and officer chat. */
    GUILD,
    /** Incoming and outgoing direct messages. */
    PRIVATE,
    /** Public messages from players. */
    PUBLIC,
    /**
     * An NPC speaking ({@code [NPC] Name: text}): its own kind so an NPC dialogue box (issue #179)
     * can pick these lines up; shown under System.
     */
    NPC,
    /** Server output, command replies and other game messages. */
    SYSTEM
}
