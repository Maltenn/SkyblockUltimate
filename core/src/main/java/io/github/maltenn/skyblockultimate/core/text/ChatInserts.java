package io.github.maltenn.skyblockultimate.core.text;

import io.github.maltenn.skyblockultimate.api.annotation.Internal;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter.Insert;
import java.util.ArrayList;
import java.util.List;

/** Splits original segments in one pass over the registry's ordered inserts. */
@Internal
public final class ChatInserts {
    private ChatInserts() {}

    public sealed interface Piece permits Slice, Addition {}
    public record Slice(int index, int start, int end) implements Piece {}
    public record Addition(Insert insert) implements Piece {}

    public static List<Piece> plan(List<String> segmentPlains, List<Insert> inserts) {
        return plan(segmentPlains, inserts, segmentPlains.stream().mapToInt(String::length).sum());
    }

    public static List<Piece> plan(List<String> segmentPlains, List<Insert> inserts, int expectedLength) {
        List<Piece> pieces = new ArrayList<>();
        int base = 0;
        int next = 0;
        for (int i = 0; i < segmentPlains.size(); i++) {
            int length = segmentPlains.get(i).length();
            int start = 0;
            while (next < inserts.size() && inserts.get(next).at() <= base + length) {
                Insert insert = inserts.get(next++);
                int cut = insert.at() - base;
                if (cut < start) return List.of();
                if (cut > start) pieces.add(new Slice(i, start, cut));
                pieces.add(new Addition(insert));
                start = cut;
            }
            if (start < length) pieces.add(new Slice(i, start, length));
            base += length;
        }
        return base == expectedLength && next == inserts.size() ? pieces : List.of();
    }
}
