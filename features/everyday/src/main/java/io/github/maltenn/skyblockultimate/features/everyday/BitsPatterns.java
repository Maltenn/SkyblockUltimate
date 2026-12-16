package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;
import java.util.regex.Matcher;

/** All wording unverified pending a live capture. */
final class BitsPatterns {
    private static final String NUMBER = "(?<amount>\\d{1,12}|\\d{1,3}(?:,\\d{3}){1,3})";
    private static final String RANK = "(?<rank>\\p{L}+(?: \\p{L}+)*)";
    static final TextPattern COOKIE = TextPattern.anchored("bits.consumed", "consumed a Booster Cookie",
            "You consumed a Booster Cookie!.*", "You consumed a Booster Cookie!", "You consumed a Booster Cookie! +4d");
    static final TextPattern BONUS = TextPattern.anchored("bits.compounded", "Bits Available",
            "You gained " + NUMBER + " Bits Available compounded from all your previously eaten cookies!",
            "You gained 17,664 Bits Available compounded from all your previously eaten cookies!");
    static final TextPattern UP = TextPattern.anchored("bits.rank_up", "FAME RANK UP",
            "\\s*FAME RANK UP +" + RANK + "\\s*", "  FAME RANK UP Famous Player");
    private static final TextPattern AVAILABLE = TextPattern.of("bits.pool", "Bits Available: " + NUMBER,
            "Bits Available: 19,176", "Bits Available: 0");
    private static final TextPattern PURSE = TextPattern.of("bits.purse", "Bits Purse: " + NUMBER, "Bits Purse: 283,149");
    private static final TextPattern FAME = TextPattern.of("bits.rank", "(?:Your rank|Fame Rank|Rank): " + RANK,
            "Your rank: Attaché", "Fame Rank: Citizen", "Rank: New Player");
    private static final TextPattern OFF = TextPattern.of("bits.inactive", "Status: Not active!?", "Status: Not active!");
    private static final TextPattern DURATION = TextPattern.of("bits.duration",
            "Duration: (?=\\d)(?:(?<y>\\d{1,4})y *)?(?:(?<d>\\d{1,6})d *)?(?:(?<h>\\d{1,5})h *)?"
                    + "(?:(?<m>\\d{1,5})m *)?(?:(?<s>\\d{1,5})s)?",
            "Duration: 140d 8h 35m 36s", "Duration: 2h");
    private static final TextPattern AMOUNT = TextPattern.of("bits.amount", "Amount: " + NUMBER + "x", "Amount: 3x");
    private static final TextPattern STACK = TextPattern.of("bits.stack", "Booster Cookie x" + NUMBER, "Booster Cookie x3");
    static final List<TextPattern> ALL = List.of(COOKIE, BONUS, UP, AVAILABLE, PURSE, FAME, OFF, DURATION, AMOUNT, STACK);

    private BitsPatterns() {}

    record Reading(Long available, Long seconds, Long purse, String rank) {}

    static Reading read(Menu menu) {
        if (menu.items().isEmpty()) return null; // Opening packet precedes contents.
        boolean sky = menu.type().equals("skyblock_menu");
        if (!sky && !menu.type().equals("community_shop") && !menu.type().equals("booster_cookie")) return null;
        var item = menu.item(sky ? "Booster Cookie" : "Bits");
        if (sky && item.isEmpty()) return new Reading(0L, 0L, null, null);
        List<String> lore = item.map(i -> i.lore()).orElse(List.of());
        Long seconds = null;
        String rank = null;
        if (sky) {
            Matcher time = find(DURATION, lore);
            if (find(OFF, lore) != null) seconds = 0L;
            else if (time != null) seconds = (((part(time, "y") * 365 + part(time, "d")) * 24
                    + part(time, "h")) * 60 + part(time, "m")) * 60 + part(time, "s");
        } else {
            Matcher fame = find(FAME, menu.item("Fame Rank").map(i -> i.lore()).orElse(List.of()));
            if (fame != null) rank = fame.group("rank");
        }
        return new Reading(amount(AVAILABLE, lore), seconds, sky ? null : amount(PURSE, lore), rank);
    }

    static long count(SkyblockItem item) {
        Long n = amount(AMOUNT, item.lore());
        if (n == null) n = amount(STACK, item.lore());
        return n == null || n <= 0 ? item.count() : n;
    }

    private static long part(Matcher time, String unit) {
        return time.group(unit) == null ? 0 : Long.parseLong(time.group(unit));
    }

    private static Long amount(TextPattern pattern, List<String> lines) {
        Matcher match = find(pattern, lines);
        return match == null ? null : Long.valueOf(match.group("amount").replace(",", ""));
    }

    private static Matcher find(TextPattern pattern, List<String> lines) {
        for (String line : lines) {
            Matcher match = pattern.compiled().matcher(line.strip());
            if (match.matches()) return match;
        }
        return null;
    }
}
