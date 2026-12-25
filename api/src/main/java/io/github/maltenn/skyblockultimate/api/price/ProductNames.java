package io.github.maltenn.skyblockultimate.api.price;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;
import java.util.regex.Pattern;

/**
 * Bazaar product ids from names, for what Hypixel's item list does not hold one by one: attribute
 * shards ("Nessie Shard") and enchanted books ("Smite VII"). {@link Prices#idForName} asks here itself.
 */
@Experimental
public final class ProductNames {
    // Bazaar products checked against the shard menu. Leave ambiguous names on the ordinary rule.
    private static final Map<String, String> EXCEPTIONS = Map.of(
            "cinderbat", "CINDER_BAT",
            "abyssal lanternfish", "ABYSSAL_LANTERN",
            "end stone protector", "ENDSTONE_PROTECTOR",
            "flipflopper", "FLIP_FLOPPER",
            "lotusfish", "LOTUS_FISH",
            "seashine", "SEA_SHINE",
            "stridersurfer", "STRIDER_SURFER",
            "wither spectre", "WITHER_SPECTER",
            "zealot bruiser", "BRUISER",
            "loch emperor", "SEA_EMPEROR");

    /** Names come back with each repaint. More than there are shards, so it never fills in play. */
    private static final int KNOWN = 1024;
    private static final Map<String, String> SHARDS = new ConcurrentHashMap<>();

    /** An order in "Your Bazaar Orders" is named after its side, a dungeon reward after its count. */
    private static final Pattern SHARD = Pattern.compile("(?:BUY |SELL )?(?<name>\\S.*?) Shard(?: x[\\d,]+)?");
    private static final Pattern BOOK = Pattern.compile("(?<name>[A-Z].*) (?<level>X|IX|IV|V?I{1,3}|V|10|[1-9])");
    private static final Pattern COLOURS = Pattern.compile("§.");

    private ProductNames() {
    }

    /** The product of a shard, named without the word "Shard": "End Stone Protector" is SHARD_ENDSTONE_PROTECTOR. */
    public static String shard(String name) {
        String known = SHARDS.get(name);
        if (known != null) return known;
        String key = name.toLowerCase(Locale.ROOT).replaceAll("['’-]", "").strip().replaceAll(" +", " ");
        String id = "SHARD_" + EXCEPTIONS.getOrDefault(key, key.toUpperCase(Locale.ROOT).replace(' ', '_'));
        if (SHARDS.size() < KNOWN) SHARDS.put(name, id);
        return id;
    }

    /** The product of a shard item: its data does not say which shard it is, only its name does. */
    public static Optional<String> shardItem(String itemName) {
        var match = SHARD.matcher(plain(itemName));
        return !match.matches() || match.group("name").equals("Attribute") ? Optional.empty()
                : Optional.of(shard(match.group("name")));
    }

    /** The shard or book with this display name, only when {@code listed} knows the product. */
    public static Optional<String> find(String displayName, Predicate<String> listed) {
        String name = plain(displayName);
        if (name.endsWith(" Shard")) return shardItem(name).filter(listed);
        var book = BOOK.matcher(name);
        if (!book.matches()) return Optional.empty();
        String enchantment = book.group("name").replaceAll("['’]", "").replaceAll("[ -]+", "_").toUpperCase(Locale.ROOT)
                + "_" + level(book.group("level"));
        // Hypixel moved Looting to new products. The old one can still be listed, without orders (SBO ItemPrices.kt).
        String moved = "ENCHANTMENT_" + enchantment.replaceFirst("^LOOTING_", "LOOTING_NEW_");
        if (listed.test(moved)) return Optional.of(moved);
        String normal = "ENCHANTMENT_" + enchantment;
        if (listed.test(normal)) return Optional.of(normal);
        return Optional.of("ENCHANTMENT_ULTIMATE_" + enchantment).filter(listed);
    }

    private static String plain(String name) {
        return (name.indexOf('§') < 0 ? name : COLOURS.matcher(name).replaceAll("")).strip();
    }

    private static int level(String text) {
        return switch (text) {
            case "I" -> 1;
            case "II" -> 2;
            case "III" -> 3;
            case "IV" -> 4;
            case "V" -> 5;
            case "VI" -> 6;
            case "VII" -> 7;
            case "VIII" -> 8;
            case "IX" -> 9;
            case "X" -> 10;
            default -> Integer.parseInt(text);
        };
    }
}
