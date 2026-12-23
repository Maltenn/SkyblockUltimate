package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;

/**
 * The two dice and what the game charges and pays. The amounts are the fallback until the player's own dice
 * has been read. Its lore says 666.7k and 6.7M, so Feesh's 666,000 and 6,600,000 cannot be exact; these
 * are the amounts that round to the lore. Payouts: 15M and 100M in the same lore.
 */
enum DiceTier {
    NORMAL("ARCHFIEND_DICE", "Archfiend", "normal", new Terms(666_666, 15_000_000)),
    HIGH("HIGH_CLASS_ARCHFIEND_DICE", "High Class", "high", new Terms(6_666_666, 100_000_000));

    static final String DYE = "DYE_ARCHFIEND";

    record Terms(long cost, long payout) {}

    final String id;
    final String title;
    final String key;
    final Terms fallback;

    DiceTier(String id, String title, String key, Terms fallback) {
        this.id = id;
        this.title = title;
        this.key = key;
        this.fallback = fallback;
    }

    /** The terms on the dice itself; an amount the lore only rounds keeps its exact figure. */
    Terms read(SkyblockItem dice) {
        long cost = fallback.cost();
        long payout = fallback.payout();
        for (String line : dice.lore()) {
            cost = amount(DicePatterns.COST, line, cost);
            payout = amount(DicePatterns.PAYOUT, line, payout);
        }
        return new Terms(cost, payout);
    }

    private static long amount(TextPattern pattern, String line, long known) {
        var match = pattern.compiled().matcher(line);
        if (!match.matches()) return known;
        String text = match.group("coins").replace(",", "");
        double unit = switch (text.charAt(text.length() - 1)) {
            case 'k' -> 1e3;
            case 'M' -> 1e6;
            case 'B' -> 1e9;
            default -> 1;
        };
        String digits = unit == 1 ? text : text.substring(0, text.length() - 1);
        int dot = digits.indexOf('.');
        if (dot != digits.lastIndexOf('.') || dot == digits.length() - 1) return known;
        double shown = Double.parseDouble(digits) * unit;
        double step = unit / Math.pow(10, dot < 0 ? 0 : digits.length() - dot - 1);
        return shown <= 0 || Math.abs(shown - known) <= step / 2 ? known : Math.round(shown);
    }
}
