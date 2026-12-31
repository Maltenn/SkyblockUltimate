package io.github.maltenn.skyblockultimate.core.alert;

import java.util.ArrayDeque;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.LongSupplier;

/**
 * What the mod told the player lately and which feature said it, for {@code /sbu note}: a banner,
 * line or sound is usually gone by the time someone writes down that it should not have come up.
 */
public final class AlertLog {
    private static final int LIMIT = 120;

    /**
     * @param feature the feature's id, or empty when the mod itself spoke
     * @param kind banner, line, card, notice, chat or sound
     */
    public record Entry(long atMillis, String feature, String kind, String text) {
    }

    private final ArrayDeque<Entry> entries = new ArrayDeque<>();
    private final LongSupplier millis;
    private Consumer<Entry> listener = entry -> {
    };

    AlertLog(LongSupplier millis) {
        this.millis = millis;
    }

    void add(String feature, String kind, String text) {
        Entry last = entries.peekLast();
        if (last != null && last.feature().equals(feature) && last.kind().equals(kind) && last.text().equals(text)) {
            entries.removeLast(); // said again: one entry, at its newest time
        }
        Entry entry = new Entry(millis.getAsLong(), feature, kind, text);
        entries.addLast(entry);
        listener.accept(entry);
        if (entries.size() > LIMIT) {
            entries.removeFirst();
        }
    }

    /** Tells tests of every single call, also when the same words are said again. */
    public void listen(Consumer<Entry> next) {
        listener = listener.andThen(next);
    }

    /** The entries at or after a time, newest first. */
    public List<Entry> since(long atMillis) {
        return entries.reversed().stream().takeWhile(e -> e.atMillis() >= atMillis).toList();
    }
}
