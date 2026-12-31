package io.github.maltenn.skyblockultimate.core.alert;

import io.github.maltenn.skyblockultimate.api.text.ChatSenderPatterns;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.function.LongSupplier;
import java.util.regex.Pattern;

/**
 * What the player could just read in chat, so that news which goes there too is not said twice: "Outbid on
 * Hyperion" right under Hypixel's own line about it. Remembering a line costs next to nothing; the words are
 * compared only when there is news.
 */
final class ToldInChat {
    private static final Pattern NOT_LETTERS = Pattern.compile("[^\\p{L}]+");
    /** News comes from a line at once, or a few ticks later. */
    private static final long JUST_NOW = 1_500_000_000L;
    /** A line that said all of it still stands at the bottom of the chat, also for a reminder that waited a little. */
    private static final long STILL_THERE = 6_000_000_000L;
    /** The same news again, such as the count of a stack that goes on falling. */
    private static final long AGAIN = 5_000_000_000L;
    private static final int LINES = 12;
    private static final int LEAST_LETTERS = 3;

    private enum From { SERVER, OWN, NEWS }

    private record Line(From from, String feature, String text, long at) {
    }

    private final ArrayDeque<Line> lines = new ArrayDeque<>(LINES);
    private final LongSupplier nanos;

    ToldInChat() {
        this(System::nanoTime);
    }

    ToldInChat(LongSupplier nanos) {
        this.nanos = nanos;
    }

    void server(String text) {
        add(new Line(From.SERVER, "", text, nanos.getAsLong()));
    }

    void own(String feature, String text) {
        add(new Line(From.OWN, feature, text, nanos.getAsLong()));
    }

    private void add(Line line) {
        if (lines.size() == LINES) {
            lines.removeFirst();
        }
        lines.addLast(line);
    }

    /** Whether this is news to someone who reads chat; it then counts as told. */
    boolean news(String feature, String text) {
        long now = nanos.getAsLong();
        int split = text.indexOf(" · ");
        Set<String> about = words(split < 0 ? text : text.substring(0, split));
        for (Line line : lines) {
            long age = now - line.at();
            boolean said = switch (line.from()) {
                case NEWS -> age < AGAIN && line.feature().equals(feature) && words(line.text()).equals(words(text));
                // A line of the feature itself: one word in common is enough to know it is about the same thing.
                case OWN -> age < JUST_NOW && line.feature().equals(feature) && shared(about, line) > 0;
                case SERVER -> age < STILL_THERE && !about.isEmpty()
                        && (age < JUST_NOW ? shared(about, line) * 2 > about.size()
                        // What another player wrote is the news itself (a shared Inquisitor), or it has nothing to do with it.
                        : shared(about, line) == about.size() && ChatSenderPatterns.sender(line.text()) == null);
            };
            if (said) {
                return false;
            }
        }
        add(new Line(From.NEWS, feature, text, now));
        return true;
    }

    private static int shared(Set<String> about, Line line) {
        Set<String> both = words(line.text());
        both.retainAll(about);
        return both.size();
    }

    private static Set<String> words(String text) {
        Set<String> out = new HashSet<>();
        for (String word : NOT_LETTERS.split(text.toLowerCase(Locale.ROOT))) {
            if (word.length() >= LEAST_LETTERS) {
                out.add(word);
            }
        }
        return out;
    }
}
