package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.features.items.FillModel.Estimate;
import io.github.maltenn.skyblockultimate.features.items.FillModel.Status;
import io.github.maltenn.skyblockultimate.features.items.OrderBook.Tracked;
import java.util.ArrayList;
import java.util.List;

record FillCard(List<Row> rows, String chip, Tone tone, String hint, boolean active) {
    record Row(String name, String detail, Tone tone) {
        String text() { return name + " · " + detail; }
    }

    FillCard { rows = List.copyOf(rows); }

    static FillCard preview() {
        return new FillCard(List.of(new Row("Wheat", "~64–64/64 · Likely filled", Tone.SUCCESS),
                new Row("Clay", "~40–65% · Filling · ~2h–5h", Tone.SUCCESS),
                new Row("Coal", "~10–35% · Queued", Tone.WARNING)),
                "prices 3m", Tone.NEUTRAL, "read 2h ago · open Manage Orders", true);
    }

    static String range(Estimate e, long amount, boolean percent) {
        if (e.status() == Status.UNKNOWN) return "?";
        if (e.status() == Status.READ) return e.low() + "/" + amount;
        if (!percent) return "~" + e.low() + "–" + e.high() + "/" + amount;
        return "~" + (long) (100.0 * e.low() / amount) + "–" + (long) Math.ceil(100.0 * e.high() / amount) + "%";
    }

    static Row row(Tracked order, Estimate e) {
        String value = range(e, order.amount, order.amount >= 100);
        String label = switch (e.status()) {
            case READ -> "Read";
            case LIKELY_FILLED -> "Likely filled";
            case FILLING -> "Filling";
            case QUEUED -> "Queued";
            case UNKNOWN -> "Unknown";
        };
        Tone color = switch (e.status()) {
            case FILLING, LIKELY_FILLED -> Tone.SUCCESS;
            case QUEUED -> Tone.WARNING;
            default -> Tone.NEUTRAL;
        };
        String eta = e.etaLowMillis() < 0 ? "" : " · ~" + OrderCard.age(e.etaLowMillis())
                + (e.etaHighMillis() < 0 ? "+" : "–" + OrderCard.age(e.etaHighMillis()));
        return new Row(order.product, value + " · " + label + eta, color);
    }

    Element draw() {
        var body = new ArrayList<Element>();
        for (Row row : rows) body.add(Ui.row(row.name, row.detail, row.tone));
        if (!hint.isEmpty()) body.add(Ui.hint(hint));
        return Ui.card(Ui.header("Fill", Ui.chip(chip, tone)), body);
    }
}
