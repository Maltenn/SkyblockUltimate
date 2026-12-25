package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.ui.*;
import java.util.*;
import static io.github.maltenn.skyblockultimate.features.items.ChocolateRates.*;
import static io.github.maltenn.skyblockultimate.features.items.ChocolateWallet.Estimate;
import static io.github.maltenn.skyblockultimate.features.items.Format.*;

final class ChocolateCards {
    private ChocolateCards() {}

    static String balance(Estimate w) {
        String amount = shortNumber(w.balance());
        return w.extrapolated() ? "~" + amount : amount + " · " + SkyblockCalendar.countdown(w.age()) + " ago";
    }

    static Element hud(String balance, Optional<Double> production, String best, double rate, double worth) {
        var lines = new ArrayList<Element>();
        production.ifPresent(v -> lines.add(Ui.row("Per second", shortNumber(v), Tone.NEUTRAL)));
        lines.add(Ui.row("Best buy", best, Tone.SUCCESS));
        lines.add(Ui.row("Coins per 1M", shortNumber(rate), Tone.NEUTRAL));
        lines.add(Ui.row("Balance worth", coins(worth) + " coins"));
        return Ui.card(Ui.header("Chocolate", Ui.value(balance)), lines);
    }

    static Element panel(Ranking ranking, Optional<Estimate> wallet, long limit, boolean npc,
                         boolean hoppity, long available, Set<String> focus,
                         java.util.function.BiConsumer<Row, Element> made) {
        var lines = new ArrayList<Element>();
        var hints = new ArrayList<String>();
        int unread = 0;
        int unsold = 0;
        var best = ranking.best().orElse(null);
        for (var row : ranking.rows()) {
            var p = row.product();
            if (!focus.isEmpty() && !focus.contains(p.name())) continue;
            if (!p.readable()) unread++;
            else if (row.value().isEmpty()) unsold++;
            if (lines.size() >= limit) continue;
            int at = lines.size();
            String label = p.name() + (p.count() > 1 ? " ×" + p.count() : "");
            if (row.rate().isPresent()) {
                double rate = row.rate().getAsDouble();
                var tone = row == best ? Tone.SUCCESS : rate < 0 ? Tone.DANGER : Tone.NEUTRAL;
                lines.add(Ui.row(label, shortNumber(rate) + "/M"
                        + wallet.map(w -> " · " + row.affordability(w)).orElse(""), tone));
            } else if (!row.missing().isEmpty()) {
                lines.add(Ui.row(label, "No price: " + row.missing(), Tone.WARNING));
            } else {
                lines.add(Ui.row(label, p.readable() ? "Cannot be sold" : "Not read", Tone.NEUTRAL));
            }
            made.accept(row, lines.get(at));
        }
        if (hoppity) lines.add(Ui.row("To buy", Long.toString(available)));
        ranking.worth(wallet).ifPresent(v -> lines.add(Ui.row("Balance worth", coins(v) + " coins")));
        if (ranking.rows().stream().anyMatch(r -> r.rate().isPresent())) hints.add("Coins per M chocolate");
        if (best == null && ranking.rows().stream().anyMatch(r -> r.rate().isPresent())) hints.add("nothing here makes a profit");
        if (unsold > 0) hints.add(unsold + " cannot be sold");
        if (unread > 0) hints.add(unread + " not read");
        if (npc) hints.add("NPC prices");
        if (wallet.isEmpty()) hints.add("open /cf for your balance");
        if (!hints.isEmpty()) lines.add(Ui.hint(sentence(hints)));
        String title = hoppity ? "Hoppity" : "Chocolate Shop";
        return Ui.card(wallet.map(w -> Ui.header(title, Ui.value(balance(w)))).orElseGet(() -> Ui.header(title)), lines);
    }

    /** The hints in one line, which starts with a capital. */
    static String sentence(List<String> hints) {
        String line = String.join(" · ", hints);
        return Character.toUpperCase(line.charAt(0)) + line.substring(1);
    }

