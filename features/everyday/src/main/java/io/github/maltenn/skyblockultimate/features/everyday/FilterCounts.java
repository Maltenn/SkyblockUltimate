package io.github.maltenn.skyblockultimate.features.everyday;

import java.util.HashMap;
import java.util.Map;

/** One activation, across islands. Only the scheduler consumes pending changes. */
final class FilterCounts {
    private final Map<String, Long> hidden = new HashMap<>();
    private long total;
    private String lastCategory;
    private String lastLine;
    private boolean dirty;

    void hide(String categoryId, String line) {
        hidden.merge(categoryId, 1L, Long::sum);
        total++;
        lastCategory = categoryId;
        int end = Math.min(120, line.length());
        if (end > 0 && Character.isHighSurrogate(line.charAt(end - 1))) end--;
        lastLine = line.substring(0, end);
        dirty = true;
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
