package io.github.maltenn.skyblockultimate.domain.chat;

import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/** What the player typed while searching the chat: a line is found when it holds every word, in any order. */
public record ChatSearch(List<String> words) {
    private static final Pattern CODES = Pattern.compile("§.");
    private static final Pattern SPACE = Pattern.compile("\\s+");

    public static ChatSearch of(String typed) {
        String text = typed.strip().toLowerCase(Locale.ROOT);
        return new ChatSearch(text.isEmpty() ? List.of() : List.of(SPACE.split(text)));
    }

    /** Nothing typed yet: the chat stays as it is. */
    public boolean empty() {
        return words.isEmpty();
    }

    public boolean finds(String line) {
        String text = CODES.matcher(line).replaceAll("").toLowerCase(Locale.ROOT);
        for (String word : words) {
            if (!text.contains(word)) return false;
        }
        return true;
    }
}
