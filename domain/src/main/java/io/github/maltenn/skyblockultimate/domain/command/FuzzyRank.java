package io.github.maltenn.skyblockultimate.domain.command;

import java.util.Arrays;
import java.util.Locale;

/** One query. Candidate keys are folded once when the index is built. */
final class FuzzyRank {
    private final String query;
    private final String[] words;
    private final boolean fuzzy;

    FuzzyRank(String prefix, boolean fuzzy) {
        query = fold(prefix);
        words = query.strip().split(" +");
        this.fuzzy = fuzzy;
    }

    record Key(String text, int[] starts) {}

    static Key key(String value) {
        String text = fold(value);
        int[] starts = new int[text.length()];
        int count = 0;
        for (int i = 0; i < text.length(); i++) {
            if (i == 0 || !Character.isLetterOrDigit(text.charAt(i - 1))) starts[count++] = i;
        }
        return new Key(text, Arrays.copyOf(starts, count));
    }

    private static String fold(String text) {
        return text.toLowerCase(Locale.ROOT).replace('_', ' ');
    }

    int score(Key candidate) {
        String key = candidate.text;
        if (key.startsWith(query)) return key.length() == query.length() ? 5 : 4;
        if (!fuzzy || query.isBlank()) return 0;
        int word = 0;
        for (int i : candidate.starts) {
            if (key.startsWith(words[word], i) && ++word == words.length) return 3;
        }
        if (key.contains(query)) return 2;
        if (query.length() < 3) return 0;
        int index = -1;
        for (int i = 0; i < query.length(); i++) {
            char ch = query.charAt(i);
            if (ch != ' ' && (index = key.indexOf(ch, index + 1)) < 0) return 0;
        }
        return 1;
    }
}
