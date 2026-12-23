package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.price.Prices;
import java.util.*;

final class DianaDrops {
    static final String CHIMERA = "ENCHANTMENT_ULTIMATE_CHIMERA_1";
    static final String LOOTING = "ENCHANTMENT_LOOTING_7";
    static final String CLAW = "ANCIENT_CLAW";
    static final String ENCHANTED = "ENCHANTED_ANCIENT_CLAW";
    static final Set<String> SHARDS = Set.of("SHARD_KING_MINOS", "SHARD_SPHINX", "SHARD_MINOTAUR",
            "SHARD_CRETAN_BULL", "SHARD_HARPY");
    private static final Set<String> IDS = Set.of("GRIFFIN_FEATHER", "MYTHOS_FRAGMENT", CLAW, ENCHANTED,
            "ENCHANTED_GOLD", "DAEDALUS_STICK", "MINOS_RELIC", CHIMERA, "CROWN_OF_GREED",
            "WASHED_UP_SOUVENIR", "DWARF_TURTLE_SHELMET", "ANTIQUE_REMEDIES", "CROCHET_TIGER_PLUSHIE",
            "CRETAN_URN", "HILT_OF_REVELATIONS", "BRAIDED_GRIFFIN_FEATHER", "MANTI_CORE",
            "FATEFUL_STINGER", "SHIMMERING_WOOL", "BRAIN_FOOD", LOOTING, "MYTHOLOGICAL_DYE", "MYTH_THE_FISH");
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
        if (ids.contains(hint)) return hint;
        String id = prices.idForName(name).orElse("");
        if (ids.contains(id)) return id;
        var reward = DianaMagicReward.match(name).orElse(null);
        if (reward == DianaMagicReward.CHIMERA) return CHIMERA;
        if (reward == DianaMagicReward.LOOTING) return LOOTING;
        return names.getOrDefault(name, "");
    }

    static String title(String id) {
        return switch (id) {
            case CHIMERA -> "Chimera";
            case LOOTING -> "Looting VII";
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
