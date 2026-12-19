package io.github.maltenn.skyblockultimate.features.dungeons;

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
        long tenths = Math.round(millis / 100.0);
        return String.format(Locale.ROOT, "%d:%02d.%d", tenths / 600, tenths / 10 % 60, tenths % 10);
    }

    private static String shortTime(long millis) {
        return millis <= 0 ? "–" : String.format(Locale.ROOT, "%d:%02d", millis / 60000, millis / 1000 % 60);
    }

    static String difference(long time, long best, boolean precise) {
        if (best == 0) return "first";
        return String.format(Locale.ROOT, precise ? "%+.2f" : "%+.1f", (time - best) / 1000.0)
                .replace('-', '−');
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

    private Element phase(int i, boolean live) {
        var row = table.rows().get(i);
        if (!live && row.time() == 0) return Ui.row(row.name(), "–");
        String time = String.format(Locale.ROOT, live ? "%.1fs" : "%.2fs", row.time() / 1000.0);
        if (!live && i < ticks.size() && ticks.get(i) >= 0) {
            time += String.format(Locale.ROOT, " · %.2fs ticks", ticks.get(i));
        }
        if (row.best() == 0) return Ui.row(row.name(), time);
        return Ui.row(row.name() + " " + time, difference(row.time(), row.best(), true) + "s vs best",
                row.time() == row.best() ? Tone.NEUTRAL : row.time() < row.best() ? Tone.SUCCESS : Tone.DANGER);
    }

    Element render(boolean expanded) {
        boolean done = table.current() == table.rows().size();
        Element trailing = done && improved()
                ? Element.row(4, Ui.value(clock(total), Tone.SUCCESS), Ui.chip("New best", Tone.SUCCESS))
                : Ui.value(clock(total));
        List<Element> rows = new ArrayList<>();
        rows.add(done ? result() : phase(table.current(), true));
        if (expanded) {
            for (int i = 0; i < table.current(); i++) rows.add(phase(i, false));
            if (!done) rows.add(Ui.row("Pace", shortTime(pace) + " · best " + shortTime(best())));
            rows.add(Ui.row("Sum of best", shortTime(table.sum())));
            lag.ifPresent(s -> rows.add(Ui.row("Lost to lag", String.format(Locale.ROOT, "%.1fs", s))));
            if (sidebar >= 0) rows.add(Ui.row("Hypixel time", sidebar / 60 + "m " + sidebar % 60 + "s"));
        }
        return Ui.card(Ui.header(done ? "T" + tier + " done" : "Kuudra T" + tier, trailing), rows);
    }
}
