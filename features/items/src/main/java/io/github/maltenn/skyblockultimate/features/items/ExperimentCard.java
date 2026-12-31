package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.ExperimentProfit.*;

import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.ui.*;
import io.github.maltenn.skyblockultimate.api.value.*;
import java.time.Duration;
import java.util.*;

final class ExperimentCard {
    private ExperimentCard() {}

    static String number(long n) {
        if (Math.abs(n) < 1000) return Long.toString(n);
        int i = Math.abs(n) >= 1_000_000_000 ? 3 : Math.abs(n) >= 1_000_000 ? 2 : 1;
        return String.format(Locale.ROOT, "%.1f", n / Math.pow(1000, i)).replace(".0", "") + " kMB".charAt(i);
    }

    static String label(RewardPricer.Priced line) {
        return line.label() + (line.count() > 1 ? " ×" + line.count() : "");
    }

    /** Any note means the count or the kind is a guess. */
    static String value(RewardPricer.Priced line) {
        if (line.each() == 0) return "";
        return (line.note().isEmpty() ? "" : "~") + number(line.value());
    }

    static String total(RewardPricer.Quote quote) {
        return number(quote.loot()) + (quote.unpriced() ? "+" : "") + (quote.npc() ? " NPC" : "");
    }

    private static void rewards(List<Element> rows, RewardPricer.Quote quote) {
        for (var line : quote.lines()) if (line.each() != 0) rows.add(Ui.row(label(line), value(line)));
        for (var xp : quote.experience()) {
            rows.add(Ui.row((xp.source().isEmpty() ? "Enchanting" : xp.source()) + " XP", number(xp.amount())));
        }
        if (quote.loot() != 0) rows.add(Ui.row("Total value", total(quote)));
        var missing = quote.lines().stream().filter(line -> line.each() == 0).map(ExperimentCard::label).toList();
        if (!missing.isEmpty()) rows.add(Ui.hint("No price for " + missing.getFirst()
                + (missing.size() > 1 ? " +" + (missing.size() - 1) : "")));
    }

    private static String attempts(long count) {
        return count + (count == 1 ? " attempt" : " attempts");
    }

    private static void amount(List<Element> rows, String label, long value, String after) {
        if (value != 0) rows.add(Ui.row(label, number(value) + after));
    }

    static Element hover(RewardPricer.Quote quote, DryStreak dry, SuperpairsTier tier, long unclaimed, Optional<String> pet) {
        var rows = new ArrayList<Element>();
        rewards(rows, quote);
        String guardian = pet.filter(p -> !p.isBlank()).map(p -> p.equalsIgnoreCase("Guardian")
                ? " · Guardian out" : " · Guardian not out").orElse("");
        String since = dry.attempts() == 0 ? guardian.replaceFirst(" · ", "")
                : attempts(dry.attempts()) + " · " + number(dry.xp()) + " XP" + guardian;
        if (!since.isEmpty()) rows.add(Ui.row(dry.attempts() == 0 ? "Pet" : "Since rare drop", since));
        if (dry.best() > 0) rows.add(Ui.row("Longest dry", attempts(dry.best())));
        if (dry.missed() > 0) rows.add(Ui.row("Rare drops missed", Long.toString(dry.missed())));
        if (tier != SuperpairsTier.UNKNOWN && dry.best(tier) > 0) {
            rows.add(Ui.row(tier.label(), dry.byTier().get(tier) + " dry · longest " + dry.best(tier)));
        }
        if (unclaimed > 0) rows.add(Ui.row("Rewards not claimed", Long.toString(unclaimed)));
        return Ui.card("Rewards", rows.toArray(Element[]::new));
    }

    static Element panel(ValueReader v, RewardPricer.Quote quote) {
        if (!v.get(VISIBLE).orElse(false)) return Element.EMPTY;
        var rows = new ArrayList<Element>();
        if (quote != null) {
            rewards(rows, quote);
        }
        long profit = v.get(PROFIT_SESSION).orElse(0L);
        String source = v.get(NPC).orElse(false) ? " NPC" : "";
        if (profit != 0) rows.add(Ui.row("Session profit", number(profit) + source, profit > 0 ? Tone.SUCCESS : Tone.DANGER));
        amount(rows, "All time", v.get(PROFIT_TOTAL).orElse(0L), "");
        amount(rows, "Profit per attempt", v.get(PER_ATTEMPT).orElse(0L), "");
        amount(rows, "Profit/h", v.get(PROFIT_PER_HOUR).orElse(0L), source);
        long seconds = v.get(SECONDS_TOTAL).orElse(0L);
        if (seconds > 0) rows.add(Ui.row("Time spent", SkyblockCalendar.countdown(Duration.ofSeconds(seconds))));
        amount(rows, "Loot", v.get(LOOT_TOTAL).orElse(0L), source);
        long coins = v.get(COSTS_TOTAL).orElse(0L), bits = v.get(BITS_TOTAL).orElse(0L);
        if (coins != 0 || bits != 0) rows.add(Ui.row("Cost", (coins == 0 ? "" : number(coins) + " coins")
                + (coins == 0 || bits == 0 ? "" : " · ") + (bits == 0 ? "" : bits + " Bits")));
        amount(rows, "Enchanting XP", v.get(XP_TOTAL).orElse(0L), "");
        long attempts = v.get(ATTEMPTS_TOTAL).orElse(0L), dry = v.get(DRY_ATTEMPTS).orElse(0L);
        if (attempts > 0) rows.add(Ui.row("Attempts", attempts + v.get(STAKE).orElse("")));
        if (dry > 0) rows.add(Ui.row("Since rare drop", attempts(dry) + " · " + number(v.get(DRY_XP).orElse(0L)) + " XP"));
        // The time alone, before anything was won, is no news.
        if (rows.isEmpty() || rows.size() == 1 && seconds > 0) return Element.EMPTY;
        return Ui.card("Experiments", rows.toArray(Element[]::new));
    }
}
