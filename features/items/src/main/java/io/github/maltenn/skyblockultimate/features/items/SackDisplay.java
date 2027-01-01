package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

final class SackDisplay {
    private static final List<String> UNITS = List.of("", "k", "M", "B", "T");

    private SackDisplay() {}

    record Panel(long minutes, List<SackLedger.Item> items, boolean incomplete, boolean npc) {}

    static Element content(ValueReader values) {
        var panel = values.get(SackChanges.PANEL);
        if (panel.isEmpty()) return Element.EMPTY;
        var rows = new ArrayList<Element>();
        double net = values.get(SackChanges.WINDOW_NET).orElse(0.0);
        boolean unknown = panel.get().incomplete() && panel.get().items().stream().noneMatch(SackLedger.Item::priced);
        rows.add(Ui.row("Value, last " + panel.get().minutes() + "m", unknown ? "No price" : signed(net) + (panel.get().npc() ? " NPC" : ""),
                net > 0 ? Tone.SUCCESS : Tone.NEUTRAL));
        double rate = values.get(SackChanges.RATE).orElse(0.0);
        if (!unknown && rate != 0) rows.add(Ui.row("Value/h", signed(rate))); // 0 while it is still measuring
        for (var item : panel.get().items()) {
            rows.add(Ui.row(item.name() + " " + count(item.delta()),
                    item.priced() ? value(item) + " coins" : "No price"));
        }
        if (panel.get().incomplete() && !unknown) rows.add(Ui.hint("Some items have no price"));
        return Ui.card(Ui.header("Sack changes"), rows);
    }

    private static String count(long delta) {
        return (delta < 0 ? "−" : "+") + String.format(Locale.ROOT, "%,d", Math.abs(delta));
    }

    private static String amount(double magnitude) {
        double scaled = magnitude;
        int unit = 0;
        while (scaled >= 999.995 && unit < 4) { // two decimals, never "1000k"
            scaled /= 1000;
            unit++;
        }
        return new DecimalFormat("0.##", DecimalFormatSymbols.getInstance(Locale.ROOT)).format(scaled)
                + UNITS.get(unit);
    }

    private static String signed(double value) {
        return (value < 0 ? "−" : value > 0 ? "+" : "") + amount(Math.abs(value));
    }

    private static String value(SackLedger.Item item) {
        return item.priced() ? signed(item.value()) : "no price";
    }

    static String top(List<SackLedger.Item> items) {
        return items.stream().map(item -> item.name() + " " + value(item)).collect(Collectors.joining(" · "));
    }

    static String changes(SackLedger.Batch batch) {
        return batch.top(3).stream().map(item -> count(item.delta()) + " " + item.name())
                .collect(Collectors.joining(" · "));
    }

    static String line(SackLedger.Batch batch) {
        String counts = (batch.added > 0 ? " " + count(batch.added) : "")
                + (batch.removed > 0 ? " " + count(-batch.removed) : "");
        return "Sacks" + counts + (batch.priced ? " · " + (batch.incomplete ? "~" : "") + signed(batch.net()) : "");
    }

    static String hover(SackLedger.Batch batch, long seconds, String mode) {
        List<String> lines = new ArrayList<>();
        if (seconds > 0) lines.add("Last " + SkyblockCalendar.countdown(seconds));
        for (var item : batch.top(12)) {
            lines.add(count(item.delta()) + " " + item.name() + "  "
                    + (item.priced() ? amount(Math.abs(item.value())) : "no price"));
        }
        if (batch.size() > 12) lines.add("+" + (batch.size() - 12) + " more");
        if (batch.omitted > 0) {
            lines.add(batch.omitted + (batch.omitted == 1 ? " other item" : " other items") + " not listed by Hypixel");
        }
        if (batch.incomplete) lines.add("~ some items have no price or are not listed");
        if (batch.priced) {
            lines.add("Added " + amount(batch.addedValue) + " · Removed " + amount(batch.removedValue)
                    + " · Net " + signed(batch.net()));
        }
        lines.add(mode.equals("npc") ? "NPC prices" : "Market prices");
        return String.join("\n", lines);
    }
}
