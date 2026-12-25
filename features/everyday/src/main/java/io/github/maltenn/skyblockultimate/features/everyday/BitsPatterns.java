package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;
import java.util.regex.Matcher;

final class BitsPatterns {
    private static final String NUMBER = "(?<amount>\\d{1,12}|\\d{1,3}(?:,\\d{3}){1,3})";
    private static final String RANK = "(?<rank>\\p{L}+(?: \\p{L}+)*)";
    /** Source: SkyHanni BitsApi.kt; OBSERVED */
    static final TextPattern COOKIE = TextPattern.anchored("bits.consumed", "consumed a Booster Cookie",
            "You consumed a Booster Cookie!.*", "You consumed a Booster Cookie!", "You consumed a Booster Cookie! +4d",
            "You consumed a Booster Cookie! Yummy!",
            "You consumed a Booster Cookie! Divine!");
    /** Source: SkyHanni BitsApi.kt; OBSERVED */
    static final TextPattern BONUS = TextPattern.anchored("bits.compounded", "Bits Available",
            "You gained " + NUMBER + " Bits Available compounded from all your previously eaten cookies!(?: Click here to open cookie menu!)?",
            "You gained 17,664 Bits Available compounded from all your previously eaten cookies!",
            "You gained 17,664 Bits Available compounded from all your previously eaten cookies! Click here to open cookie menu!");
    /** Source: SkyHanni BitsApi.kt; OBSERVED */
    static final TextPattern UP = TextPattern.anchored("bits.rank_up", "FAME RANK UP",
            "\\s*FAME RANK UP +" + RANK + "\\s*", "  FAME RANK UP Famous Player",
            "  FAME RANK UP Statesperson");
    /** Source: SkyHanni BitsApi.kt; OBSERVED */
    private static final TextPattern AVAILABLE = TextPattern.of("bits.pool", "Bits Available: " + NUMBER + "(?:\\s*[^\\d,\\s].*)?",
            "Bits Available: 19,176", "Bits Available: 0",
            "Bits Available: 19,176 (available)", "Bits Available: 19,176(+4,800)");
    /** Source: SkyHanni BitsApi.kt; OBSERVED */
    private static final TextPattern PURSE = TextPattern.of("bits.purse",
            "Bits Purse: (?<amount>\\d{1,3}(?:\\.\\d{3}){1,3}|\\d{1,12}|\\d{1,3}(?:,\\d{3}){1,3})", "Bits Purse: 283,149",
            "Bits Purse: 283.149");
    /** Source: SkyHanni BitsApi.kt; OBSERVED */
    private static final TextPattern FAME_ITEM = TextPattern.of("bits.fame_item",
            "Fame Rank|Community Shop", "Fame Rank", "Community Shop");
    /** Source: SkyHanni BitsApi.kt; OBSERVED */
    private static final TextPattern FAME = TextPattern.of("bits.rank", "(?:Your rank|Fame Rank|Rank): " + RANK,
            "Your rank: Attaché", "Fame Rank: Citizen", "Rank: New Player",
            "Fame Rank: Attaché");
    /** Source: SkyHanni BitsApi.kt; OBSERVED */
    private static final TextPattern OFF = TextPattern.of("bits.inactive", "(?:Status: Not active!?|You do not currently have a|Booster Cookie active!)", "Status: Not active!",
            "You do not currently have a",
            "Booster Cookie active!");
    /** Source: SkyHanni BitsApi.kt; OBSERVED */
    private static final TextPattern DURATION = TextPattern.of("bits.duration",
            "Duration: (?=\\d)(?:(?<y>\\d{1,4})y *)?(?:(?<d>\\d{1,6})d *)?(?:(?<h>\\d{1,5})h *)?"
                    + "(?:(?<m>\\d{1,5})m *)?(?:(?<s>\\d{1,5})s)?",
            "Duration: 140d 8h 35m 36s", "Duration: 2h");
    /** Source: SkyHanni BitsPerCookieVisual.kt (amountPattern); OBSERVED */
    private static final TextPattern AMOUNT = TextPattern.of("bits.amount", "Amount: " + NUMBER + "x?(?: .*)?", "Amount: 3x",
            "Amount: 1x",
            "Amount: 3");
    /** Source: SkyHanni BitsPerCookieVisual.kt; OBSERVED */
    private static final TextPattern STACK = TextPattern.of("bits.stack", "Booster Cookie x" + NUMBER + "(?: .*)?", "Booster Cookie x3",
            "Booster Cookie x3 (3x)", "Booster Cookie x6");
    /** Source: live recording 2026-12-14 (the Bits icon of the Booster Cookie menu); VERIFIED */
    private static final TextPattern PER_COOKIE = TextPattern.of("bits.per_cookie_line",
            "Per Cookie: \\+" + NUMBER + " bits available", "Per Cookie: +12,442 bits available",
            "Per Cookie: +4,800 bits available");
    static final List<TextPattern> ALL = List.of(COOKIE, BONUS, UP, AVAILABLE, PURSE, FAME_ITEM, FAME, OFF, DURATION, AMOUNT, STACK,
            PER_COOKIE);

