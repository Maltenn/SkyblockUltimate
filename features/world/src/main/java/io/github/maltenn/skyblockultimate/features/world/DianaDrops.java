package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.price.Prices;
import java.util.*;
import java.util.function.Function;

final class DianaDrops {
    static final String CHIMERA = "ENCHANTMENT_ULTIMATE_CHIMERA_1";
    /** How we keep a Looting VII, also in older saves. */
    static final String LOOTING = "ENCHANTMENT_LOOTING_7";
    /** Today's id of the same book. The old one has no orders. Source: SBO ItemPrices.kt. */
    private static final String LOOTING_NOW = "ENCHANTMENT_LOOTING_NEW_7";
    static final String DYE = "DYE_MYTHOLOGICAL";
    /** What older saves call the dye. Hypixel has no such item. */
    private static final String DYE_BEFORE = "MYTHOLOGICAL_DYE";
    static final String CLAW = "ANCIENT_CLAW";
    static final String ENCHANTED = "ENCHANTED_ANCIENT_CLAW";
    static final Set<String> SHARDS = Set.of("SHARD_KING_MINOS", "SHARD_SPHINX", "SHARD_MINOTAUR",
            "SHARD_CRETAN_BULL", "SHARD_HARPY");
    private static final Set<String> IDS = Set.of("GRIFFIN_FEATHER", "MYTHOS_FRAGMENT", CLAW, ENCHANTED,
            "ENCHANTED_GOLD", "DAEDALUS_STICK", "MINOS_RELIC", CHIMERA, "CROWN_OF_GREED",
            "WASHED_UP_SOUVENIR", "DWARF_TURTLE_SHELMET", "ANTIQUE_REMEDIES", "CROCHET_TIGER_PLUSHIE",
            "CRETAN_URN", "HILT_OF_REVELATIONS", "BRAIDED_GRIFFIN_FEATHER", "MANTI_CORE",
            "FATEFUL_STINGER", "SHIMMERING_WOOL", "BRAIN_FOOD", LOOTING, DYE, "MYTH_THE_FISH");
    /** Only ever dug out, so never a loot share. Source: SBO DianaTracker.kt (Apache-2.0). */
    static final Set<String> DUG_ONLY = Set.of("MYTH_THE_FISH", "BRAIDED_GRIFFIN_FEATHER");
    /** The bundled drops by title. Copied, not worked out again, on every warp. */
    private static final TreeMap<String, String> NAMES = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);

    static {
        for (var known : List.of(IDS, SHARDS)) for (String id : known) NAMES.put(title(id), id);
    }

    final Set<String> ids = new HashSet<>(IDS);
    private final Map<String, String> names = new TreeMap<>(NAMES);

    DianaDrops(String extra) {
        ids.addAll(SHARDS);
        for (String item : extra.toUpperCase(Locale.ROOT).split(",")) {
            String id = item.strip();
            if (!id.isEmpty() && id.chars().allMatch(c -> c == '_' || Character.isLetterOrDigit(c)) && ids.add(id))
                names.put(title(id), id);
        }
        names.put("Looting VII", LOOTING);
        names.put("Looting 7", LOOTING);
    }

    String resolve(Prices prices, String name, String hint) {
        if (ids.contains(own(hint))) return own(hint);
        String id = own(prices.idForName(name).orElse(""));
        if (ids.contains(id)) return id;
        var reward = DianaMagicReward.match(name).orElse(null);
        if (reward == DianaMagicReward.CHIMERA) return CHIMERA;
        if (reward == DianaMagicReward.LOOTING) return LOOTING;
        return names.getOrDefault(name, "");
    }

    /** One id for both of a Looting VII. */
    static String own(String id) { return id.equals(LOOTING_NOW) ? LOOTING : id; }

    static OptionalDouble price(String id, Function<String, OptionalDouble> prices) {
        if (id.equals(LOOTING)) {
            var now = prices.apply(LOOTING_NOW);
            if (now.isPresent()) return now;
        }
        return prices.apply(id.equals(DYE_BEFORE) ? DYE : id);
    }

    static String title(String id) {
        return switch (id) {
            case CHIMERA -> "Chimera";
            case LOOTING -> "Looting VII";
            case DYE -> "Mythological Dye";
            case "MANTI_CORE" -> "Manti-core";
            case "MYTH_THE_FISH" -> "Myth the Fish";
            default -> {
                if (id.startsWith("SHARD_")) yield title(id.substring(6)) + " Shard";
                var words = new StringJoiner(" ");
                for (String word : id.split("_")) {
                    if (!word.isEmpty()) words.add(word.charAt(0) + word.substring(1).toLowerCase(Locale.ROOT));
                }
                yield words.toString().replace(" Of ", " of ");
            }
        };
    }
}
