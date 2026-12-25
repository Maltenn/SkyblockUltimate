package io.github.maltenn.skyblockultimate.core.chat;

import java.util.Locale;
import java.util.Objects;

/**
 * One chat line in the search.
 *
 * @param source what the platform finds the line by, null for a hidden one
 * @param when its time, as the row shows it
 * @param channel who could read it, such as "Party"; one of {@link ChatSearchPage#CHANNELS}
 * @param sender the player who wrote it, or empty
 * @param hidden who hid it, or null for a line of the chat
 */
public record ChatLine(Object source, String when, String text, String channel, String sender, Hidden hidden) {
    /**
     * @param by the feature that hid the line, by its name in the settings
     * @param kind what kind of line it hides, or empty when the feature does not say
     * @param showAgain shows this kind from now on, or null when only the feature's settings can
     */
    public record Hidden(String by, String kind, Runnable showAgain, Runnable settings) {
        String name() {
            return kind.isEmpty() || kind.equals(by) ? by : by + " · " + kind;
        }
    }

    public ChatLine {
        Objects.requireNonNull(when);
        Objects.requireNonNull(channel);
        Objects.requireNonNull(sender);
        // A message of several rows is one line here.
        text = text.strip().replaceAll("\\s*\\n\\s*", " ");
    }

    /** What the player typed: every word must be in the line, and {@code from:name} in its sender. */
    record Query(String[] words, String from) {
        static Query parse(String typed) {
            var words = new java.util.ArrayList<String>();
            String from = "";
            for (String word : typed.toLowerCase(Locale.ROOT).strip().split("\\s+")) {
                if (word.startsWith("from:")) from = word.substring(5);
                else if (!word.isEmpty()) words.add(word);
            }
            return new Query(words.toArray(String[]::new), from);
        }

        boolean matches(ChatLine line) {
            if (!from.isEmpty() && !line.sender().toLowerCase(Locale.ROOT).contains(from)) return false;
            if (words.length == 0) return true;
            String text = line.text().toLowerCase(Locale.ROOT);
            for (String word : words) {
                if (!text.contains(word)) return false;
            }
            return true;
        }
    }
}
