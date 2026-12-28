package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import java.util.ArrayList;
import java.util.Locale;

record AshfangCard(long hp, long max, long seconds, long recallMs, long frozenMs,
                   long souls, long delivered, long followers, long underlings, long acolytes,
                   long dps, long ttk, long deaths, double hourly, String recap) {
    static final AshfangCard PREVIEW = new AshfangCard(32_100_000, 50_000_000, 72, 12_300, 2100,
            2, 3, 2, 1, 1, 800_000, 40, 0, 12, null);

    static String duration(long seconds) {
        return SkyblockCalendar.countdown(seconds);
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
        if (frozenMs > 0) rows.add(Ui.chip("Frozen " + decimal(Math.ceil(frozenMs / 100.) / 10) + "s left", Tone.DANGER));
        if (recallMs >= 0) rows.add(Ui.row("Recall", recallMs == 0 ? "any moment" : "in " + decimal(recallMs / 1000.) + "s",
                recallMs < 5000 ? Tone.WARNING : Tone.NEUTRAL));
        if (souls + delivered > 0) rows.add(Ui.row("Souls", (souls > 0 ? souls + " near" : "")
                + (delivered > 0 ? (souls > 0 ? " · " : "") + delivered + " delivered" : "")));
        if (ttk > 0) rows.add(Ui.row("Dies in", "~" + duration(ttk)));
        if (seconds > 0) rows.add(Ui.row("Fight time", duration(seconds)));
        if (dps > 0) rows.add(Ui.row("Damage/s", amount(dps)));
        if (followers > 0) rows.add(Ui.row("Followers", Long.toString(followers)));
        if (underlings > 0) rows.add(Ui.row("Underlings", Long.toString(underlings)));
        if (acolytes > 0) rows.add(Ui.row("Acolytes", Long.toString(acolytes)));
        if (deaths > 0) rows.add(Ui.row("Deaths", Long.toString(deaths)));
        if (hourly > 0) rows.add(Ui.row("Kills/h", shortened(hourly)));
        return Ui.card(hp > 0 ? Ui.header("Ashfang", Ui.value(amount(hp) + " HP")) : Ui.header("Ashfang"), rows);
    }
}
