package io.github.maltenn.skyblockultimate.features.combat;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** A hint is a lower bound. Only a populated level menu can give an exact count. */
final class RewardBook {
    record Entry(int count, String source, boolean known) {
        String format() {
            return source + ":" + (known ? count : "?");
        }

        static Entry parse(String label) {
            if ("chat:?".equals(label)) return HINT;
            if ("menu:?".equals(label)) return ICON;
            if (label != null && label.length() == 6 && label.startsWith("menu:")) {
                int count = label.charAt(5) - '0';
                if (count >= 1 && count <= 9) return new Entry(count, "menu", true);
            }
            return EMPTY;
        }
    }

    record Change(SlayerLevels line, Entry before, Entry after) {
        boolean changed() { return !before.equals(after); }
        boolean opened() { return before.count == 0 && after.count > 0; }
        boolean cleared() { return before.count > 0 && after.count == 0; }
    }

    private static final Entry EMPTY = new Entry(0, "menu", true);
    private static final Entry HINT = new Entry(1, "chat", false);
    private static final Entry ICON = new Entry(1, "menu", false);
    private final Map<SlayerLevels, Entry> entries = new EnumMap<>(SlayerLevels.class);

    int pending() { return entries.size(); }
    List<SlayerLevels> lines() { return List.copyOf(entries.keySet()); }
    Entry get(SlayerLevels line) { return entries.getOrDefault(line, EMPTY); }

    Change hint(SlayerLevels line) {
        return put(line, entries.getOrDefault(line, HINT));
    }

    Change iconHint(SlayerLevels line) {
        return put(line, entries.getOrDefault(line, ICON));
    }

    Change levelUp(SlayerLevels line) {
        return menu(line, Math.max(0, get(line).count - 1));
    }

    Change menu(SlayerLevels line, int count) {
        return put(line, count == 0 ? EMPTY : new Entry(count, "menu", true));
    }

    // Before identification, hints set a floor, level-ups also reduce the saved count,
    // and any exact menu observation supersedes the saved count altogether.
    Change merge(SlayerLevels line, String label, int deductions) {
        Entry saved = Entry.parse(label);
        int remaining = saved.count - deductions;
        if (remaining < get(line).count || remaining <= 0 || saved.count > line.maxLevel()) {
            return put(line, get(line));
        }
        return saved.known ? menu(line, remaining) : put(line, entries.getOrDefault(line, saved));
    }

    private Change put(SlayerLevels line, Entry next) {
        var change = new Change(line, get(line), next);
        if (next.count == 0) entries.remove(line);
        else entries.put(line, next);
        return change;
    }
}
