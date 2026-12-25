package io.github.maltenn.skyblockultimate.features.garden;

import java.util.*;

final class LogbookBook {
    private final Map<Integer, LogbookRead> read = new TreeMap<>();
    private int pages;

    void add(LogbookRead page) {
        if (pages != page.pages()) read.clear();
        pages = page.pages();
        read.put(page.page(), page);
    }

    boolean complete() {
        return pages > 0 && read.size() == pages;
    }

    record Totals(long visited, long accepted, long open, List<String> never, int pagesRead, int pages, int entries, int charmed) {}

    Totals totals(Set<String> waiting, Set<String> charmed) {
        long visited = 0;
        long accepted = 0;
        long pending = 0;
        int entries = 0;
        int known = 0;
        List<String> never = new ArrayList<>();
        for (var page : read.values()) {
            for (var entry : page.entries()) {
                entries++;
                if (charmed.contains(entry.name())) known++;
                visited += entry.visited();
                accepted += entry.accepted();
                if (entry.accepted() == 0) never.add(entry.name());
                if (waiting.contains(entry.name())) pending++;
            }
        }
        return new Totals(visited, accepted, Math.max(0, visited - accepted - pending),
                List.copyOf(never), read.size(), pages, entries, known);
    }
}
