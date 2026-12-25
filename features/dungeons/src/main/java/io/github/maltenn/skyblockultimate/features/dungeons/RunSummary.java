package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/**
 * The run in one card once it is over: score, what it lacked for S+, the time against the best one, and the best chest as
 * soon as it is known. It takes the place of the score card's live rows.
 *
 * @param best the best time before this run, 0 for none
 * @param lag seconds lost to the server, 0 when none or unknown
 */
record RunSummary(String floor, long seconds, long score, String rank, boolean won, long best,
        List<DungeonScore.Loss> losses, double lag) {
    static final ValueKey<RunSummary> KEY = ValueKey.of("dungeon.run_summary", RunSummary.class);
    /** Losses named on the card; a third small one only adds noise. */
    private static final int NAMED = 2;
    /** Less than this is in every run. */
    private static final double LAG_SHOWN = 2;

    RunSummary {
        losses = List.copyOf(losses);
    }

    RunSummary victory() {
        return new RunSummary(floor, seconds, score, rank, true, best, losses, lag);
    }

    boolean improved() {
        return won && best > 0 && seconds > 0 && seconds < best;
    }

    private static String title(String what) {
        return what.substring(0, 1).toUpperCase(Locale.ROOT) + what.substring(1);
    }

    Element render(ValueReader values) {
        List<Element> rows = new ArrayList<>();
        rows.add(Ui.row("Score", score + " " + rank, rank.equals("S+") ? Tone.SUCCESS : Tone.NEUTRAL));
        if (!won) rows.add(Ui.row("Lost", "Boss not beaten", Tone.WARNING));
        else if (!rank.equals("S+") && !losses.isEmpty()) {
            rows.add(Ui.row("Lost", losses.stream().limit(NAMED).map(l -> title(l.what()) + " " + l.points())
                    .collect(Collectors.joining(" · "))));
        }
        if (won && best > 0 && seconds > 0) {
            long off = seconds - best;
            rows.add(improved() ? Ui.row("New best", DungeonRun.clock(-off) + " faster", Tone.SUCCESS)
                    : Ui.row("Best", DungeonRun.clock(best) + (off == 0 ? "" : " · +" + DungeonRun.clock(off))));
        }
        if (lag >= LAG_SHOWN) rows.add(Ui.row("Server lag", String.format(Locale.ROOT, "%.1fs lost", lag)));
        DungeonRun.ownSecrets(values).ifPresent(rows::add);
        values.get(ChestProfit.BEST).ifPresent(tier -> rows.add(Ui.row(tier + " chest",
                values.get(ChestProfit.BEST_PROFIT).map(p -> ChestProfitCard.number(p) + " profit").orElse("No price"), Tone.SUCCESS)));
        rows.addAll(NextFloor.rows(values));
        String name = floor.isEmpty() ? "Catacombs" : "Catacombs " + floor;
        return Ui.card(Ui.header(name, seconds > 0 ? Ui.value(DungeonRun.clock(seconds)) : Element.EMPTY), rows);
    }
}
