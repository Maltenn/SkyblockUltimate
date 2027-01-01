package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.text.Plural;
import io.github.maltenn.skyblockultimate.api.ui.*;
import java.util.*;

final class DojoCard {
    /** During a test the scoreboard says its points, time and difficulty, so the card says what they are worth. */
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
            rows.add(Ui.row("Rank", rank.remaining() > 0 ? rank.name() + " · " + rank.remaining() + " " + Plural.of(rank.remaining(), "point") + " to " + rank.next() : rank.name()));
        }
        if (quest != null) {
            long target = DojoRanks.RANKS.indexOf(quest) * 200L;
            rows.add(Ui.row("Quest", "Rank " + quest + " at " + target,
                    score != null && score >= target ? Tone.SUCCESS : Tone.NEUTRAL));
        }
        Long prior = book.best.get(run.test);
        if (prior != null) rows.add(Ui.row("Best points", prior + " · rank " + DojoRanks.rank(prior).name()));
        if (guide != null) rows.add(Ui.line(guide));
        var details = new ArrayList<Element>();
        if (!book.best.isEmpty()) details.add(DojoMenuCard.rows(book.best));
        if (book.known) details.addAll(DojoMenuCard.total(book));
        return Ui.card(run.test.name(), Element.column(Ui.ROW_GAP, rows), Element.column(Ui.ROW_GAP, details));
    }

    static Element preview() {
        return Ui.card("Mastery", Ui.row("Rank", "C · 10 points to B"));
    }

    private DojoCard() {}
}