    private BitsPatterns() {}

    /** Live recording 2026-12-14: the Booster Cookie of the SkyBlock Menu. */
    private static final int COOKIE_SLOT = 51;

    /** {@code perCookie}: what the game says one cookie gives, with every bonus in it. */
    record Reading(Long available, Long seconds, Long purse, String rank, Long perCookie) {}

    static Reading read(Menu menu) {
        if (menu.items().isEmpty()) return null; // Opening packet precedes contents.
        boolean sky = menu.type().equals("skyblock_menu");
        if (!sky && !menu.type().equals("community_shop") && !menu.type().equals("booster_cookie")) return null;
        var item = menu.item(sky ? "Booster Cookie" : "Bits");
        // Another item in its place says there is no cookie. An empty place says nothing yet: the menu is still
        // arriving, or the cookie was clicked and is gone until the server puts it back.
        if (sky && item.isEmpty()) return menu.item(COOKIE_SLOT).isEmpty() ? null : new Reading(0L, 0L, null, null, null);
        List<String> lore = item.map(i -> i.lore()).orElse(List.of());
        Long seconds = null;
        String rank = null;
        if (sky) {
            Matcher time = find(DURATION, lore);
            if (find(OFF, lore) != null) seconds = 0L;
            else if (time != null) seconds = (((part(time, "y") * 365 + part(time, "d")) * 24
                    + part(time, "h")) * 60 + part(time, "m")) * 60 + part(time, "s");
        } else {
            Matcher fame = find(FAME, menu.items().stream()
                    .filter(i -> FAME_ITEM.compiled().matcher(i.name()).matches())
                    .flatMap(i -> i.lore().stream()).toList());
            // The buff state sits on the Booster Cookie stack of these menus, not on the Bits stack (SkyHanni BitsApi).
            List<String> cookie = menu.item("Booster Cookie").map(i -> i.lore()).orElse(List.of());
            Matcher time = find(DURATION, cookie);
            if (find(OFF, cookie) != null) seconds = 0L;
            else if (time != null) seconds = (((part(time, "y") * 365 + part(time, "d")) * 24
                    + part(time, "h")) * 60 + part(time, "m")) * 60 + part(time, "s");
            if (fame != null) rank = fame.group("rank");
        }
        return new Reading(amount(AVAILABLE, lore), seconds, sky ? null : amount(PURSE, lore), rank,
                sky ? null : amount(PER_COOKIE, lore));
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
        return match == null ? null : Long.valueOf(match.group("amount").replace(",", "").replace(".", ""));
    }

    private static Matcher find(TextPattern pattern, List<String> lines) {
        for (String line : lines) {
            Matcher match = pattern.compiled().matcher(line.strip());
            if (match.matches()) return match;
        }
        return null;
    }
}
