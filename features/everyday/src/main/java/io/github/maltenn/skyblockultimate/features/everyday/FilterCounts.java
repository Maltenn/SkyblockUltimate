package io.github.maltenn.skyblockultimate.features.everyday;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** One activation, across islands. Only the scheduler consumes pending changes. */
final class FilterCounts {
    static final int SHOWN = 12;
    private static final int KEPT = 200;

    record Hidden(String category, String text) {}

    private final Deque<Hidden> recent = new ArrayDeque<>();
    private final Map<String, Long> hidden = new HashMap<>();
    private long total;
    private String lastCategory;
    private String lastLine;
    private boolean dirty;

    void hide(String categoryId, String line) {
        hidden.merge(categoryId, 1L, Long::sum);
        total++;
        dirty = true;
        lastCategory = categoryId;
        int end = Math.min(120, line.length());
        if (end > 0 && Character.isHighSurrogate(line.charAt(end - 1))) end--;
        lastLine = line.substring(0, end);
        if (line.isBlank()) return;
        if (recent.size() == KEPT) recent.removeFirst();
        recent.addLast(new Hidden(categoryId, line.strip()));
    }

    /** The newest ones that hold the text, or whose kind does, oldest first. */
    List<Hidden> recent(String search) {
        String part = search.strip().toLowerCase(Locale.ROOT);
        var found = new ArrayDeque<Hidden>();
        for (var all = recent.descendingIterator(); all.hasNext() && found.size() < SHOWN; ) {
            var line = all.next();
            if (line.text().toLowerCase(Locale.ROOT).contains(part) || line.category().replace('_', ' ').contains(part)) found.addFirst(line);
        }
        return List.copyOf(found);
    }

    long hidden(String id) {
        return hidden.getOrDefault(id, 0L);
    }

    long total() {
        return total;
    }

    String lastCategory() {
        return lastCategory;
    }

    String lastLine() {
        return lastLine;
    }

    boolean takeDirty() {
        boolean changed = dirty;
        dirty = false;
        return changed;
    }
}
