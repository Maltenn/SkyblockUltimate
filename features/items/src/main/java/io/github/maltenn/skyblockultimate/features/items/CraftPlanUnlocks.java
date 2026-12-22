package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.CraftPlanPatterns.*;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import java.util.ArrayList;
import java.util.List;
import java.util.OptionalDouble;

final class CraftPlanUnlocks {
    record Unlock(String recipe, String collection, String tier, OptionalDouble percent,
                  boolean reached, String progress, boolean plural) {
        boolean covers(String name) {
            return recipe.equalsIgnoreCase(name) || plural && name.regionMatches(true, 0, recipe + " ", 0, recipe.length() + 1);
        }

        String label() {
            return collection + " " + tier + (reached ? " · reached" :
                    percent.isPresent() ? " · " + Format.shortNumber(percent.getAsDouble()) + "%" : "");
        }
    }

    record Tier(List<String> lore, List<Unlock> rewards) {}

    private CraftPlanUnlocks() {}

    static List<Unlock> read(Menu menu) {
        return tiers(menu).stream().flatMap(t -> t.rewards().stream()).toList();
    }

    static List<Tier> tiers(Menu menu) {
        if (!menu.type().equals("collection")) return List.of();
        var result = new ArrayList<Tier>();
        var match = TIER.compiled().matcher("");
        for (var item : menu.items()) {
            match.reset(item.name());
            if (!match.matches() || !match.group("collection").equalsIgnoreCase(menu.titleDetail().orElse(""))) continue;
            result.add(new Tier(item.lore(), rewards(item.lore(), match.group("collection"), match.group("tier"))));
        }
        return result;
    }

    private static List<Unlock> rewards(List<String> lore, String collection, String tier) {
        var result = new ArrayList<Unlock>();
        var percent = OptionalDouble.empty();
        String count = "";
        boolean rewards = false;
        String previous = null;
        var progress = PROGRESS.compiled().matcher("");
        var counts = COUNT.compiled().matcher("");
        var recipe = RECIPE.compiled().matcher("");
        for (String line : lore) {
            if (!rewards) {
                if (progress.reset(line).matches()) percent = OptionalDouble.of(Double.parseDouble(progress.group("percent")));
                if (counts.reset(line).matches()) count = line.strip();
                rewards = ItemMatches.matches(REWARDS, line, REWARDS.examples().getFirst());
                continue;
            }
            if (line.isBlank()) break;
            recipe.reset(line);
            String name;
            if (recipe.matches()) name = recipe.group("item").strip();
            else if (ItemMatches.matches(WRAP, line, "Recipe")) name = previous;
            else {
                previous = line.strip();
                continue;
            }
            previous = null;
            if (name != null) result.add(new Unlock(name, collection, tier, percent, percent.orElse(-1) == 100,
                    count, line.endsWith("s")));
        }
        return List.copyOf(result);
    }
}
