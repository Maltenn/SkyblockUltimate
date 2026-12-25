package io.github.maltenn.skyblockultimate.core.item;

import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Pictures for items that would be a sheet of paper. More than a thousand entries of Hypixel's list have
 * the material {@code PAPER} and get their look from the server's resource pack ({@link ItemAppearance#model});
 * without that pack a game item that fits the kind or the name says more than paper does.
 */
final class ItemStandIns {
    static final String PAPER = "minecraft:paper";

    /** By word of the id, the first that fits. An id is cut into words at every {@code _}, {@code :} and {@code -}. */
    private static final String[][] WORDS = {
        {"VINYL", "music_disc_cat"}, {"ABIPHONE", "clock"}, {"ABICASE", "clock"}, {"BANNER", "white_banner"},
        {"SCROLL", "writable_book"}, {"FOSSIL", "bone_block"}, {"BAIT", "wheat_seeds"}, {"SEEDS", "wheat_seeds"},
        {"ENGINE", "furnace_minecart"}, {"TANK", "bucket"}, {"FUEL", "coal"}, {"OIL", "honey_bottle"},
        {"BARREL", "barrel"}, {"BOX", "chest"}, {"BUNDLE", "bundle"}, {"KEY", "tripwire_hook"},
        {"OMELETTE", "pumpkin_pie"}, {"EGG", "egg"}, {"DISTILLATE", "potion"}, {"BOTTLE", "glass_bottle"},
        {"JUICE", "potion"}, {"HONEYCOMB", "honeycomb"}, {"HONEY", "honey_bottle"}, {"MUSHROOM", "red_mushroom"},
        {"VEILSHROOM", "brown_mushroom"}, {"COMPASS", "compass"}, {"TOOTH", "bone"}, {"TEETH", "bone"},
        {"FLEXBONE", "bone"}, {"SCUTE", "turtle_scute"}, {"PEARL", "ender_pearl"}, {"EYE", "ender_eye"},
        {"HEART", "heart_of_the_sea"}, {"CATALYST", "nether_star"}, {"ORB", "magma_cream"}, {"CRYSTAL", "prismarine_crystals"},
        {"SHARD", "prismarine_shard"}, {"FRAGMENT", "prismarine_shard"}, {"PLATE", "iron_ingot"}, {"REFINED", "iron_ingot"},
        {"TITANIUM", "iron_ingot"}, {"MITHRIL", "prismarine_crystals"}, {"CHUNK", "cobblestone"}, {"ANDESITE", "andesite"},
        {"COPPER", "copper_ingot"}, {"BRONZE", "copper_ingot"}, {"COIN", "gold_nugget"}, {"FROGCOIN", "gold_nugget"},
        {"DOUBLOON", "gold_nugget"}, {"BLAZE", "blaze_powder"}, {"MAGMA", "magma_cream"}, {"ICE", "ice"},
        {"SOUL", "ghast_tear"}, {"LOTUS", "lily_pad"}, {"HYACINTH", "lily_pad"}, {"ROSE", "poppy"}, {"POPPY", "poppy"},
        {"SHARK", "cod"}, {"FISH", "cod"}, {"BLADE", "iron_sword"}, {"DYE", "white_dye"},
    };

    private static final Map<String, String> CATEGORIES = Map.ofEntries(
            Map.entry("REFORGE_STONE", "flint"), Map.entry("ACCESSORY", "gold_nugget"), Map.entry("BELT", "lead"),
            Map.entry("NECKLACE", "string"), Map.entry("CLOAK", "leather"), Map.entry("GLOVES", "rabbit_hide"),
            Map.entry("BRACELET", "gold_nugget"), Map.entry("BAIT", "wheat_seeds"), Map.entry("FISHING_ROD_PART", "tripwire_hook"),
            Map.entry("PET_ITEM", "bone"), Map.entry("BOOSTER", "experience_bottle"), Map.entry("GARDEN_CHIP", "comparator"),
            Map.entry("SALT", "sugar"), Map.entry("WAND", "blaze_rod"), Map.entry("ABILITY_SCROLL", "writable_book"),
            Map.entry("VACUUM", "hopper"), Map.entry("TRAP", "iron_trapdoor"), Map.entry("FISHING_NET", "cobweb"),
            Map.entry("LASSO", "lead"), Map.entry("SWORD", "iron_sword"), Map.entry("CONSUMABLE", "potion"),
            Map.entry("CAPSULE", "glass_bottle"));

    private static final Map<String, String> GEMS = Map.ofEntries(
            Map.entry("RUBY", "redstone"), Map.entry("AMBER", "resin_brick"), Map.entry("SAPPHIRE", "lapis_lazuli"),
            Map.entry("AMETHYST", "amethyst_shard"), Map.entry("JADE", "emerald"), Map.entry("TOPAZ", "glowstone_dust"),
            Map.entry("JASPER", "pink_dye"), Map.entry("OPAL", "quartz"), Map.entry("ONYX", "coal"),
            Map.entry("PERIDOT", "lime_dye"), Map.entry("AQUAMARINE", "diamond"), Map.entry("CITRINE", "raw_copper"));

    /** Keys of families the item list leaves out, by how they begin. */
    private static final String[][] FAMILIES = {
        {"ENCHANTMENT_", "enchanted_book"}, {"ESSENCE_", "glowstone_dust"}, {"SHARD_", "prismarine_shard"},
        {"DYE_", "white_dye"}, {"ABICASE_", "clock"}, {"KUUDRA_", "tripwire_hook"},
    };

    private ItemStandIns() {}

    /** What stands in for a paper item of that id and category; paper itself when nothing fits. */
    static String of(String id, String category) {
        String[] words = id.toUpperCase(Locale.ROOT).split("[_:-]");
        for (String word : words) {
            if (word.equals("GEM") || word.equals("GEMSTONE")) {
                for (String gem : words) if (GEMS.containsKey(gem)) return "minecraft:" + GEMS.get(gem);
            }
        }
        // What kind of thing it is says more than a word in its name; without a kind the name has to do.
        String kind = category == null ? null : CATEGORIES.get(category);
        if (kind != null) return "minecraft:" + kind;
        for (String[] rule : WORDS) {
            for (String word : words) if (word.equals(rule[0])) return "minecraft:" + rule[1];
        }
        return PAPER;
    }

    /** For a key the item list does not have: a family above, or an old id with its number, {@code INK_SACK:15}. */
    static Optional<String> missing(String key) {
        String id = key.toUpperCase(Locale.ROOT);
        for (String[] family : FAMILIES) if (id.startsWith(family[0])) return Optional.of("minecraft:" + family[1]);
        int at = id.indexOf(':');
        if (at > 0 && at < id.length() - 1 && id.substring(at + 1).chars().allMatch(c -> c >= '0' && c <= '9')
                && id.length() - at < 6) {
            return Optional.of(LegacyMaterials.modernId(id.substring(0, at), Integer.parseInt(id.substring(at + 1))));
        }
        return Optional.empty();
    }
}
