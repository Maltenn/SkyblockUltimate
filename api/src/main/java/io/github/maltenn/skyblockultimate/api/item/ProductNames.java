package io.github.maltenn.skyblockultimate.api.item;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.StringJoiner;
import java.util.function.Predicate;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Ids of enchantments and shards by the name the game shows. Hypixel renamed many of them and kept the old id, and
 * its item list holds neither. Source: NotEnoughUpdates-REPO items and constants/attribute_shards.json (read again by
 * SkyHanni), SkyHanni-REPO constants/Enchants.json; the names are also in our own Bazaar recordings.
 */
@Experimental
public final class ProductNames {
    private ProductNames() {}

    /** An order in "Your Bazaar Orders" is named after its side, a dungeon reward after its count. */
    private static final Pattern SHARD_ITEM = Pattern.compile("(?:BUY |SELL )?(?<name>\\S.*?) Shard(?: x[\\d,]+)?");
    private static final Pattern COLOURS = Pattern.compile("§.");
    // Every item without a price of its own is asked for here: an expression made per call costs 1.5 KB.
    private static final Pattern QUOTES = Pattern.compile("['’]");
    private static final Pattern MARKS = Pattern.compile("['’-]");
    private static final Pattern SPACES = Pattern.compile(" +");

    /** Name as an id to the id the game uses, only where they differ. */
    private static final Map<String, String> ENCHANTMENTS = new HashMap<>(Map.ofEntries(
            Map.entry("dragon_tracer", "aiming"), Map.entry("drain", "syphon"), Map.entry("gravity", "dragon_hunter"),
            Map.entry("looting", "looting_new"), Map.entry("prismatic", "pristine"),
            Map.entry("pyroclasm", "magmarizer"), Map.entry("woodsplitter", "arcane"),
            Map.entry("hardened_vitality", "hardened_mana"), Map.entry("strong_vitality", "strong_mana"),
            Map.entry("vampiric_vitality", "mana_vampire"), Map.entry("vivacious_vitality", "ferocious_mana"),
            Map.entry("turbo_cacti", "turbo_cactus"), Map.entry("turbo_cocoa", "turbo_coco"),
            Map.entry("duplex", "ultimate_reiterate")));

    static {
        for (String name : ("bank bobbin_time chimera combo crop_fever fatal_tempo first_impression flash flowstate "
                + "habanero_tactics inferno last_stand legion missile no_pain_no_gain one_for_all refrigerate rend "
                + "soul_eater sunset swarm the_one wisdom").split(" ")) ENCHANTMENTS.put(name, "ultimate_" + name);
    }

    private static final Map<String, String> SHARDS = Map.ofEntries(
            Map.entry("abyssal lanternfish", "ABYSSAL_LANTERN"), Map.entry("beetle", "CROPEETLE"),
            Map.entry("bogged", "SEA_ARCHER"), Map.entry("cinderbat", "CINDER_BAT"),
            Map.entry("earthworm", "TERMITE"), Map.entry("end stone protector", "ENDSTONE_PROTECTOR"),
            Map.entry("field mouse", "PEST"), Map.entry("flipflopper", "FLIP_FLOPPER"),
            Map.entry("inferno demonlord", "BURNINGSOUL"), Map.entry("inkling", "NIGHT_SQUID"),
            Map.entry("loch emperor", "SEA_EMPEROR"), Map.entry("lotusfish", "LOTUS_FISH"),
            Map.entry("packrat", "PACKRAT_SKULL"), Map.entry("seashine", "SEA_SHINE"),
            Map.entry("stridersurfer", "STRIDER_SURFER"), Map.entry("wither spectre", "WITHER_SPECTER"),
            Map.entry("zealot bruiser", "BRUISER"));

    /** An enchantment's id, {@code Turbo-Cacti} to {@code turbo_cactus}. An ultimate one starts with {@code ultimate_}. */
    public static String enchantment(String name) {
        String key = key(name);
        return ENCHANTMENTS.getOrDefault(key, key);
    }

    private static String key(String name) {
        return QUOTES.matcher(name.strip().toLowerCase(Locale.ROOT)).replaceAll("").replace(' ', '_').replace('-', '_');
    }

    /** The price key of a book with one enchantment, {@code Looting}, 5 to {@code ENCHANTMENT_LOOTING_NEW_5}. */
    public static String book(String enchantment, int level) {
        return "ENCHANTMENT_" + enchantment(enchantment).toUpperCase(Locale.ROOT) + "_" + level;
    }

