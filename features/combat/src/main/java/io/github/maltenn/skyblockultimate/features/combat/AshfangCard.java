package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import java.util.ArrayList;
import java.util.Locale;
import java.util.StringJoiner;

record AshfangCard(long hp, long max, long seconds, long recallMs, long frozenMs,
                   long souls, long delivered, long followers, long underlings, long acolytes,
                   long dps, long ttk, long deaths, double hourly, String recap) {
    static final AshfangCard PREVIEW = new AshfangCard(32_100_000, 50_000_000, 72, 12_300, 2100,
            2, 3, 2, 1, 1, 800_000, 40, 0, 12, null);

    static String duration(long seconds) {
        return String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60);
    }

    /** One decimal, and none when it is a zero: "800k", "32.1M". */
    private static String shortened(double value) {
        String text = decimal(value);
        return text.endsWith(".0") ? text.substring(0, text.length() - 2) : text;
    }

    private static String decimal(double value) { return String.format(Locale.ROOT, "%.1f", value); }

    private static String amount(long n) {
        if (n >= 1_000_000) return shortened(n / 1e6) + "M";
        return n >= 1000 ? shortened(n / 1e3) + "k" : Long.toString(n);
    }

    static Element content(ValueReader reader) {
        return reader.get(Ashfang.CARD).map(AshfangCard::render).orElse(Element.EMPTY);
    }

    private Element render() {
        if (recap != null) return Ui.card(Ui.row("Ashfang", recap));
        var rows = new ArrayList<Element>();
        if (max > 0) rows.add(Ui.meter(Math.clamp((float) hp / max, 0f, 1f), Tone.DANGER));
        if (frozenMs > 0) rows.add(Ui.chip("Frozen " + decimal(Math.ceil(frozenMs / 100.) / 10) + "s", Tone.DANGER));
        if (recallMs >= 0) rows.add(Ui.row("Recall", recallMs == 0 ? "now" : "in " + decimal(recallMs / 1000.) + "s",
                recallMs < 5000 ? Tone.WARNING : Tone.NEUTRAL));
        if (souls + delivered > 0) rows.add(Ui.row("Souls", (souls > 0 ? "" + souls : "")
                + (delivered > 0 ? (souls > 0 ? " · " : "") + "delivered " + delivered : "")));
        var kinds = new StringJoiner(" · ");
        if (followers > 0) kinds.add(followers + " Follower");
        if (underlings > 0) kinds.add(underlings + " Underling");
        if (acolytes > 0) kinds.add(acolytes + " Acolyte");
        if (kinds.length() > 0) rows.add(Ui.row("Blazes", kinds.toString()));
        if (seconds > 0) rows.add(Ui.row("Fight", duration(seconds) + (ttk > 0 ? " · dies in " + duration(ttk) : "")
                + (deaths > 0 ? " · deaths " + deaths : "")));
        if (dps > 0) rows.add(Ui.row("Damage/s", amount(dps)));
        if (hourly > 0) rows.add(Ui.row("Kills", Ui.perHour(hourly, decimal(hourly)).substring(3)));
        return Ui.card(hp > 0 ? Ui.header("Ashfang", Ui.value(amount(hp))) : Ui.header("Ashfang"), rows);
    }
}
