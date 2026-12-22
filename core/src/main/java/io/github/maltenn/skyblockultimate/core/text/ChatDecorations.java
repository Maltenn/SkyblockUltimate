package io.github.maltenn.skyblockultimate.core.text;

import io.github.maltenn.skyblockultimate.api.text.ChatFilter.*;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/** Shared validation and stable merge in source offsets. Created only on the first edit. */
final class ChatDecorations {
    private final List<Insert> inserts = new ArrayList<>();
    private List<Range> layout = List.of();

    boolean layout(List<Range> ranges, int length) {
        if (!layout.isEmpty() || !valid(ranges, length)) return false;
        layout = ranges;
        return true;
    }

    boolean insert(Insert insert, int length) {
        if (insert.at() < 0 || insert.at() > length) return false;
        int remaining = 32;
        for (var span : insert.spans()) {
            remaining -= span.text().length();
            if (remaining < 0) return false;
        }
        inserts.add(insert);
        return true;
    }

    Decision result() {
        if (inserts.isEmpty() && layout.isEmpty()) return Decision.KEEP;
        inserts.sort(Comparator.comparingInt(Insert::at));
        return new Decision(false, Optional.empty(), List.of(), Optional.empty(), inserts, layout);
    }

    private static boolean valid(List<Range> ranges, int length) {
        if (ranges.size() > 24) return false;
        for (int i = 0; i < ranges.size(); i++) {
            Range range = ranges.get(i);
            if (range.end() > length || range.colourOf() >= length) return false;
            for (int j = 0; j < i; j++) {
                Range other = ranges.get(j);
                if (range.start() < other.end() && other.start() < range.end()) return false;
            }
        }
        return true;
    }
}
