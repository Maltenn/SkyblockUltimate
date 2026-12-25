package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.item.ProductNames;
import io.github.maltenn.skyblockultimate.api.text.TextMatch;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Function;
import java.util.regex.Matcher;

final class GiftPatterns {
    private GiftPatterns() {}

    private static final String NUMBER = "[0-9][0-9,]{0,17}";
    private static final String RANK = "(?:\\[[^\\]]+\\] )?";
    private static final String LEVEL = "(?<tier>[IVXLCDM]+)";

    /** Source: Recording 2026-12-17_15-46-38, SkyHanni GiftProfitTracker.kt; VERIFIED */
    static final TextPattern REWARD = TextPattern.anchored("chat.gift.reward", " gift with ",
            "(?<rarity>COMMON|RARE|SWEET|SANTA|PARTY)(?: TIER)?! (?<reward>.+) gift with "
                    + RANK + "(?<partner>.+)!",
            "COMMON! +500 Enchanting XP gift with [MVP+] paysley!",
            "COMMON! +500 Combat XP gift with [MVP+] m640!",
            "COMMON! +500 Enchanting XP gift with CreationV3!",
            "COMMON! +500 Combat XP gift with [VIP] sn0wfxll!",
            "RARE! +5,000 Coins gift with [MVP+] kizzazz!",
            "COMMON! +5,000 Coins gift with [VIP] Deato_Wez!",
            "RARE! +20,000 Coins gift with [VIP+] Grazma!",
            "SWEET! +100,000 Coins gift with [VIP] Destrudot!",
            "RARE! Foraging XP Boost III Potion gift with [MVP+] m640!",
            "RARE! Farming XP Boost III Potion gift with gay_player!",
            "RARE! Enchanting XP Boost III Potion gift with cfitz24!",
            "RARE! Scavenger IV gift with Alex!", "RARE! Looting IV gift with Alex!",
            "RARE! Luck VI gift with Alex!", "SWEET! Snow Suit Helmet gift with [MVP++] FearNotMyName!",
            "RARE! ◆ Ice Rune gift with [MVP++] TravisScotties!",
            "SWEET! Snow Suit Chestplate gift with Sanstin21!",
            "SANTA TIER! Cryopowder Shard gift with MicrosoftDotInc!",
            "PARTY TIER! Cryopowder Shard gift with MicrosoftDotInc!");

    /** Source: Recording 2026-12-17_15-46-38, SkyHanni GiftProfitTracker.kt; VERIFIED */
    static final TextPattern COINS = TextPattern.of("chat.gift.reward_coins", "\\+(?<amount>" + NUMBER + ") Coins",
            "+5,000 Coins", "+20,000 Coins", "+100,000 Coins");
    /** Source: Recording 2026-12-17_15-46-38, SkyHanni GiftProfitTracker.kt; VERIFIED */
    static final TextPattern XP = TextPattern.of("chat.gift.reward_xp",
            "\\+(?<amount>" + NUMBER + ") (?<skill>[\\w ]+) XP", "+500 Combat XP", "+500 Enchanting XP");
    /** Source: Recording 2026-12-17_15-46-38, SkyHanni GiftProfitTracker.kt; VERIFIED */
    static final TextPattern POTION = TextPattern.of("chat.gift.reward_potion",
            "(?<skill>[\\w ]+) XP Boost " + LEVEL + " Potion",
            "Foraging XP Boost III Potion", "Farming XP Boost III Potion", "Enchanting XP Boost III Potion");
    /** Source: SkyHanni GiftProfitTracker.kt misc.gifting.reward.enchantmentbook; OBSERVED */
    static final TextPattern BOOK = TextPattern.of("chat.gift.reward_book", "(?<name>.+) " + LEVEL,
            "Scavenger IV", "Looting IV", "Luck VI");
    /** Source: Recording 2026-12-17_15-46-38, SkyHanni GiftProfitTracker.kt; VERIFIED */
    static final TextPattern RUNE = TextPattern.of("chat.gift.reward_rune", "◆ Ice Rune", "◆ Ice Rune");
    /** Source: no reference; UNVERIFIED */
    static final TextPattern STACK = TextPattern.of("chat.gift.reward_stack",
            "(?:(?<before>" + NUMBER + ")x (?<first>.+)|(?<last>.+) x(?<after>" + NUMBER + "))",
            "2x Cryopowder Shard", "Cryopowder Shard x2");
    /** Source: SkyHanni GiftProfitTracker.kt misc.gifting.reward.northstars; OBSERVED */
    static final TextPattern STARS = TextPattern.anchored("chat.gift.north_stars", " North Star",
            "EXTRA! \\+(?<amount>" + NUMBER + ") North Stars?",
            "EXTRA! +5 North Stars", "EXTRA! +4 North Stars", "EXTRA! +1 North Star");
    /** Source: SkyHanni UniqueGiftingOpportunitiesFeatures.kt event.winter.uniquegifts.gifted.colorless; OBSERVED */
    static final TextPattern UNIQUE = TextPattern.anchored("chat.gift.unique", "Unique Gift given!",
            "\\+1 Unique Gift given! To " + RANK + "(?<player>.+)!", "+1 Unique Gift given! To oBlazin!");
    /**
     * The sign alone on a stand over a player, green before your first gift to them and red after it. As an emblem in a
     * name it is gold. Source: SkyHanni UniqueGiftingOpportunitiesFeatures.kt HAS_GIFTED_NAMETAG; OBSERVED
     */
    static final TextPattern SIGN = TextPattern.of("mob.gift.sign", "ꤥ", "ꤥ");
    /** Source: SkyHanni GiftProfitTracker.kt spamPatterns; OBSERVED */
    static final TextPattern REFUNDED = TextPattern.anchored("chat.gift.refunded", "gift refunded!",
            "[^:]+ disconnected, gift refunded!", "oBlazin disconnected, gift refunded!");
    /** Source: SkyHanni GiftProfitTracker.kt spamPatterns; OBSERVED */
    static final TextPattern WRONG = TextPattern.anchored("chat.gift.wrong_player", "This gift is for ",
            "This gift is for .+, sorry!", "This gift is for oBlazin, sorry!");
    /** Source: SkyHanni UniqueGiftCounter.kt event.winter.uniqugifts.counter.amount; OBSERVED */
    static final TextPattern GENEROW = TextPattern.of("menu.gift.generow", "Generow", "Generow");
    /** Source: SkyHanni UniqueGiftCounter.kt event.winter.uniqugifts.counter.amount; OBSERVED */
    static final TextPattern PLAYERS = TextPattern.of("menu.gift.unique_players",
            "Unique Players Gifted: (?<amount>" + NUMBER + ")", "Unique Players Gifted: 123", "Unique Players Gifted: 1,234");

