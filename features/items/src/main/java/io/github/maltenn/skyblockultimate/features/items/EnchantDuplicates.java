package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.Tooltips;
import io.github.maltenn.skyblockultimate.api.item.Tooltips.VanillaEnchant;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@RegisterFeature(id = "items.enchant_duplicates")
public final class EnchantDuplicates implements Feature {
    @Override
    public void activate(FeatureContext context) {
        context.own(context.service(Tooltips.class).filterEnchantments(context.featureId(), EnchantDuplicates::duplicates));
    }

    // Match complete rows only. EnchantBlock's legacy fallback by level alone is unsafe for removal.
    static Set<VanillaEnchant> duplicates(List<String> lore, List<VanillaEnchant> vanilla) {
        var matches = new HashSet<VanillaEnchant>();
        for (var enchant : vanilla) {
            if (enchant.singleLevel() && enchant.level() == 1 && lore.contains(enchant.name())) matches.add(enchant);
        }
        for (String row : lore) {
            if (!EnchantBlock.LINE.compiled().matcher(row).matches()) continue;
            if (row.endsWith(",")) row = row.substring(0, row.length() - 1);
            for (String part : row.split(", ")) {
                var entry = EnchantBlock.ENTRY.compiled().matcher(part);
                if (!entry.matches()) continue;
                String name = entry.group(1);
                int level = EnchantBlock.level(entry.group(2));
                for (var enchant : vanilla) {
                    if (level == enchant.level() && name.equals(enchant.name())) matches.add(enchant);
                }
            }
        }
        return matches;
    }
}
