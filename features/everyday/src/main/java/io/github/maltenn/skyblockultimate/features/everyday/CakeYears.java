package io.github.maltenn.skyblockultimate.features.everyday;

import java.util.*;

record CakeYears(SortedSet<Integer> years) {
    static final int MAX = 10_000;
    static final CakeYears EMPTY = new CakeYears(new TreeSet<>());

    CakeYears {
        years = Collections.unmodifiableSortedSet(new TreeSet<>(years.subSet(1, MAX + 1)));
    }

    static CakeYears decode(String text) {
        if (text == null || text.isEmpty()) return EMPTY;
        var result = new TreeSet<Integer>();
        for (String part : text.split(",")) {
            int dash = part.indexOf('-');
            try {
                int start = Integer.parseInt(dash < 0 ? part : part.substring(0, dash));
                int end = dash < 0 ? start : Integer.parseInt(part.substring(dash + 1));
                if (start > 0) {
                    for (int i = start; i <= Math.min(MAX, end); i++) result.add(i);
                }
            } catch (NumberFormatException ignored) {
                // A damaged range does not invalidate the other saved years.
            }
            if (result.size() == MAX) break;
        }
        return new CakeYears(result);
    }

    String encode() {
        return render(MAX, "-", ",");
    }

    String ranges(int limit) {
        return render(limit, "\u2013", ", ");
    }

    private String render(int limit, String dash, String separator) {
        var parts = new StringJoiner(separator);
        int start = 0, end = 0, count = 0;
        for (int year : years) {
            if (start == 0 || year != end + 1) {
                if (start != 0 && ++count <= limit) parts.add(range(start, end, dash));
                start = year;
            }
            end = year;
        }
        if (start != 0 && ++count <= limit) parts.add(range(start, end, dash));
        return count <= limit ? parts.toString() : parts + " +" + (count - limit) + " more";
    }

    private static String range(int start, int end, String dash) {
        return start == end ? Integer.toString(start) : start + dash + end;
    }

    CakeYears minus(CakeYears other) {
        var result = new TreeSet<>(years);
        result.removeAll(other.years);
        return new CakeYears(result);
    }

    int size() {
        return years.size();
    }
}
