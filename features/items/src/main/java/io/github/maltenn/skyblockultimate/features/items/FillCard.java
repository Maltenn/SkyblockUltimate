package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.features.items.DepthBook.Depth;
import io.github.maltenn.skyblockultimate.features.items.FillModel.Estimate;
import io.github.maltenn.skyblockultimate.features.items.FillModel.Status;
import io.github.maltenn.skyblockultimate.features.items.OrderBook.Tracked;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

record FillCard(List<Row> rows, String chip, Tone tone, String hint, boolean active) {
    record Row(String name, String detail, Tone tone) {
        String text() { return name + " · " + detail; }
    }

    FillCard { rows = List.copyOf(rows); }

    static FillCard preview() {
        return new FillCard(List.of(new Row("Wheat", "Likely done", Tone.SUCCESS),
                new Row("Clay", "~40–65% filled · ~2h–5h left", Tone.SUCCESS),
                new Row("Coal", "~10–35% filled · ~1.2k ahead", Tone.WARNING)),
                "Prices 3m old", Tone.NEUTRAL, "Read 2h ago · open Manage Orders", true);
    }

    static String range(Estimate e, long amount, boolean percent) {
        if (e.status() == Status.UNKNOWN) return "?";
        if (e.status() == Status.READ) return e.low() + "/" + amount;
        if (!percent) return "~" + e.low() + (e.low() == e.high() ? "" : "–" + e.high()) + "/" + amount;
        return "~" + (long) (100.0 * e.low() / amount) + "–" + (long) Math.ceil(100.0 * e.high() / amount) + "%";
    }

    /** Items before the order: those at better prices, up to those sharing its price. */
    static String ahead(Depth depth, Tracked o) {
        long better = depth.amountBetter(o.price);
        long upper = DepthBook.sum(better, Math.max(0, depth.amountAt(o.price) - o.remaining()));
        return Format.shortNumber(better) + (!depth.covers(o.price) ? "+"
                : upper > better ? "–" + Format.shortNumber(upper) : "");
    }

    static Row row(Tracked order, Estimate e, Optional<Depth> depth, long now) {
        String value = range(e, order.amount, order.amount >= 100);
        String label = switch (e.status()) {
            case READ -> "Read";
            case LIKELY_FILLED -> "Likely done";
            case FILLING -> "";
            case QUEUED -> depth.map(d -> "~" + ahead(d, order) + " ahead"
                    + (now - d.at() > 900_000 ? " " + OrderCard.age(now - d.at()) + " ago" : "")).orElse("Queued");
            case UNKNOWN -> "Unknown";
        };
        Tone color = switch (e.status()) {
            case FILLING, LIKELY_FILLED -> Tone.SUCCESS;
            case QUEUED -> Tone.WARNING;
            default -> Tone.NEUTRAL;
        };
        String eta = e.etaLowMillis() < 0 ? "" : " · ~" + OrderCard.age(e.etaLowMillis())
                + (e.etaHighMillis() < 0 ? "+" : "–" + OrderCard.age(e.etaHighMillis())) + " left";
        String filled = e.status() == Status.UNKNOWN || e.status() == Status.LIKELY_FILLED ? "" : value + " filled";
        String state = label.isEmpty() && eta.isEmpty() ? " · Filling" : label.isEmpty() ? "" : filled.isEmpty() ? label : " · " + label;
        return new Row(order.product, filled + state + eta, color);
    }

    Element draw() {
        var body = new ArrayList<Element>();
        for (Row row : rows) body.add(Ui.row(row.name, row.detail, row.tone));
        if (!hint.isEmpty()) body.add(Ui.hint(hint));
        return Ui.card(Ui.header("Order fill", Ui.chip(chip, tone)), body);
    }
}
