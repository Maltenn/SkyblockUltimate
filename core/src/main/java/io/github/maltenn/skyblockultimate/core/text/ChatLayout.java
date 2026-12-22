package io.github.maltenn.skyblockultimate.core.text;

import io.github.maltenn.skyblockultimate.api.annotation.Internal;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter.Insert;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter.Range;
import java.util.ArrayList;
import java.util.List;

/** Index original runs once so arbitrary display order never requires rescanning segments. */
@Internal
public final class ChatLayout {
    private ChatLayout() {}

    public sealed interface Piece permits Text, Slice, Addition {}
    public record Text(String before, int styleOffset) implements Piece {}
    public record Slice(int index, int start, int end, int rgb, int colourOf) implements Piece {}
    public record Addition(Insert insert) implements Piece {}

    public static List<Piece> plan(List<String> segmentPlains, List<Range> layout,
                                   List<Insert> inserts, int expectedLength) {
        int[] starts = new int[segmentPlains.size() + 1];
        for (int i = 0; i < segmentPlains.size(); i++) {
            starts[i + 1] = starts[i] + segmentPlains.get(i).length();
        }
        if (starts[segmentPlains.size()] != expectedLength || expectedLength == 0) return List.of();
        if (layout.isEmpty()) layout = List.of(Range.keep(0, expectedLength));
        List<Piece> pieces = new ArrayList<>();
        // A leading mark must survive a layout that drops the entire channel prefix.
        if (!inserts.isEmpty() && inserts.getFirst().at() == 0 && layout.stream().noneMatch(r -> r.start() == 0)) {
            for (Insert insert : inserts) {
                if (insert.at() != 0) break;
                pieces.add(new Addition(insert));
            }
        }
        for (Range range : layout) {
            if (!range.before().isEmpty()) pieces.add(new Text(range.before(), range.start()));
            int cursor = range.start();
            if (range.end() > expectedLength) return List.of();
            int run = java.util.Arrays.binarySearch(starts, cursor);
            if (run < 0) run = -run - 2;
            while (starts[run + 1] == cursor) run++;
            // Inserts are sorted by the registry. Boundary inserts belong to the left.
            int next = 0;
            while (next < inserts.size() && cursor > 0 && inserts.get(next).at() <= cursor) next++;
            while (cursor < range.end()) {
                int end = Math.min(range.end(), starts[run + 1]);
                while (next < inserts.size() && inserts.get(next).at() <= end) {
                    Insert insert = inserts.get(next++);
                    if (cursor < insert.at()) pieces.add(slice(run, starts[run], cursor, insert.at(), range));
                    pieces.add(new Addition(insert));
                    cursor = insert.at();
                }
                if (cursor < end) pieces.add(slice(run, starts[run], cursor, end, range));
                cursor = end;
                run++;
            }
        }
        return pieces;
    }

    private static Slice slice(int run, int base, int start, int end, Range range) {
        return new Slice(run, start - base, end - base, range.rgb(), range.colourOf());
    }
}
