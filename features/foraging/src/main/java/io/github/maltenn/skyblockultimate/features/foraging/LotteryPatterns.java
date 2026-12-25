package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.Locale;

final class LotteryPatterns {
    private static final String NUMBER = "\\d[\\d,]*(?:\\.\\d+)?[kKmMbB]?";
    private static final String ICON = "\\s*(?:[^\\p{L}\\p{N}\\s]\\s*)?";

    /** Source: Skyblocker LotteryFilter.java and BeekeeperFilter.java, SkyHanni ChatFilter.kt, live recording (Lottery); VERIFIED */
    static final TextPattern HEADER = TextPattern.anchored("chat.foraging.daily_perk_new_day", "buff changed!",
            "New day! Your (?<perk>Lottery|Beekeeper|Sky Mall) buff changed!",
            "New day! Your Lottery buff changed!", "New day! Your Beekeeper buff changed!",
            "New day! Your Sky Mall buff changed!");
    /** Source: SkyHanni HotxPatterns.kt misc.hotx.perk.generic, live recording; VERIFIED */
    static final TextPattern BUFF = TextPattern.anchored("chat.foraging.daily_perk_buff", "New buff: ",
            "\\s*New buff: (?<text>.+)", "New buff: Gain +10\uE023 Sweep.",
            "New buff: Gain +50\uE054 Helix Fortune.", "New buff: Gain +50 ☘ Fig Fortune.",
            "New buff: Gain +5% ∮ Sweep.");
    /** Source: SkyHanni HotfApi.kt LotteryPerk, Skyblocker LotteryFilterTest.java, live recording (Sweep, Helix Fortune); VERIFIED */
    static final TextPattern LOTTERY = TextPattern.of("foraging.lottery_kind",
            "Gain (?<amount>\\+" + NUMBER + "%?)" + ICON + "(?<kind>Sweep|(?:Mangrove|Fig|Helix) Fortune)\\.",
            "Gain +10\uE023 Sweep.", "Gain +50☘ Mangrove Fortune.", "Gain +50☘ Fig Fortune.",
            "Gain +50\uE054 Helix Fortune.", "Gain +5% ∮ Sweep.");
    /** Source: SkyHanni HotfApi.kt BeekeeperPerk; OBSERVED */
    static final TextPattern BEEKEEPER = TextPattern.of("foraging.beekeeper_kind",
            "(?<kind>Honeyhives refill (?<refill>" + NUMBER + "%?) faster"
            + "|Trees lathered with Honeycomb attract" + ICON + "Critters? (?<speed>" + NUMBER + "%?) faster"
            + "|Gain (?<comb>" + NUMBER + "x) Honeycomb from Honeyhives and Trees lathered with Honeycomb"
            + "|Trees lathered with Honeycomb have a (?<second>" + NUMBER + "%?) chance to attract a second"
            + ICON + "Critters?)\\.",
            "Honeyhives refill 20% faster.", "Trees lathered with Honeycomb attract Critters 20% faster.",
            "Gain 2x Honeycomb from Honeyhives and Trees lathered with Honeycomb.",
            "Trees lathered with Honeycomb have a 25% chance to attract a second Critter.");
    /** Source: SkyHanni HotxPatterns.kt misc.hotx.perk.item.before; OBSERVED */
    static final TextPattern CURRENT = TextPattern.of("menu.foraging.daily_perk_current",
            "Your Current Effect", "Your Current Effect");
    /** Source: SkyHanni HotxPatterns.kt misc.hotx.perk.generic; OBSERVED */
    static final TextPattern BULLET = TextPattern.of("menu.foraging.daily_perk_bullet",
            "\\s*■ (?<text>.+)", "■ Gain +50 ☘ Mangrove Fortune.", "■ Gain +5% ∮ Sweep.");

    static DailyRoll parse(String text, long day) {
        var stat = LOTTERY.compiled().matcher(text);
        if (stat.matches()) {
            String name = stat.group("kind");
            return new DailyRoll(name.replace(" Fortune", "").toLowerCase(Locale.ROOT),
                    stat.group("amount") + " " + name, day, false, false);
        }
        var bee = BEEKEEPER.compiled().matcher(text);
        if (!bee.matches()) return DailyRoll.EMPTY;
        if (bee.group("refill") != null)
            return new DailyRoll("refill", "Beekeeper +" + bee.group("refill"), day, false, false);
        if (bee.group("speed") != null)
            return new DailyRoll("critter_speed", "Critters " + bee.group("speed") + " faster", day, false, false);
        if (bee.group("comb") != null)
            return new DailyRoll("honeycomb", bee.group("comb") + " Honeycomb", day, false, false);
        return new DailyRoll("second_critter", bee.group("second") + " second Critter", day, false, false);
    }

    static String tidy(String text) {
        StringBuilder result = new StringBuilder();
        text.codePoints().filter(c -> Character.getType(c) != Character.PRIVATE_USE).forEach(result::appendCodePoint);
        String label = result.toString().strip().replace("  ", " ");
        if (label.startsWith("Gain ")) label = label.substring(5);
        return label.endsWith(".") ? label.substring(0, label.length() - 1) : label;
    }
}
