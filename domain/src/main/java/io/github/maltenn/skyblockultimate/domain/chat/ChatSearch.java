package io.github.maltenn.skyblockultimate.domain.chat;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;
import java.util.regex.Pattern;

/**
 * What the player typed while searching the chat: a line is found when it holds every word, in any order.
 *
 * @param from part of the sender's name, from {@code from:name}, or empty
 */
public record ChatSearch(List<String> words, String from) {
    private static final String FROM = "from:";
    private static final Pattern CODES = Pattern.compile("§.");
    private static final Pattern SPACE = Pattern.compile("\\s+");

    /** Characters {@code from} until {@code to} of a line. */
    public record Hit(int from, int to) {}

    public static ChatSearch of(String typed) {
        var words = new ArrayList<String>();
        String from = "";
        for (String word : SPACE.split(typed.strip().toLowerCase(Locale.ROOT))) {
            if (word.startsWith(FROM)) from = word.substring(FROM.length());
            else if (!word.isEmpty()) words.add(word);
        }
        return new ChatSearch(List.copyOf(words), from);
    }

    /** Nothing to look for yet: the chat stays as it is. */
    public boolean empty() {
        return words.isEmpty() && from.isEmpty();
    }

    /** @param sender who wrote the line, or empty; asked only when the search names someone */
    public boolean finds(String line, Supplier<String> sender) {
        String text = CODES.matcher(line).replaceAll("").toLowerCase(Locale.ROOT);
        for (String word : words) {
            if (!text.contains(word)) return false;
        }
        return from.isEmpty() || sender.get().toLowerCase(Locale.ROOT).contains(from);
    }

    /** Where the words stand in a line without colour codes, in order and never overlapping. */
    public List<Hit> hits(String line) {
        var all = new ArrayList<Hit>();
        for (String word : words) {
            for (int at = 0; at + word.length() <= line.length(); at++) {
                if (line.regionMatches(true, at, word, 0, word.length())) all.add(new Hit(at, at + word.length()));
            }
        }
        all.sort(Comparator.comparingInt(Hit::from));
        var merged = new ArrayList<Hit>();
        for (Hit hit : all) {
            Hit last = merged.isEmpty() ? null : merged.getLast();
            if (last == null || hit.from > last.to) merged.add(hit);
            else merged.set(merged.size() - 1, new Hit(last.from, Math.max(last.to, hit.to)));
        }
        return merged;
    }
}