    /** The price key of a shard by its name without the word Shard, {@code Bogged} to {@code SHARD_SEA_ARCHER}. */
    public static String shard(String name) {
        String key = SPACES.matcher(MARKS.matcher(name.toLowerCase(Locale.ROOT)).replaceAll("").strip()).replaceAll(" ");
        return "SHARD_" + SHARDS.getOrDefault(key, key.toUpperCase(Locale.ROOT).replace(' ', '_'));
    }

    /** The words the game shows for an enchantment's id: {@code Drain} for {@code syphon}, {@code Wisdom} for {@code ultimate_wisdom}. */
    public static String enchantmentName(String id) {
        String key = id.toLowerCase(Locale.ROOT);
        return words(ENCHANTMENTS.entrySet().stream().filter(e -> e.getValue().equals(key)).map(Map.Entry::getKey)
                .findFirst().orElse(key));
    }

    /** The name of a shard's price key, {@code SHARD_SEA_ARCHER} to {@code Bogged Shard}. */
    public static String shardName(String id) {
        String key = id.substring(6);
        return words(SHARDS.entrySet().stream().filter(e -> e.getValue().equals(key)).map(Map.Entry::getKey)
                .findFirst().orElse(key.toLowerCase(Locale.ROOT))) + " Shard";
    }

    private static String words(String text) {
        var words = new StringJoiner(" ");
        for (String word : text.split("[_ ]+")) {
            if (!word.isEmpty()) words.add(Character.toUpperCase(word.charAt(0)) + word.substring(1));
        }
        return words.toString();
    }

    /**
     * The price key {@code Bogged Shard}, {@code Looting V} or {@code Enchanted Book (Looting V)} would have, whether or
     * not there is such a thing: ask the prices. Empty for a name of another form.
     */
    public static Optional<String> guess(String name) {
        String text = name.strip();
        if (text.endsWith(" Shard")) return Optional.of(shard(text.substring(0, text.length() - 6)));
        if (text.startsWith("Enchanted Book (") && text.endsWith(")")) text = text.substring(16, text.length() - 1);
        int space = text.lastIndexOf(' ');
        int level = space <= 0 ? 0 : level(text.substring(space + 1));
        return level == 0 ? Optional.empty() : Optional.of(book(text.substring(0, space), level));
    }

    /** The product of a shard item: its data does not say which shard it is, only its name does. */
    public static Optional<String> shardItem(String itemName) {
        var match = SHARD_ITEM.matcher(plain(itemName));
        return !match.matches() || match.group("name").equals("Attribute") ? Optional.empty()
                : Optional.of(shard(match.group("name")));
    }

    /**
     * The shard or book with this display name, only when {@code listed} knows the product. A new ultimate enchantment
     * is found although no table here names it.
     */
    public static Optional<String> find(String displayName, Predicate<String> listed) {
        String name = plain(displayName);
        if (name.endsWith(" Shard") || name.contains(" Shard x")) return shardItem(name).filter(listed);
        Optional<String> guess = guess(name);
        if (guess.isEmpty() || listed.test(guess.get())) return guess;
        // An old product can still be the only one listed, as Looting III was.
        String text = name.startsWith("Enchanted Book (") ? name.substring(16, name.length() - 1) : name;
        int space = text.lastIndexOf(' ');
        String plain = key(text.substring(0, space)).toUpperCase(Locale.ROOT) + "_" + level(text.substring(space + 1));
        return Stream.of("ENCHANTMENT_" + plain, "ENCHANTMENT_ULTIMATE_" + plain).filter(listed).findFirst();
    }

    /**
     * The name without the icon before it: {@code (icon) Flawed Topaz Gemstone}, recorded live 2026-12-14. Menu titles
     * and lore lose that icon when they are read, item names and tooltips keep it.
     */
    public static String withoutIcon(String name) {
        return name.length() > 2 && name.charAt(1) == ' ' && !Character.isLetterOrDigit(name.charAt(0))
                ? name.substring(2).strip() : name;
    }

    private static String plain(String name) {
        return (name.indexOf('§') < 0 ? name : COLOURS.matcher(name).replaceAll("")).strip();
    }

    /** I to X, or 1 to 10; 0 for anything else. */
    private static int level(String text) {
        return switch (text) {
            case "I", "1" -> 1;
            case "II", "2" -> 2;
            case "III", "3" -> 3;
            case "IV", "4" -> 4;
            case "V", "5" -> 5;
            case "VI", "6" -> 6;
            case "VII", "7" -> 7;
            case "VIII", "8" -> 8;
            case "IX", "9" -> 9;
            case "X", "10" -> 10;
            default -> 0;
        };
    }
}
