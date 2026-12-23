package io.github.maltenn.skyblockultimate.core.studio;

import io.github.maltenn.skyblockultimate.core.custom.Template;
import io.github.maltenn.skyblockultimate.core.studio.Names.Entry;
import io.github.maltenn.skyblockultimate.core.studio.Names.Kind;
import java.util.List;
import java.util.Map;

/** How a value is shown when it is inserted, and what it could be while there is none. */
final class Samples {
    private static final Map<String, Object> KNOWN = Map.ofEntries(Map.entry("skyblock.purse", 1_250_000L),
            Map.entry("skyblock.bank", "20.5M"), Map.entry("coins.per_hour", 3_400_000L), Map.entry("coins.session", 1_700_000L),
            Map.entry("skyblock.bits", 4_850L), Map.entry("skyblock.area", "Village"), Map.entry("skyblock.tab.area", "Hub"),
            Map.entry("skyblock.island", "hub"), Map.entry("clock.date", "Early Spring 4th"), Map.entry("clock.time", "10:40pm"),
            Map.entry("clock.local", "18:30"), Map.entry("clock.local_hour", 18L), Map.entry("skyblock.health", 2_150L), Map.entry("skyblock.max_health", 2_400L),
            Map.entry("skyblock.mana", 890L), Map.entry("skyblock.max_mana", 1_100L), Map.entry("pet.name", "Bee"),
            Map.entry("pet.level", 74L), Map.entry("pet.xp_percent", 42.0), Map.entry("pet.rarity", "EPIC"),
            Map.entry("skill.last", "Farming"), Map.entry("skill.xp_per_hour", 845_000L), Map.entry("skyblock.level", 120L),
            Map.entry("skyblock.objective", "Talk to the Banker"), Map.entry("cookie.seconds_left", 252_000L),
            Map.entry("drop.last_item", "Enchanted Book"), Map.entry("slayer.boss", "Revenant Horror IV"), Map.entry("mayor.name", "Diana"),
            Map.entry("garden.pests", 3L), Map.entry("garden.visitors", 4L), Map.entry("connection.ping", 48L), Map.entry("connection.tps", 19.8));
    private static final List<String> COINS = List.of("coins", "purse", "profit", "bank", "worth", "value", "cost", "price",
            "bid", "by", "xp", "powder", "motes", "gained", "loot", "net");
    private static final List<String> COUNTS = List.of("count", "level", "amount", "total", "left", "pests", "plots", "score",
            "percent", "distance", "tier", "hits", "kills", "points", "index", "max", "size", "empty", "alive", "combo", "charges");
    private static final List<String> PLAYERS = List.of("player", "buyer", "bidder", "sender", "leader", "owner", "who", "friend");

    private Samples() {
    }

    /** What the event could say in this field; only for showing what a rule looks like. */
    static Object field(String key) {
        if (PLAYERS.contains(key)) return "Alex";
        if (key.contains("second")) return 300L;
        if (key.equals("item")) return "Enchanted Book";
        if (key.equals("boss")) return "Revenant Horror IV";
        if (key.equals("name")) return "Dark Auction";
        for (String word : key.split("_")) {
            if (COINS.contains(word)) return 1_250_000L;
            if (COUNTS.contains(word)) return 3L;
        }
        return Names.words(key);
    }

    static Kind fieldKind(String key) {
        if (key.contains("second")) return Kind.TIME;
        for (String word : key.split("_")) if (COINS.contains(word) || COUNTS.contains(word)) return Kind.NUMBER;
        return Kind.TEXT;
    }

    static Object of(Entry entry) {
        Object known = KNOWN.get(entry.id());
        if (known != null) return known;
        return switch (entry.kind()) {
            case YESNO -> true;
            case TIME -> 760L;
            case NUMBER -> format(entry).equals("short") ? 1_250_000L : 12L;
            case TEXT -> entry.name();
        };
    }

    /** The format a value is inserted with. */
    static String format(Entry entry) {
        return switch (entry.kind()) {
            case YESNO -> "yesno";
            case TIME -> "time";
            case TEXT -> "";
            case NUMBER -> {
                String last = entry.id().substring(entry.id().lastIndexOf('.') + 1);
                if (last.contains("percent") || last.contains("average")) yield "";
                for (String word : (entry.id().startsWith("coins.") ? "coins" : last).split("_")) if (COINS.contains(word)) yield "short";
                yield last.endsWith("per_hour") ? "short" : "";
            }
        };
    }

    /** The other ways to write a number, for the strip under the list. */
    static List<String> formats(Kind kind) {
        return switch (kind) {
            case NUMBER -> List.of("", "short", "comma");
            case TIME -> List.of("time", "comma");
            case TEXT, YESNO -> List.of();
        };
    }

    static String placeholder(String id, String format) {
        return "{" + id + (format.isEmpty() ? "" : ":" + format) + "}";
    }

    static String text(Object value, String format) {
        return value == null ? "" : Template.format(value, format);
    }
}
