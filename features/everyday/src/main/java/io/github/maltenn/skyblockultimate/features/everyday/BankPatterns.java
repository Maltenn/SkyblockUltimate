package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;

/**
 * The bank's chat lines, menus and tab lines. No reference mod reads the menus: every example there is from our own
 * recording. Amounts in chat come shortened from 10,000 up ({@code 10.5k}, {@code 519M}).
 */
final class BankPatterns {
    private static final String AMOUNT = "[0-9][0-9,]*(?:\\.[0-9]+)?[kMBT]?";

    /** Source: SBU 2026-12-14-menus, Deposit Coins; VERIFIED */
    static final TextPattern BALANCE = TextPattern.of("everyday.bank.balance",
            "Current balance: (?<coins>" + AMOUNT + ")", "Current balance: 912,345,678.9", "Current balance: 12,345,678.9");
    /** Source: SBU 2026-12-14-menus, Deposit Coins; VERIFIED */
    static final TextPattern FIRST = TextPattern.of("everyday.bank.first",
            "for your first (?<millions>[0-9]+(?:\\.[0-9]+)?) million banked coins\\.",
            "for your first 10 million banked coins.", "for your first 2 million banked coins.");
    /** Source: SBU 2026-12-14-menus, Information and the account upgrades; VERIFIED */
    static final TextPattern LIMIT = TextPattern.of("everyday.bank.limit",
            "(?:Balance limit|Max balance): (?<coins>" + AMOUNT + ")(?: (?<unit>Million|Billion|Trillion))?(?: Coins)?",
            "Balance limit: 6 Billion", "Balance limit: 1.2 Billion", "Max balance: 50 Million Coins");
    /** The second rate is the first one with the Museum bonus. Source: SBU 2026-12-14-menus; VERIFIED */
    static final TextPattern BRACKET = TextPattern.of("everyday.bank.bracket",
            "(?:First|From (?<from>" + AMOUNT + ") to) (?<to>" + AMOUNT + ") coins yields (?<base>[0-9.]+)%"
                    + "(?: (?<now>[0-9.]+)%)? interest\\.",
            "First 10M coins yields 2% 2.8% interest.", "From 160M to 5.2B coins yields 0.01% 0.014% interest.",
            "First 10M coins yields 2% interest.", "From 5.2B to 55.2B coins yields 0.001% interest.");
    /** Source: SBU 2026-12-14-menus; VERIFIED */
    static final TextPattern MOST = TextPattern.of("everyday.bank.most",
            "Max interest: (?<coins>" + AMOUNT + ")", "Max interest: 1,400,000", "Max interest: 350,000");
    /** Source: SBU 2026-12-14-menus, the line under Max interest; VERIFIED */
    static final TextPattern MOST_AT = TextPattern.of("everyday.bank.most_at",
            "\\(With (?<coins>" + AMOUNT + ") balance\\)", "(With 5,160,000,000 balance)", "(With 15,000,000 balance)");
    /** Source: SBU 2026-12-14-menus, Information; VERIFIED */
    static final TextPattern MENU_INTEREST = TextPattern.of("everyday.bank.projected",
            "Projected: (?<coins>" + AMOUNT + ") coins(?: \\([0-9.]+%\\))?",
            "Projected: 812,345.6 coins (0.089%)", "Projected: 123,456.7 coins (0.35%)");
    /** Source: SBU 2026-12-14-menus, Bank Account Upgrades; VERIFIED */
    static final TextPattern CURRENT = TextPattern.of("everyday.bank.current",
            "This is your account!", "This is your account!");
    /** Source: SBU 2026-12-14-menus, Palatial Account; VERIFIED */
    static final TextPattern COST_COINS = TextPattern.of("everyday.bank.cost_coins",
            "(?<coins>" + AMOUNT + ") Coins", "200,000,000 Coins");
    /** Source: SBU 2026-12-14-menus, Palatial Account; VERIFIED */
    static final TextPattern COST_ITEM = TextPattern.of("everyday.bank.cost_item",
            "(?<item>.+) x(?<count>[0-9][0-9,]*)", "Enchanted Gold Block x200");
    /**
     * The value of the Profile widget's Bank line; amounts in the examples are made up. Source: SBU 2026-12-14_09-51-05 and
     * 2026-12-17_14-17-23; VERIFIED in a co-op. One amount alone (no co-op): SkyHanni TabWidget.kt; OBSERVED
     */
    static final TextPattern TAB = TextPattern.of("everyday.bank.tab",
            "(?<main>" + AMOUNT + "|\\.\\.\\.)(?: / (?<own>" + AMOUNT + "|\\.\\.\\.))?",
            "912.3M / 12.3M", "... / 12.3M", "1B / 12.3M", "24.6M");
    /** Source: SkyHanni PurseApi.kt, Skyblocker Utils.java; OBSERVED */
    static final TextPattern PIGGY = TextPattern.of("everyday.bank.piggy",
            "Piggy: [0-9].*", "Piggy: 423,085,766", "Piggy: 1,234.5 (-12.5)");

    private static final String COINS = "(?<coins>\\d[\\d,]*(?:\\.\\d+)?[kKmMbB]?) coins?";
    private static final String NOW = "\\d[\\d,]*(?:\\.\\d+)?[kKmMbB]? coins? ";

