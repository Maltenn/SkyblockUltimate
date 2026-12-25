package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.alert.SoundChoice;
import java.util.EnumSet;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * One word the player wants to notice in chat.
 *
 * @param text the word, or {@link #OWN} for the player's own name
 * @param rgb its colour in chat
 * @param chats where it counts, never empty
 * @param whole only as a word of its own, so "ice" is not found in "price"
 * @param sound an alert sound, a game sound or a file as {@link SoundChoice} writes it, or {@link #SILENT}
 * @param volume 10 to 100
 */
record ChatWord(String text, int rgb, Set<Chat> chats, boolean whole, String sound, int volume, boolean on) {
    enum Chat { PUBLIC, PARTY, GUILD, COOP, PRIVATE }

    /** Stands for the name of the account that plays, so the entry fits every account. */
    static final String OWN = "{me}";
    static final String SILENT = "none";
    static final int COLOUR = 0xFFD75E;
    static final int MAX_TEXT = 40;

    ChatWord {
        text = text.strip();
        if (text.isEmpty()) throw new IllegalArgumentException("Type a word");
        if (text.length() > MAX_TEXT) throw new IllegalArgumentException("A word has at most " + MAX_TEXT + " characters");
        if (text.chars().anyMatch(Character::isISOControl)) throw new IllegalArgumentException("Use plain text");
        if (chats.isEmpty()) throw new IllegalArgumentException("Choose at least one chat");
        chats = Set.copyOf(chats);
        String wanted = sound;
        var choice = SoundChoice.parse(wanted).orElseThrow(() ->
                new IllegalArgumentException("No sound called \"" + wanted + "\". See /sbu sound"));
        // The word has a volume of its own.
        sound = new SoundChoice(choice.kind(), choice.name(), 1, 1).spec();
        rgb &= 0xFFFFFF;
        volume = Math.clamp(volume, 10, 100);
    }

    static ChatWord of(String text) {
        return new ChatWord(text, COLOUR, EnumSet.allOf(Chat.class), true, "ping", 100, true);
    }

    /** What to play, or empty for a silent word. */
    Optional<SoundChoice> choice() {
        return SoundChoice.parse(sound).filter(c -> c.kind() != SoundChoice.Kind.NONE)
                .map(c -> new SoundChoice(c.kind(), c.name(), volume / 100.0, 1));
    }

    boolean own() {
        return text.equals(OWN);
    }

    String name() {
        return own() ? "Your name" : text;
    }

    static Set<Chat> chats(String input) {
        var result = EnumSet.noneOf(Chat.class);
        for (String word : input.strip().toLowerCase(Locale.ROOT).split("[, ]+")) {
            switch (word) {
                case "", "all" -> result.addAll(EnumSet.allOf(Chat.class));
                case "public" -> result.add(Chat.PUBLIC);
                case "party" -> result.add(Chat.PARTY);
                case "guild", "officer" -> result.add(Chat.GUILD);
                case "co-op", "coop" -> result.add(Chat.COOP);
                case "private", "msg" -> result.add(Chat.PRIVATE);
                default -> throw new IllegalArgumentException("Use public, party, guild, co-op, private or all");
            }
        }
        return result;
    }

    String where() {
        return chats.size() == Chat.values().length ? "all" : chats.stream().sorted()
                .map(c -> c == Chat.COOP ? "co-op" : c.name().toLowerCase(Locale.ROOT)).collect(Collectors.joining(", "));
    }

    /** By the channel names of {@link ChatParts}. */
    boolean in(String channel) {
        return chats.contains(switch (channel) {
            case "Party" -> Chat.PARTY;
            case "Guild", "Officer" -> Chat.GUILD;
            case "Co-op" -> Chat.COOP;
            case "private" -> Chat.PRIVATE;
            default -> Chat.PUBLIC;
        });
    }
}
