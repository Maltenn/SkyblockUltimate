package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.TooltipLine;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static io.github.maltenn.skyblockultimate.api.item.TooltipLine.*;

final class FameLines {
    private static String number(long n) {
        return String.format(Locale.ROOT, "%,d", n);
    }

    static long gems(long left) {
        return Math.ceilDiv(left, 200);
    }

    private static String compact(long n) {
        if (n < 1000) return Long.toString(n);
        boolean millions = n >= 1000000;
        return BigDecimal.valueOf(n, millions ? 6 : 3).stripTrailingZeros().toPlainString() + (millions ? "M" : "k");
    }

    private static String rate(double n) {
        return String.format(Locale.ROOT, "%.3f", n);
    }

    static String rankUp(FameState s, FameState.Rates r) {
        var rank = FameLadder.find(s.rank());
        String text = s.rank();
        if (r.current() != null) text += " · Bits ×" + rate(r.current());
        else if (rank != null) text += " · Fame ×" + rank.multiplier();
        if (s.need() > 0) text += " · next " + s.next() + " at " + compact(s.need());
        return text;
    }

    static List<TooltipLine> build(FameState s, FameState.Rates r, boolean shift) {
        if (s.next().isEmpty() || s.need() <= 0) return List.of();
        if (s.total() < 0) return List.of(new TooltipLine("Next: " + s.next() + " at " + compact(s.need()) + " Fame", AQUA));
        var lines = new ArrayList<TooltipLine>();
        long left = s.left();
        if (left > 0) {
            lines.add(new TooltipLine(s.next() + " in " + (s.estimated() ? "~" : "") + number(left) + " Fame", AQUA));
            lines.add(new TooltipLine((s.estimated() ? "Spend about " : "Spend ") + number(left) + " Bits or " + number(gems(left)) + " Gems", GRAY));
            if (r.cookie() > 0) lines.add(new TooltipLine("Bits from about " + number(Math.ceilDiv(left, r.cookie())) + " cookies", GRAY));
        }
        var target = FameLadder.find(s.next());
        if (target == null || FameLadder.find(s.rank()) == null) return List.copyOf(lines);
        if (!r.invalid()) {
            String benefit = "Fame ×" + target.multiplier();
            if (r.next() != null) {
                long per = FameLadder.perCookie(r.next());
                benefit = "Bits ×" + rate(r.next()) + ", +" + number(per) + " per cookie";
                if (r.cookie() > 0 && per > r.cookie()) benefit += " (+" + number(per - r.cookie()) + ")";
            }
            lines.add(new TooltipLine("Next: " + benefit, GREEN));
        }
        if (r.nextVotes() > 0) lines.add(new TooltipLine("Votes " + r.votes() + " → " + r.nextVotes(), GREEN));
        if (shift) {
            for (var rank : FameLadder.after(s.next(), 3)) {
                String bonus = r.invalid() ? "" : r.next() == null ? " · Fame ×" + rank.multiplier()
                        : " · ×" + rate(rank.multiplier() * r.factor());
                lines.add(new TooltipLine(rank.name() + " · " + compact(rank.fame()) + bonus, GRAY));
            }
        }
        return List.copyOf(lines);
    }
}
