package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.ui.*;
import java.util.*;
import static io.github.maltenn.skyblockultimate.features.garden.VisitorStockBook.*;

final class VisitorStockCard {
    static Element panel(Visitor visitor, int limit) {
        if (visitor == null) return Element.EMPTY;
        if (visitor.skipped()) return Ui.card("Stock", Ui.hint("Skipped"));
        List<Element> lines = new ArrayList<>();
        long missing = visitor.rows().stream().mapToLong(Row::missing).sum();
        String hint = visitor.stale() ? "Reopen offer" : "";
        for (Row row : visitor.rows()) {
            if (lines.size() == limit) break;
            boolean flagged = !row.flag().isEmpty();
            Tone tone = flagged || visitor.stale() ? Tone.WARNING
                    : row.missing() == 0 ? Tone.SUCCESS : Tone.DANGER;
            lines.add(Ui.row(row.name(), (flagged && !row.flag().equals("Sacks not read") ? "~" : "")
                    + row.have() + "/" + row.need(), tone));
            if (!visitor.stale() && !row.shared().isEmpty()) hint = "Shared with " + row.shared();
            if (hint.isEmpty()) hint = row.flag();
        }
        if (!hint.isEmpty()) lines.add(Ui.hint(hint));
        return Ui.card(Ui.header("Stock", missing == 0 ? Ui.chip("Ready", Tone.SUCCESS)
                : Ui.chip("Missing " + missing, Tone.DANGER)), lines);
    }

    static Element hud(Result result, int limit, boolean cost) {
        if (result.shopping().isEmpty()) return Element.EMPTY;
        List<Element> lines = new ArrayList<>();
        for (Row row : result.shopping()) {
            if (lines.size() == limit) break;
            String value = (row.flag().isEmpty() ? "" : "~") + "×" + row.missing();
            if (cost && row.cost() >= 0) value += " · " + GardenHud.compact(Math.round(row.cost()));
            lines.add(Ui.row(row.name(), value, row.flag().isEmpty() ? Tone.NEUTRAL : Tone.WARNING));
        }
        int more = result.shopping().size() - lines.size();
        if (more > 0) lines.add(Ui.hint("+" + more + " more"));
        if (cost) lines.add(Ui.row("Total", (result.complete() ? "" : "~")
                + GardenHud.compact(Math.round(result.cost())), Tone.ACCENT));
        if (result.unread() > 0) lines.add(Ui.hint(result.unread() + " unread"));
        if (result.shopping().stream().anyMatch(r -> r.flag().equals("Sacks not read")))
            lines.add(Ui.hint("Sacks not read"));
        if (!result.skipped().isEmpty()) lines.add(Ui.hint("Skipped " + String.join(", ", result.skipped())));
        result.visitors().values().stream().filter(Visitor::stale)
                .forEach(v -> lines.add(Ui.hint("Reopen offer · " + v.name())));
        long total = result.visitors().values().stream().filter(v -> !v.skipped()).count() + result.unread();
        return Ui.card(Ui.header("Shopping", Ui.chip(result.covered() + " of " + total + " ready", Tone.INFO)), lines);
    }

    static Element preview() {
        var sample = new Visitor("Duke", List.of(new Row("Wheat", 3, 3, "", "", 0)), false, false);
        return hud(new Result(Map.of("Duke", sample), List.of(new Row("Enchanted Hay Bale", 28, 12, "", "", 32000),
                new Row("Fine Flour", 3, 0, "", "", 2100)), List.of(), 2, List.of(), false), 6, true);
    }
}
