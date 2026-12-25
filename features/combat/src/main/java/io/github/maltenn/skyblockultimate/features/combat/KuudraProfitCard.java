package io.github.maltenn.skyblockultimate.features.combat;

import static io.github.maltenn.skyblockultimate.features.combat.KuudraChestValue.Result;

import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.text.ShortNumber;
import io.github.maltenn.skyblockultimate.api.ui.*;
import java.util.*;

final class KuudraProfitCard {
    private KuudraProfitCard() {}

    record Card(Element normal, Element expanded) {}

    private static String amount(long coins) {
        return (coins < 0 ? "−" : "") + ShortNumber.of(Math.abs(coins));
    }

    private static String signed(long coins) {
        return (coins > 0 ? "+" : "") + amount(coins);
    }

    private static String title(KeyTier tier) {
        return tier == null ? "Kuudra" : "Kuudra T" + tier.number;
    }

    private static void key(List<Element> rows, Result result) {
        if (result.cost() != null && result.cost() > 0)
            rows.add(Ui.row("Key cost", (result.source().equals("your shop") ? "" : "~") + amount(result.cost())));
    }

    private static void hints(List<Element> rows, Result result) {
        var missing = result.missing();
        if (!missing.isEmpty()) rows.add(Ui.hint("No price for " + missing.getFirst()
                + (missing.size() > 1 ? " +" + (missing.size() - 1) : "")));
    }

    static Card hud(Result result, KuudraLedger ledger, Long rate) {
        var tier = result.chest().tier();
        var header = Ui.header(title(tier), result.complete()
                ? Ui.chip(signed(result.net()), result.net() < 0 ? Tone.DANGER : Tone.SUCCESS)
                : Element.EMPTY);
        var rows = new ArrayList<Element>();
        if (result.value() != null && result.value() != 0) rows.add(Ui.row("Chest value", amount(result.value())));
        key(rows, result);
        hints(rows, result);
        if (ledger.session != 0) rows.add(Ui.row("Session profit", signed(ledger.session) + " · " + ledger.runs
                + (ledger.runs == 1 ? " run" : " runs")));
        if (rate != null && rate != 0) rows.add(Ui.row("Profit/h", signed(rate)));
        var normal = Ui.card(header, List.copyOf(rows));
        var stats = ledger.stats(tier);
        if (stats != null) {
            if (stats.total() != 0) rows.add(Ui.row("All time", signed(stats.total())));
            if (stats.best() != 0) rows.add(Ui.row("Best run", signed(stats.best())));
        }
        return new Card(normal, Ui.card(header, rows));
    }

    static Card preview() {
        var ledger = new KuudraLedger();
        ledger.claim(KeyTier.INFERNAL, 1_200_000, 0);
        var chest = new KuudraChest.Chest("Paid", KeyTier.INFERNAL, List.of(), KeyTier.INFERNAL, false, false, false);
        return hud(new Result(chest, List.of(), List.of(), 3_600_000L, 2_400_000L,
                "your shop", 1_200_000L, false, null, false), ledger, ledger.perHour(600));
    }

    static SlotDecoration mark(Result result, long best) {
        var text = result.complete() ? Optional.of(amount(result.net())) : Optional.<String>empty();
        return new SlotDecoration(text, 0xffffff,
                result.best(best) ? OptionalInt.of(0x403adf86) : OptionalInt.empty());
    }

    private static void drop(List<Element> rows, KuudraChestValue.Line line) {
        var salvage = line.salvage();
        if (salvage == null) {
            rows.add(Ui.row(line.name(), amount(line.coins())));
            return;
        }
        String value = line.coins() > 0 ? "sell " + amount(line.coins()) : "";
        if (salvage.coins() == null || salvage.coins() > line.coins()) {
            if (!value.isEmpty()) value += " · ";
            value += "salvage " + (salvage.estimate() ? "~" : "") + (salvage.coins() == null
                    ? salvage.essence() + " essence" : amount(salvage.coins()));
        }
        rows.add(Ui.row(line.name(), value));
    }

    static Element panel(List<Result> results, Result open, long best) {
        if (results.isEmpty()) return Element.EMPTY;
        var rows = new ArrayList<Element>();
        for (var result : results) {
            var chest = result.chest();
            String status = chest.opened() ? " · opened" : chest.blocked() ? " · blocked" : "";
            String summary = !result.complete() ? "Unknown" : !chest.paid() ? amount(result.net())
                    : signed(result.net()) + (result.cost() > 0 ? " after key" : "")
                    + (result.net() >= 0 ? "" : result.salvageNet() != null && result.salvageNet() > 0
                            ? " · only if salvaged" : " · skip");
            Tone tone = !result.complete() ? Tone.NEUTRAL : result.net() < 0 ? Tone.DANGER
                    : result.best(best) ? Tone.SUCCESS : Tone.NEUTRAL;
            rows.add(Ui.row(chest.kind() + status, summary, tone));
            if (result.salvageNet() != null && result.salvageNet() != 0)
                rows.add(Ui.row("With salvage", (result.estimated() ? "~" : "") + signed(result.salvageNet())));
            if (open == null)
                for (var line : result.lines()) if (line.salvage() != null) drop(rows, line);
            hints(rows, result);
            if (open == null) key(rows, result);
        }
        if (open != null) {
            for (var line : open.lines()) drop(rows, line);
            key(rows, open);
        }
        var current = open == null ? results.getFirst() : open;
        return Ui.card(Ui.header(title(current.chest().tier()) + (current.npc() ? " · NPC prices" : "")), rows);
    }
}
