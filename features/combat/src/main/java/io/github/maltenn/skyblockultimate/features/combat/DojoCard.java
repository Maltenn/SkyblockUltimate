package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.ui.*;
import java.util.*;

final class DojoCard {
    static Element render(DojoRun run, DojoBook book, String quest, String guide, boolean best) {
        var rows = new ArrayList<Element>();
        Long score = run.points;
        if (!run.active()) {
            boolean failed = run.result.equals("failed");
            if (score != null) rows.add(Ui.row("Points", score + " · rank " + DojoRanks.rank(score).name()));
            if (best) rows.add(Ui.chip("New best", Tone.SUCCESS));
            return Ui.card(Ui.header(run.test.name(), Ui.value(failed ? "Failed" : "Completed",
                    failed ? Tone.DANGER : Tone.SUCCESS)), rows);
        }
        if (score != null) {
            var rank = DojoRanks.rank(score);
            rows.add(Ui.row("Points", score + " · rank " + rank.name()));
            if (rank.remaining() > 0) rows.add(Ui.row("To rank " + rank.next(), rank.remaining() + " points"));
        }
        if (run.time != null) rows.add(Ui.row("Time", run.time));
        if (quest != null) {
            long target = DojoRanks.RANKS.indexOf(quest) * 200L;
            rows.add(Ui.row("Quest", "Rank " + quest + " at " + target,
                    score != null && score >= target ? Tone.SUCCESS : Tone.NEUTRAL));
        }
        Long prior = book.best.get(run.test);
        if (prior != null) rows.add(Ui.row("Best points", prior + " · rank " + DojoRanks.rank(prior).name()));
        if (guide != null) rows.add(Ui.line(guide));
        var details = new ArrayList<Element>();
        if (run.difficulty != null) details.add(Ui.line(run.difficulty));
        if (run.gain != null) details.add(Ui.row("Last points", run.gain));
        details.add(DojoMenuCard.rows(book.best));
        if (book.known) details.addAll(DojoMenuCard.total(book));
        return Ui.card(run.test.name(), Element.column(Ui.ROW_GAP, rows), Element.column(Ui.ROW_GAP, details));
    }

    static Element preview() {
        return Ui.card("Mastery", Ui.row("Points", "590 · rank C"), Ui.row("To rank B", "10 points"));
    }

    private DojoCard() {}
}