    /** Source: SkyHanni ShortenCoins.kt, LocalTransactionLedger BankDetection.kt (solo and co-op wording); OBSERVED */
    static final TextPattern MOVED = TextPattern.anchored("chat.everyday.bank_moved", " account!",
            "(?:You have )?(?<way>[Dd]eposited|[Ww]ithdrawn|[Ww]ithdrew) " + COINS
                    + "! (?:You now have|There's now) " + NOW + "(?:left )?in (?:your|the) account!",
            "You have withdrawn 10.5k coins! You now have 991.1M coins in your account!",
            "You have deposited 519M coins! You now have 519M coins in your account!",
            "Withdrew 1M coins! There's now 518M coins left in the account!",
            "Deposited 15.7M coins! There's now 47.4M coins in the account!");

    /** Source: SkyHanni ChatFilter.kt, LocalTransactionLedger BankInterestDetection.kt; OBSERVED */
    static final TextPattern INTEREST = TextPattern.anchored("chat.everyday.bank_interest", " as interest in your ",
            "(?:You have just received|(?<away>Since you've been away you earned)) " + COINS
                    + " as interest in your (?<account>personal|co-op) bank account!",
            "You have just received 0 coins as interest in your personal bank account!",
            "You have just received 812,345 coins as interest in your co-op bank account!",
            "Since you've been away you earned 1.2M coins as interest in your personal bank account!");

    /** Source: recording 2026-12-14-menus (tab), SkyHanni TabWidget.kt; VERIFIED */
    static final TextPattern TAB_INTEREST = TextPattern.of("tab.everyday.bank_interest",
            "[^()]+\\((?<coins>\\d[\\d,]*(?:\\.\\d+)?[kKmMbB]?)\\)", "15 Hours (812.3k)", "14 Hours (12.1k)");

    private BankPatterns() {}

    static Matcher find(TextPattern pattern, MenuItem item) {
        for (String line : item.lore()) {
            Matcher match = pattern.compiled().matcher(line.strip());
            if (match.matches()) return match;
        }
        return null;
    }

    /** Coins of a full or shortened amount; -1 for the dots Hypixel shows while it loads a balance. */
    static double coins(String text) {
        if (text == null || text.isEmpty() || text.startsWith(".")) return -1;
        double unit = unit(text);
        String digits = text.replace(",", "");
        return Double.parseDouble(unit == 1 ? digits : digits.substring(0, digits.length() - 1)) * unit;
    }

    /** How far the real amount may lie from the shown one: a tenth of its unit, or a coin of rounding. */
    static double slack(String text) {
        double unit = unit(text);
        return unit == 1 ? 1 : unit / 10 + 1;
    }

    private static double unit(String text) {
        return text.isEmpty() ? 1 : switch (text.charAt(text.length() - 1)) {
            case 'k', 'K' -> 1e3;
            case 'm', 'M' -> 1e6;
            case 'b', 'B' -> 1e9;
            case 'T' -> 1e12;
            default -> 1;
        };
    }

    static double limit(MenuItem item) {
        Matcher match = find(LIMIT, item);
        if (match == null) return -1;
        String unit = match.group("unit");
        return coins(match.group("coins")) * (unit == null ? 1 : switch (unit.toLowerCase(Locale.ROOT)) {
            case "million" -> 1e6;
            case "billion" -> 1e9;
            default -> 1e12;
        });
    }

    /** What an item says about interest, or null when it has no complete list of brackets. */
    static BankRules rules(MenuItem item) {
        var brackets = new java.util.ArrayList<BankRules.Bracket>();
        double boost = 1;
        double start = 0;
        for (String line : item.lore()) {
            Matcher match = BRACKET.compiled().matcher(line.strip());
            if (!match.matches()) continue;
            double from = match.group("from") == null ? 0 : coins(match.group("from"));
            double end = coins(match.group("to"));
            double rate = Double.parseDouble(match.group("base")) / 100;
            // A line that does not follow the one before it is not the list we know.
            if (from != start || end <= start || rate <= 0) return null;
            if (brackets.isEmpty() && match.group("now") != null) {
                boost = Double.parseDouble(match.group("now")) / 100 / rate;
            }
            brackets.add(new BankRules.Bracket(end, rate));
            start = end;
        }
        if (brackets.isEmpty()) return null;
        // "5.2B" is 5,160,000,000: the line below the list has the last end in full.
        Matcher full = find(MOST_AT, item);
        if (full != null) {
            var last = brackets.removeLast();
            double end = coins(full.group("coins"));
            if (Math.abs(end - last.end()) > last.end() * 0.02) return null;
            brackets.add(new BankRules.Bracket(end, last.rate()));
        }
        var base = new BankRules(List.copyOf(brackets), 1);
        Matcher most = find(MOST, item);
        // The most the account pays has the bonus in it, and more digits than the rates.
        if (most != null) boost = coins(most.group("coins")) / base.interest(start * 2, 1);
        return boost >= 0.99 && boost < 10 ? new BankRules(base.brackets(), boost) : null;
    }
}
