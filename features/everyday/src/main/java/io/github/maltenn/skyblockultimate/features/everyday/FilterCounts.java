package io.github.maltenn.skyblockultimate.features.everyday;

import java.util.HashMap;
import java.util.Map;

/** One session: every warp starts the filter again, and the counts go on. Only the scheduler consumes pending changes. */
final class FilterCounts {
    private final Map<String, Long> hidden = new HashMap<>();
    private long total;
    private String lastCategory;
    private String lastLine;
    private String lastRoute;
    private long routed;
    private boolean dirty;

    void hide(String categoryId, String line) {
        hidden.merge(categoryId, 1L, Long::sum);
        total++;
        dirty = true;
        lastCategory = categoryId;
        int end = Math.min(120, line.length());
        if (end > 0 && Character.isHighSurrogate(line.charAt(end - 1))) end--;
        lastLine = line.substring(0, end);
    }

    /** After {@link #hide}, for a line that goes somewhere else. */
    void route(String destination) {
        routed++;
        lastRoute = destination;
    }

    /** The values are gone after a warp: publish them again. */
    void again() {
        dirty = total > 0;
    }

    long routed() {
        return routed;
    }

    String lastRoute() {
        return lastRoute;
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
