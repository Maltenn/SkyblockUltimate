package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.TooltipLine;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/** Client-thread formatters and menu views. */
final class MotesDisplay {
    private static final int PINK = 0xE58CF0;
    private final DecimalFormat full = new DecimalFormat("#,##0.##", DecimalFormatSymbols.getInstance(Locale.US));
    private final DecimalFormat shortForm = new DecimalFormat("0.#", DecimalFormatSymbols.getInstance(Locale.US));

    String compact(double amount) {
        if (amount >= 1_000_000) return shortForm.format(amount / 1_000_000) + "m";
        if (amount >= 1000) return shortForm.format(amount / 1000) + "k";
        return full.format(amount);
    }

    String bonus(double percent) {
        return "+" + full.format(percent) + "% bonus";
    }

    List<TooltipLine> lines(double unit, int count, boolean stack, boolean shift, boolean listed, double percent) {
        if (unit <= 0 || count <= 0) return List.of();
        String amount = full.format(unit);
        if (stack && count > 1) amount = full.format(unit * count) + " (" + count + " × " + amount + ")";
        TooltipLine line = new TooltipLine("Motes: " + amount, PINK);
        if (!shift) return List.of(line);
        String source = listed ? "Price list" : "Seen in the shop";
        return List.of(line, new TooltipLine(source + " · " + bonus(percent), TooltipLine.GRAY));
    }

    private record Row(String label, double value) {}

    Element panel(MenuContents contents, MotesPricer pricer, Prices prices, int limit) {
        if (contents.menu().isEmpty()) return Element.EMPTY;
        List<Row> items = new ArrayList<>();
        double total = 0;
        boolean learned = false;
        for (SkyblockItem item : contents.items()) {
            double value = pricer.stack(item);
            if (value <= 0) continue;
            total += value;
            learned |= prices.motesSell(item.id()).isEmpty();
            String name = item.name().isBlank() ? item.id() : item.name();
            items.add(new Row(name + " ×" + item.count(), value));
        }
        if (items.isEmpty()) return Element.EMPTY;
        List<Element> rows = new ArrayList<>();
        rows.add(Ui.row("Total", full.format(total), Tone.ACCENT));
        items.stream().sorted(Comparator.comparingDouble(Row::value).reversed()).limit(limit)
                .forEach(row -> rows.add(Ui.row(row.label(), full.format(row.value()), Tone.INFO)));
        if (learned) rows.add(Ui.hint("Some prices as last seen in the shop"));
        return Ui.card("Motes", rows.toArray(Element[]::new));
    }
}
