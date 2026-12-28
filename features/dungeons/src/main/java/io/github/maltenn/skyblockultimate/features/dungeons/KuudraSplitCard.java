package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.ui.*;
import java.util.*;

record KuudraSplitCard(int tier, SplitHud.Table table, long total, long pace, List<Double> ticks,
                       OptionalDouble lag, long sidebar) {
    static KuudraSplitCard preview() {
        return new KuudraSplitCard(5, new SplitHud.Table(List.of(
                new SplitHud.Row("Supplies", 31000, 30000, 31000, 30000),
                new SplitHud.Row("Build", 23200, 24000, 54200, 54000),
                new SplitHud.Row("Stun", 18200, 19000, 0, 73000),
                new SplitHud.Row("Damage", 0, 40000, 0, 113000),
                new SplitHud.Row("Lair", 0, 45000, 0, 165000)), 2, 158000),
                72400, 158200, List.of(30.3, 23.0), OptionalDouble.of(1.2), 72);
    }

    long best() { return table.rows().getLast().bestTotal(); }

    boolean improved() { return best() > total; }

    int phaseBests() {
        int count = 0;
        for (var row : table.rows()) {
            if (row.time() > 0 && row.time() < row.best()) count++;
        }
        return count;
    }

    static String clock(long millis) {
        return SkyblockCalendar.precise(millis);
    }

    private static String shortTime(long millis) {
        return millis <= 0 ? "–" : SkyblockCalendar.countdown(millis / 1000);
    }

    static String difference(long time, long best, boolean precise) {
        if (best == 0) return "first";
        return SplitTime.signed(time - best, precise, "−");
    }

    private Element result() {
        SplitHud.Row worst = null;
        long loss = 0;
        for (var row : table.rows()) {
            if (row.best() > 0 && row.time() - row.best() > loss) {
                loss = row.time() - row.best();
                worst = row;
            }
        }
        if (worst != null) return Ui.row(worst.name(), difference(worst.time(), worst.best(), true) + "s vs best", Tone.DANGER);
        return Ui.row("New phase bests", Integer.toString(phaseBests()));
    }

    private Element phase(int i, boolean live, boolean all) {
        var row = table.rows().get(i);
        Element time = Ui.value(!live && row.time() == 0 ? "–" : SplitTime.seconds(row.time(), !live) + "s");
        Element toBest = row.best() == 0 || !live && row.time() == 0 ? Ui.value("–")
                : Ui.value(difference(row.time(), row.best(), true) + "s",
                        row.time() == row.best() ? Tone.NEUTRAL : row.time() < row.best() ? Tone.SUCCESS : Tone.DANGER);
        if (!all || !inTicks()) return Ui.columns(row.name(), time, toBest);
        boolean known = !live && i < ticks.size() && ticks.get(i) >= 0;
        return Ui.columns(row.name(), time, Ui.value(known ? String.format(Locale.ROOT, "%.2fs", ticks.get(i)) : "–"), toBest);
    }

    private boolean inTicks() {
        return ticks.stream().anyMatch(t -> t >= 0);
    }

    Element render(boolean expanded) {
        boolean done = table.current() == table.rows().size();
        Element trailing = done && improved()
                ? Element.row(4, Ui.value(clock(total), Tone.SUCCESS), Ui.chip("New best", Tone.SUCCESS))
                : Ui.value(clock(total));
        List<Element> rows = new ArrayList<>();
        if (expanded) rows.add(inTicks() ? Ui.columnNames("time", "in ticks", "to best") : Ui.columnNames("time", "to best"));
        rows.add(done ? result() : phase(table.current(), true, expanded));
        if (expanded) {
            for (int i = 0; i < table.current(); i++) rows.add(phase(i, false, true));
            if (!done) rows.add(Ui.row("Pace", shortTime(pace) + " · best " + shortTime(best())));
            rows.add(Ui.row("Sum of best", shortTime(table.sum())));
            lag.ifPresent(s -> rows.add(Ui.row("Lost to lag", String.format(Locale.ROOT, "%.1fs", s))));
            if (sidebar >= 0) rows.add(Ui.row("Hypixel time", SkyblockCalendar.countdown(sidebar)));
        }
        return Ui.card(Ui.header(done ? "T" + tier + " done" : "Kuudra T" + tier + " run", trailing), rows);
    }
}
