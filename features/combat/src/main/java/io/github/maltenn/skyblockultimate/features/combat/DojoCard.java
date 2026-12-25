package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.ui.*;
import java.util.*;

final class DojoCard {
    static Element render(DojoRun run, DojoBook book, String quest, String guide, boolean best) {
        var rows = new ArrayList<Element>();
        Long score = run.points;
        if (!run.active()) {
            rows.add(Ui.line(run.test + (score == null ? "" : " · rank " + DojoRanks.rank(score).name()
                    + " · " + score + " points")));
            rows.add(Ui.line(run.result.equals("failed") ? "Failed" : "Completed"));
            if (best) rows.add(Ui.value("New best", Tone.SUCCESS));
            return Ui.card(Element.column(Ui.ROW_GAP, rows));
        }
        if (score != null) {
            var rank = DojoRanks.rank(score);
            rows.add(Ui.line("Points " + score + " · rank " + rank.name()
                    + (rank.remaining() == 0 ? "" : " · " + rank.remaining() + " to " + rank.next())));
        }
        if (run.time != null) rows.add(Ui.line("Time " + run.time));
        if (quest != null) {
            long target = DojoRanks.RANKS.indexOf(quest) * 200L;
            rows.add(Ui.value("Quest: rank " + quest + " (" + target + ")",
                    score != null && score >= target ? Tone.SUCCESS : Tone.NEUTRAL));
        }
        Long prior = book.best.get(run.test);
        if (prior != null) rows.add(Ui.line("Best " + prior + " (rank " + DojoRanks.rank(prior).name() + ")"));
        if (guide != null) rows.add(Ui.line(guide));
        var details = new ArrayList<Element>();
        if (run.difficulty != null) details.add(Ui.line(run.difficulty));
        if (run.gain != null) details.add(Ui.line("Last gain " + run.gain));
        details.add(DojoMenuCard.rows(book.best));
        if (book.known) details.add(Ui.line(DojoMenuCard.total(book)));
        return Ui.card(run.test.name(), Element.column(Ui.ROW_GAP, rows), Element.column(Ui.ROW_GAP, details));
    }

    private DojoCard() {}
}
