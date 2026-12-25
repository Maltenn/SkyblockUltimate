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
        return line.label() + (line.count() > 1 || RewardPricer.BOTTLES.containsValue(line.label())
                ? " ×" + line.count() : "");
    }

    static String value(RewardPricer.Priced line) {
        if (line.each() == 0) return "no price";
        String amount = number(line.value());
        return switch (line.note()) {
            case "" -> amount;
            case "~" -> "~" + amount;
            default -> amount + " · " + line.note();
        };
    }

    static String total(RewardPricer.Quote quote) {
        if (!quote.npc()) return number(quote.loot());
        if (quote.unpriced() && quote.loot() == 0) return "unknown";
        return number(quote.loot()) + (quote.unpriced() ? "+" : "") + " NPC";
    }

    private static void rewards(List<Element> rows, RewardPricer.Quote quote) {
        for (var line : quote.lines()) rows.add(Ui.row(label(line), value(line)));
        for (var xp : quote.experience()) {
            rows.add(Ui.row((xp.source().isEmpty() ? "Enchanting" : xp.source()) + " XP", number(xp.amount())));
        }
        rows.add(Ui.row("Total value", total(quote), Tone.ACCENT));
    }

    static Element hover(RewardPricer.Quote quote, DryStreak dry, SuperpairsTier tier, long unclaimed, Optional<String> pet) {
        var rows = new ArrayList<Element>();
        rewards(rows, quote);
        String guardian = pet.filter(p -> !p.isBlank()).map(p -> p.equalsIgnoreCase("Guardian")
                ? " · Guardian out" : " · Guardian not out").orElse("");
        rows.add(Ui.row("Since rare drop", dry.attempts() + " attempts · " + number(dry.xp()) + " XP" + guardian));
        rows.add(Ui.row("Longest without one", dry.best() + " attempts"));
        if (dry.missed() > 0) rows.add(Ui.row("Seen but not matched", Long.toString(dry.missed())));
        if (tier != SuperpairsTier.UNKNOWN) {
            rows.add(Ui.row(tier.label(), dry.byTier().get(tier) + " attempts · longest " + dry.best(tier)));
        }
        if (unclaimed > 0) rows.add(Ui.row("Rewards not claimed", Long.toString(unclaimed)));
        return Ui.card("Rewards", rows.toArray(Element[]::new));
    }

    static Element panel(ValueReader v, RewardPricer.Quote quote) {
        if (!v.get(VISIBLE).orElse(false)) return Element.EMPTY;
        var rows = new ArrayList<Element>();
        if (quote != null) {
            rows.add(Ui.row("Rewards", "", Tone.ACCENT));
            rewards(rows, quote);
        }
        long profit = v.get(PROFIT_SESSION).orElse(0L);
        String source = v.get(NPC).orElse(false) ? " NPC" : "";
        rows.add(Ui.row("Session profit", number(profit) + source, profit >= 0 ? Tone.SUCCESS : Tone.DANGER));
        rows.add(Ui.row("All time profit", number(v.get(PROFIT_TOTAL).orElse(0L)), Tone.NEUTRAL));
        rows.add(Ui.row("Profit per attempt", number(v.get(PER_ATTEMPT).orElse(0L))));
        long hourly = v.get(PROFIT_PER_HOUR).orElse(0L);
        if (hourly != 0) rows.add(Ui.row("Profit per hour", number(hourly) + source));
        long seconds = v.get(SECONDS_TOTAL).orElse(0L);
        if (seconds > 0) rows.add(Ui.row("Time spent", SkyblockCalendar.countdown(Duration.ofSeconds(seconds))));
        rows.add(Ui.row("Loot value", number(v.get(LOOT_TOTAL).orElse(0L)) + source));
        rows.add(Ui.row("Cost", number(v.get(COSTS_TOTAL).orElse(0L)) + " coins · " + v.get(BITS_TOTAL).orElse(0L) + " Bits"));
        rows.add(Ui.row("Enchanting XP", number(v.get(XP_TOTAL).orElse(0L))));
        rows.add(Ui.row("Attempts", v.get(ATTEMPTS_TOTAL).orElse(0L) + v.get(STAKE).orElse("")));
        rows.add(Ui.row("Since rare drop", v.get(DRY_ATTEMPTS).orElse(0L) + " attempts · " + number(v.get(DRY_XP).orElse(0L)) + " XP"));
        return Ui.card("Experiments", rows.toArray(Element[]::new));
    }
}