    static final List<TextPattern> ALL = List.of(REWARD, COINS, XP, POTION, BOOK, RUNE, STACK, STARS,
            UNIQUE, SIGN, REFUNDED, WRONG, GENEROW, PLAYERS);

    record Reward(String line, String text, String rarity, String kind, String item, long amount, String partner) {
        boolean festive() {
            return rarity.equals("santa") || rarity.equals("party");
        }
    }

    static Reward reward(TextMatch match, Function<String, Optional<String>> lookup) {
        String text = match.group("reward");
        String rarity = match.group("rarity").toLowerCase(Locale.ROOT);
        String partner = match.group("partner");
        String line = match.text();
        Matcher coins = COINS.compiled().matcher(text);
        if (coins.matches()) return new Reward(line, text, rarity, "coins", "", number(coins.group("amount")), partner);
        Matcher xp = XP.compiled().matcher(text);
        if (xp.matches()) return new Reward(line, text, rarity, "xp", xp.group("skill"), number(xp.group("amount")), partner);
        Matcher potion = POTION.compiled().matcher(text);
        if (potion.matches()) return new Reward(line, text, rarity, "potion",
                "POTION_" + key(potion.group("skill")) + "_XP_BOOST;" + level(potion), 1, partner);
        if (RUNE.compiled().matcher(text).matches()) return new Reward(line, text, rarity, "rune", "ICE_RUNE;1", 1, partner);
        Matcher stack = STACK.compiled().matcher(text);
        String name = text;
        long count = 1;
        if (stack.matches()) {
            boolean prefix = stack.group("before") != null;
            name = stack.group(prefix ? "first" : "last");
            count = number(stack.group(prefix ? "before" : "after"));
        }
        var id = lookup.apply(name);
        Matcher book = BOOK.compiled().matcher(text);
        if (rarity.equals("rare") && id.isEmpty() && book.matches()) return new Reward(line, text, rarity, "book",
                ProductNames.book(book.group("name"), level(book)), 1, partner);
        return new Reward(line, text, rarity, "item", id.orElse(name), count, partner);
    }

    static long number(String value) {
        return Long.parseLong(value.replace(",", ""));
    }

    private static String key(String name) {
        return name.replace(' ', '_').toUpperCase(Locale.ROOT);
    }

    private static int level(Matcher match) {
        String tier = match.group("tier");
        int sum = 0;
        int previous = 0;
        for (int i = tier.length() - 1; i >= 0; i--) {
            int digit = switch (tier.charAt(i)) {
                case 'I' -> 1;
                case 'V' -> 5;
                case 'X' -> 10;
                case 'L' -> 50;
                case 'C' -> 100;
                case 'D' -> 500;
                default -> 1000;
            };
            sum += digit < previous ? -digit : digit;
            previous = digit;
        }
        return sum;
    }
}
