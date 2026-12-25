package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.Locale;
import java.util.OptionalDouble;
import java.util.regex.Pattern;

/** Bank lines in chat. Amounts from 10,000 up come shortened ({@code 10.5k}, {@code 519M}). */
final class BankPatterns {
    private static final String COINS = "(?<coins>\\d[\\d,]*(?:\\.\\d+)?[kKmMbB]?) coins?";
    private static final String BALANCE = "\\d[\\d,]*(?:\\.\\d+)?[kKmMbB]? coins? ";

    /** Source: SkyHanni ShortenCoins.kt, LocalTransactionLedger BankDetection.kt (solo and co-op wording); OBSERVED */
    static final TextPattern MOVED = TextPattern.anchored("chat.everyday.bank_moved", " account!",
            "(?:You have )?(?<way>[Dd]eposited|[Ww]ithdrawn|[Ww]ithdrew) " + COINS
                    + "! (?:You now have|There's now) " + BALANCE + "(?:left )?in (?:your|the) account!",
            "You have withdrawn 10.5k coins! You now have 991.1M coins in your account!",
            "You have deposited 519M coins! You now have 519M coins in your account!",
            "Withdrew 1M coins! There's now 518M coins left in the account!",
            "Deposited 15.7M coins! There's now 47.4M coins in the account!");

    /** Source: SkyHanni ChatFilter.kt, LocalTransactionLedger BankInterestDetection.kt; OBSERVED */
    static final TextPattern INTEREST = TextPattern.anchored("chat.everyday.bank_interest", " as interest in your ",
            "(?:You have just received|(?<away>Since you've been away you earned)) " + COINS
                    + " as interest in your (?<account>personal|co-op) bank account!",
            "You have just received 0 coins as interest in your personal bank account!",
            "You have just received 817,420 coins as interest in your co-op bank account!",
            "Since you've been away you earned 1.2M coins as interest in your personal bank account!");

    /** Source: recording 2026-12-14-menus (tab), SkyHanni TabWidget.kt; VERIFIED */
    static final TextPattern PROJECTED = TextPattern.of("tab.everyday.bank_interest",
            "[^()]+\\((?<coins>\\d[\\d,]*(?:\\.\\d+)?[kKmMbB]?)\\)", "15 Hours (959.1k)", "14 Hours (12.1k)");

    private static final Pattern AMOUNT = Pattern.compile("([\\d,]+(?:\\.\\d+)?)([kmb]?)");

    private BankPatterns() {}

    /** Coins of a full or shortened amount. */
    static OptionalDouble coins(String text) {
        var match = AMOUNT.matcher(text.strip().toLowerCase(Locale.ROOT));
        if (!match.matches()) return OptionalDouble.empty();
        try {
            return OptionalDouble.of(Double.parseDouble(match.group(1).replace(",", "")) * unit(match.group(2)));
        } catch (NumberFormatException e) {
            return OptionalDouble.empty();
        }
    }

    /** How far the real amount may lie from the shown one: a tenth of its unit, or a coin of rounding. */
    static double slack(String text) {
        double unit = unit(text.isEmpty() ? "" : text.substring(text.length() - 1).toLowerCase(Locale.ROOT));
        return unit == 1 ? 1 : unit / 10 + 1;
    }

    private static double unit(String suffix) {
        return switch (suffix) {
            case "k" -> 1e3;
            case "m" -> 1e6;
            case "b" -> 1e9;
            default -> 1;
        };
    }
}
