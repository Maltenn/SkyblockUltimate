package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.ui.*;
import java.util.*;

final class DojoMenuCard {
    static String total(DojoBook book) {
        long total = book.total();
        var belt = DojoRanks.belt(total);
        return String.format(Locale.US, "Total %,d · %s belt", total, belt.name())
                + (belt.remaining() == 0 ? "" : String.format(Locale.US, " · %,d to %s", belt.remaining(), belt.next()));
    }

    static Element rows(Map<DojoTest, Long> scores) {
        return rows(scores, Map.of(), "not seen yet");
    }

    private static Element rows(Map<DojoTest, Long> scores, Map<DojoTest, String> ranks, String none) {
        var rows = new ArrayList<Element>();
        for (var test : DojoTest.values()) {
            Long score = scores.get(test);
            String rank = score == null ? none : ranks.getOrDefault(test, DojoRanks.rank(score).name()) + " " + score;
            rows.add(Ui.line(test + " " + rank));
        }
        return Element.column(Ui.ROW_GAP, rows);
    }

    static Element panel(DojoBook book) {
        String gain = DojoRanks.gain(book.menu);
        return Ui.card("Dojo", rows(book.menu, book.displayedRanks, "no score"), Ui.line(total(book)),
                gain.isEmpty() || book.total() >= 7000 ? Element.EMPTY : Ui.line("Best gain: " + gain));
    }

    private DojoMenuCard() {}
}
