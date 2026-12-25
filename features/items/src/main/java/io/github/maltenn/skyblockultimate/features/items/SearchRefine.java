package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.ItemUpgrades;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/** Closer searches for what the sign holds: an item with its stars, a pet at a level. */
final class SearchRefine {
    private static final int PETS = 2;
    private static final List<String> TYPES = UpgradeTable.resource("pet_skills.tsv").stream()
            .map(line -> line.split("\t")[0]).sorted().toList();

    private SearchRefine() {}

    static List<String> of(String query, Prices prices, ItemUpgrades upgrades) {
        var result = new ArrayList<String>();
        var id = prices.idForName(query);
        if (id.isPresent()) {
            int stars = upgrades.starCosts(id.get()).size();
            String name = prices.nameForId(id.get()).orElse(query);
            // Five catalogue entries mean a dungeon item, which goes on with the five master stars.
            if (stars >= 5) result.add(name + " ✪✪✪✪✪");
            if (stars == 5) result.add(name + " ✪✪✪✪✪➎");
        }
        String type = query.strip().toUpperCase(Locale.ROOT).replace(' ', '_');
        if (type.length() < 3) return result;
        String typed = query.strip().toLowerCase(Locale.ROOT);
        for (String pet : TYPES.contains(type) ? List.of(type) : TYPES.stream().filter(t -> t.startsWith(type)
                || name(t).toLowerCase(Locale.ROOT).startsWith(typed)).limit(PETS).toList()) {
            int most = pet.endsWith("_DRAGON") && !pet.equals("ENDER_DRAGON") ? 200 : 100;
            result.add("[Lvl " + most + "] " + name(pet));
            if (pet.equals(type)) result.add("[Lvl 1] " + name(pet));
        }
        return result;
    }

    /** As the auction house spells it. Source: recording 2026-12-14_09-51-05 (Iron Golem), Skysoft pets.json (T-Rex); OBSERVED */
    private static String name(String type) {
        if (type.equals("GOLEM")) return "Iron Golem";
        if (type.equals("TYRANNOSAURUS")) return "T-Rex";
        return Arrays.stream(type.split("_")).map(word -> word.charAt(0) + word.substring(1).toLowerCase(Locale.ROOT))
                .collect(Collectors.joining(" "));
    }
}
