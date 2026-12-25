package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

/** OBSERVED in SkyHanni FannCost.kt, with formatting stripped by the menu reader. */
final class FannPatterns {
    private static final String NUMBER = "(?<amount>(?:\\d{1,3}(?:,\\d{3})+|\\d+)(?:\\.\\d+)?[kKmM]?)";
    private static final String PERCENT = "\\d+(?:\\.\\d+)?%";
    /** Every pattern below. Source: SkyHanni FannCost.kt; OBSERVED */
    static final TextPattern TITLE = TextPattern.anchored("menu.fann.title", "Training Slot ",
            "\\s*Training Slot \\d+\\s*", "Training Slot 1", "Training Slot 2", "Training Slot 3");
    static final TextPattern TOTAL = line("total", "Will earn a total of " + NUMBER + " EXP\\.?",
            "Will earn a total of 55,000 EXP", "Will earn a total of 550,000 EXP",
            "Will earn a total of 55,000 EXP.", "Will earn a total of 550,000 EXP.");
    static final TextPattern DAILY = line("daily", "EXP Per Day: " + NUMBER + "(?: \\(\\+" + PERCENT + "\\))?",
            "EXP Per Day: 1,000", "EXP Per Day: 1,230,000 (+3.4%)",
            "EXP Per Day: 1,623,000 (+9.1%)", "EXP Per Day: 55,000 (+10%)");
    static final TextPattern TIME = line("time", "Will take: (?<d>\\d+)d (?<h>\\d+)h (?<m>\\d+)m (?<s>\\d+)s",
            "Will take: 0d 0h 10m 29s", "Will take: 44d 6h 14m 40s", "Will take: 442d 14h 26m 31s");
    static final TextPattern COINS = line("coins", NUMBER + " Coins(?: \\(" + PERCENT + " off\\))?",
            "22,795.5 Coins (5% off)", "13,492,398.8 Coins", "1,000,000.3 Coins (1% off)",
            "12,345,678 Coins (5% off)");
    static final TextPattern BITS = line("bits", NUMBER + " Bits", "5,024.3 Bits", "1,000 Bits", "139 Bits");
    static final TextPattern MODE = line("mode", "▶ (?<mode>Amount of Days|Until Specific Level)",
            "▶ Amount of Days", "▶ Until Specific Level");
    static final TextPattern DAYS = line("days", "▶ (?<amount>\\d+) Days?", "▶ 1 Day", "▶ 5 Days", "▶ 20 Days");
    static final TextPattern TYPE = line("type", "▶ (?<type>Free|Light|Moderate|Expert|Ultra|Turbo!)",
            "▶ Free", "▶ Light", "▶ Moderate", "▶ Expert", "▶ Ultra", "▶ Turbo!");
    static final List<TextPattern> ALL = List.of(TITLE, TOTAL, DAILY, TIME, COINS, BITS, MODE, DAYS, TYPE);

    private FannPatterns() {}

    private static TextPattern line(String key, String body, String... examples) {
        return TextPattern.of("menu.fann." + key, "\\s*" + body + "\\s*", examples);
    }

    static boolean matches(String title) {
        var pattern = TITLE.compiled();
        if (pattern.pattern().equals(TITLE.regex()) && !title.contains(TITLE.anchor().orElseThrow())) return false;
        return pattern.matcher(title).matches();
    }
}
