package io.github.maltenn.skyblockultimate.api.estimate;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;

import io.github.maltenn.skyblockultimate.api.item.ItemUpgrades;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.UpgradeCost;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

@Experimental
public record StarParts(int normals, EssenceCosts.Quote normal, int masters, EssenceCosts.Quote master,
                 int tiers, EssenceCosts.Quote prestige, List<Part> materials) {
    public static StarParts of(SkyblockItem item, ItemUpgrades upgrades, Prices prices) {
        var levels = EssenceCosts.levels(item, upgrades);
        int applied = Math.clamp(item.stars(), 0, levels.size());
        // Only the extra levels appended by EssenceCosts are master stars.
        int n = Math.min(applied, upgrades.starCosts(item.id()).size());
        var normal = levels.subList(0, n);
        var master = levels.subList(n, applied);
        List<List<UpgradeCost>> prestige = new ArrayList<>();
        var seen = new HashSet<String>();
        seen.add(item.id());
        var previous = upgrades.previousTier(item.id());
        while (previous.isPresent() && seen.add(previous.get())) {
            String id = previous.get();
            prestige.addAll(upgrades.starCosts(id));
            prestige.add(upgrades.prestige(id).map(p -> p.costs()).orElse(List.of()));
            previous = upgrades.previousTier(id);
        }
        List<Part> materials = new ArrayList<>();
        materials(normal, "normal", prices, materials);
        materials(master, "master", prices, materials);
        materials(prestige, "prestige", prices, materials);
        return new StarParts(n, EssenceCosts.quote(normal, prices, false),
                applied - n, EssenceCosts.quote(master, prices, false),
                seen.size() - 1, EssenceCosts.quote(prestige, prices, false), List.copyOf(materials));
    }

    private static void materials(List<List<UpgradeCost>> costs, String group, Prices prices, List<Part> parts) {
        EssenceCosts.totals(costs).forEach((id, amount) -> {
            String name = id.startsWith("ESSENCE_") ? Part.name(id.substring(8)) + " Essence" : Part.name(id);
            parts.add(new Part(group, name, id, Math.toIntExact(amount), PartPrice.of(id, prices)));
        });
    }
}