    /** How a row's rate comes about, while the pointer is on it. */
    static Element breakdown(Row row, Ranking ranking, Optional<Estimate> wallet) {
        var p = row.product();
        var lines = new ArrayList<Element>();
        row.value().ifPresent(v -> lines.add(Ui.row(p.count() > 1 ? "Worth ×" + p.count() : "Worth",
                coins(v) + " coins", Tone.NEUTRAL)));
        if (p.coins() > 0) lines.add(Ui.row("Coins", "-" + coins(p.coins()), Tone.NEUTRAL));
        for (var m : p.materials()) lines.add(Ui.row(m.name(), "×" + shortNumber(m.amount()), Tone.NEUTRAL));
        if (!row.missing().isEmpty()) lines.add(Ui.row("No price", row.missing(), Tone.WARNING));
        row.net().ifPresent(v -> lines.add(Ui.row(v < 0 ? "Loss" : "Gain", coins(Math.abs(v)) + " coins",
                v < 0 ? Tone.DANGER : Tone.SUCCESS)));
        if (p.readable()) lines.add(Ui.row("Chocolate", shortNumber(p.cost()), Tone.NEUTRAL));
        wallet.filter(w -> p.readable()).ifPresent(w -> {
            long buys = row.buys(w);
            if (buys == 0) lines.add(Ui.row("Affordable", w.rate().orElse(0) > 0
                    ? "in " + row.affordability(w) : row.affordability(w), Tone.INFO));
            else {
                lines.add(Ui.row("You can buy", "×" + shortNumber(buys), Tone.INFO));
                if (buys > 1 && row.net().orElse(0) > 0) lines.add(Ui.row("All of them",
                        coins(buys * row.net().getAsDouble()) + " coins", Tone.ACCENT));
            }
        });
        var best = ranking.best().orElse(null);
        if (best != null && best != row && row.rate().orElse(0) > 0) lines.add(Ui.hint(Math.round(
                100 * row.rate().getAsDouble() / best.rate().orElseThrow()) + "% of " + best.product().name()));
        return Ui.card(Ui.header(p.name()), lines);
    }

    static SlotDecoration mark(double rate, boolean best) {
        String text = shortNumber(rate);
        if (text.length() > 5) {
            double scale = Math.pow(1000, Math.floor(Math.log10(Math.abs(rate)) / 3));
            text = shortNumber(Math.rint(rate / scale) * scale);
            if (text.length() > 5) text = rate < 0 ? "<-1T" : ">1T";
        }
        return SlotDecoration.text(text, best ? SlotText.GREEN : rate < 0 ? SlotText.RED : SlotText.WHITE);
    }

    static Optional<String> share(Row row, Optional<Estimate> wallet, long threshold) {
        if (threshold == 0 || wallet.isEmpty() || wallet.get().balance() == 0) return Optional.empty();
        double percent = 100.0 * row.product().cost() / wallet.get().balance();
        return percent >= threshold ? Optional.of(Math.round(percent) + "% of your chocolate") : Optional.empty();
    }

    static List<TooltipLine> tooltip(Row row, Ranking ranking, Optional<Estimate> wallet, long warn) {
        var lines = new ArrayList<TooltipLine>();
        row.rate().ifPresent(rate -> {
            String text = shortNumber(rate) + " coins per million chocolate";
            var best = ranking.best();
            if (best.isEmpty()) lines.add(new TooltipLine(text, TooltipLine.AQUA));
            else if (best.get().equals(row)) lines.add(new TooltipLine(text + " · best", TooltipLine.GREEN));
            else {
                double percent = 100 * rate / best.get().rate().orElseThrow();
                lines.add(new TooltipLine(text + " · " + Math.round(percent) + "% of best",
                        percent < 25 ? TooltipLine.GOLD : TooltipLine.AQUA));
            }
        });
        if (row.net().orElse(0) < 0) lines.add(new TooltipLine("Loses " + coins(-row.net().orElseThrow())
                + " coins on resale", TooltipLine.RED));
        if (row.value().isEmpty()) lines.add(new TooltipLine("No resale value", TooltipLine.GRAY));
        share(row, wallet, warn).ifPresent(s -> lines.add(new TooltipLine("Uses " + s, TooltipLine.YELLOW)));
        wallet.filter(w -> w.rate().orElse(0) > 0 && row.buys(w) == 0).ifPresent(w ->
                lines.add(new TooltipLine("Affordable " + row.affordability(w), TooltipLine.GRAY)));
        return lines;
    }
}
