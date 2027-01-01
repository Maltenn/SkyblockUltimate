package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.text.Plural;
import io.github.maltenn.skyblockultimate.api.ui.*;
import java.util.*;

final class DojoMenuCard {
    static List<Element> total(DojoBook book) {
        long total = book.total();
        var belt = DojoRanks.belt(total);
        var points = Ui.row("Total points", SlayerTracker.grouped(total) + " · " + belt.name() + " belt");
        return belt.remaining() == 0 ? List.of(points) : List.of(points,
                Ui.row("To " + belt.next() + " belt", SlayerTracker.grouped(belt.remaining()) + " " + Plural.of(belt.remaining(), "point")));
    }

    static Element rows(Map<DojoTest, Long> scores) {
        return rows(scores, Map.of(), "Not seen yet");
    }

    private static Element rows(Map<DojoTest, Long> scores, Map<DojoTest, String> ranks, String none) {
        var rows = new ArrayList<Element>();
        for (var test : DojoTest.values()) {
            Long score = scores.get(test);
            rows.add(Ui.row(test.name(), score == null ? none
                    : SlayerTracker.grouped(score) + " · rank " + ranks.getOrDefault(test, DojoRanks.rank(score).name())));
        }
        return Element.column(Ui.ROW_GAP, rows);
    }

    static Element panel(DojoBook book) {
        String gain = DojoRanks.gain(book.menu);
        return Ui.card("Dojo", rows(book.menu, book.displayedRanks, "Not done"), Element.column(Ui.ROW_GAP, total(book)),
                gain.isEmpty() || book.total() >= 7000 ? Element.EMPTY : Ui.row("Best gain", gain));
    }

    private DojoMenuCard() {}
}
