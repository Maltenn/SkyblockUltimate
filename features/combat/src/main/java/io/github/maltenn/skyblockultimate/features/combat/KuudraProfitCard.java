package io.github.maltenn.skyblockultimate.features.combat;

import static io.github.maltenn.skyblockultimate.features.combat.KuudraChestValue.Result;

import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.ui.*;
import java.util.*;

final class KuudraProfitCard {
    private KuudraProfitCard() {}

    record Card(Element normal, Element expanded) {}

    private static String amount(long coins) {
        return (coins < 0 ? "−" : "") + KeyCard.compact(Math.abs((double) coins));
    }

    private static String signed(long coins) {
        return (coins > 0 ? "+" : "") + amount(coins);
    }

    private static String title(KeyTier tier) {
        return tier == null ? "Kuudra" : "Kuudra · T" + tier.number;
    }

    private static void key(List<Element> rows, Result result) {
        if (result.cost() != null && result.cost() > 0)
            rows.add(Ui.row("Key", amount(-result.cost()) + " · " + result.source()));
    }

    private static void kismet(List<Element> rows, Result result) {
        if (result.kismet() > 0) rows.add(Ui.row("Kismet", amount(-result.kismet())));
    }

    private static void favorites(List<Element> rows, Result result) {
        for (var line : result.favorites()) rows.add(Ui.row("★ " + line.name(), "favorite", Tone.ACCENT));
    }

    private static void hints(List<Element> rows, Result result) {
        for (String item : result.missing()) rows.add(Ui.hint("No price · " + item));
    }

    static Card hud(Result result, KuudraLedger ledger, Long rate) {
        var tier = result.chest().tier();
        var header = Ui.header(title(tier), result.complete()
                ? Ui.chip(signed(result.net()), result.net() < 0 ? Tone.DANGER : Tone.SUCCESS)
                : Ui.chip("No price", Tone.WARNING));
        var rows = new ArrayList<Element>();
        if (result.value() != null && result.value() != 0) rows.add(Ui.row("Chest", amount(result.value())));
        key(rows, result);
        kismet(rows, result);
        favorites(rows, result);
        hints(rows, result);
        if (ledger.session != 0) rows.add(Ui.row("Session", signed(ledger.session) + " · " + ledger.runs
                + (ledger.runs == 1 ? " run" : " runs")));
        if (rate != null && rate != 0) rows.add(Ui.row("Profit/h", signed(rate)));
        var normal = Ui.card(header, List.copyOf(rows));
        var stats = ledger.stats(tier);
        if (stats != null) {
            if (stats.total() != 0) rows.add(Ui.row("Lifetime", signed(stats.total())));
            if (stats.best() != 0) rows.add(Ui.row("Best", signed(stats.best())));
        }
        return new Card(normal, Ui.card(header, rows));
    }

    static Card preview() {
        var ledger = new KuudraLedger();
        ledger.claim(KeyTier.INFERNAL, 1_200_000, 0);
        var chest = new KuudraChest.Chest("Paid", KeyTier.INFERNAL, List.of(), KeyTier.INFERNAL, false, false, false);
        return hud(new Result(chest, List.of(), List.of(), 3_600_000L, 2_400_000L,
                "your shop", 1_200_000L, false, null, false, 0), ledger, ledger.perHour(600));
    }

    static final SlotDecoration STAR = SlotDecoration.corner("★", 0xFFD75E);

    static SlotDecoration mark(Result result, long best) {
        String text = result.complete() ? amount(result.net()) + (result.npc() ? " NPC" : "") : "?";
        var mark = new SlotDecoration(Optional.of(text), 0xffffff,
                result.best(best) ? OptionalInt.of(0x403adf86) : OptionalInt.empty());
        return result.favorites().isEmpty() ? mark : mark.withCorner("★", 0xFFD75E);
    }

    private static void drop(List<Element> rows, KuudraChestValue.Line line) {
        var salvage = line.salvage();
        String name = (line.favorite() ? "★ " : "") + line.name();
        Tone tone = line.favorite() ? Tone.ACCENT : Tone.NEUTRAL;
        if (salvage == null) {
            rows.add(Ui.row(name, line.coins() == 0 ? "favorite" : amount(line.coins()), tone));
            return;
        }
        String value = line.coins() > 0 ? "sell " + amount(line.coins()) : "";
        if (salvage.coins() == null || salvage.coins() > line.coins()) {
            if (!value.isEmpty()) value += " · ";
            value += "salvage " + (salvage.estimate() ? "~" : "") + (salvage.coins() == null
                    ? salvage.essence() + " essence" : amount(salvage.coins()));
        }
        rows.add(Ui.row(name, value, tone));
    }

    static Element panel(List<Result> results, Result open, long best, long rerollBelow, OptionalDouble feather) {
        if (results.isEmpty()) return Element.EMPTY;
        var rows = new ArrayList<Element>();
        for (var result : results) {
            var chest = result.chest();
            String status = chest.opened() ? " · opened" : chest.blocked() ? " · blocked" : "";
            String summary = !result.complete() ? "price unknown" : !chest.paid() ? amount(result.net())
                    : signed(result.net()) + (result.cost() > 0 ? " after key" : "")
                    + (result.gain() >= 0 ? "" : result.salvageNet() != null
                            && result.salvageNet() + result.kismet() > 0 ? " · only if salvaged"
                            : result.favorites().isEmpty() ? " · skip" : "");
            Tone tone = !result.complete() ? Tone.WARNING : result.gain() < 0 ? Tone.DANGER
                    : result.best(best) ? Tone.SUCCESS : Tone.NEUTRAL;
            rows.add(Ui.row(chest.kind() + status, summary, tone));
            if (result.salvageNet() != null && result.salvageNet() != 0)
                rows.add(Ui.row("With salvage", (result.estimated() ? "~" : "") + signed(result.salvageNet())));
            if (open == null)
                for (var line : result.lines()) if (line.salvage() != null || line.favorite()) drop(rows, line);
            hints(rows, result);
            if (open == null) {
                key(rows, result);
                kismet(rows, result);
            }
        }
        if (results.size() == 2 && results.getFirst().complete() && results.getLast().complete()) {
            long diff = Math.abs(results.getFirst().gain() - results.getLast().gain());
            if (diff != 0) rows.add(Ui.row("Difference", amount(diff)));
        }
        if (open != null) {
            for (var line : open.lines()) drop(rows, line);
            key(rows, open);
            kismet(rows, open);
            var chest = open.chest();
            // Only where a feather can still go in, and never over something the player wants.
            if (chest.paid() && open.complete() && rerollBelow > 0 && open.net() < rerollBelow && !chest.rerolled()
                    && !chest.opened() && !chest.blocked() && open.favorites().isEmpty() && !open.npc())
                rows.add(Ui.row("Reroll?", feather.isPresent() ? amount(-Math.round(feather.getAsDouble()))
                        : "Kismet Feather", Tone.WARNING));
            if (open.complete() && open.net() != 0) rows.add(Ui.row("Profit", signed(open.net())));
        }
        var current = open == null ? results.getFirst() : open;
        return Ui.card(Ui.header(title(current.chest().tier()) + (current.npc() ? " · NPC prices" : "")), rows);
    }
}
