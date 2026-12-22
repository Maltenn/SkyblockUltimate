package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature.Where;
import io.github.maltenn.skyblockultimate.api.item.RecipeStack;
import io.github.maltenn.skyblockultimate.api.item.Recipes;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

@RegisterFeature(id = "items.recipes", where = Where.ALWAYS, enabledByDefault = true)
public final class RecipeViewer implements Feature {
    public static final Setting<String> KINDS = Setting.text("items.recipes.kinds", "crafting,forge,npc_shop,kat_upgrade");
    public static final Setting<Boolean> COST = Setting.toggle("items.recipes.cost", true);
    private Subscription active;

    /** A partial estimate would understate the cost when any ingredient is missing. */
    public static String value(Prices prices, List<RecipeStack> parts, long coins) {
        double total = coins;
        for (var part : parts) {
            var price = prices.worthOf(part.key());
            if (price.isEmpty()) return "?";
            total += price.getAsDouble() * part.count();
        }
        return Format.coins(total);
    }

    @Override
    public void activate(FeatureContext context) {
        Recipes recipes = context.service(Recipes.class);
        if (!recipes.available()) return;
        Settings settings = context.service(Settings.class);
        settings.get(COST);
        Runnable apply = () -> {
            if (active != null) active.close();
            String kinds = settings.get(KINDS);
            active = recipes.load(() -> {
                var selected = Arrays.stream(kinds.toUpperCase(Locale.ROOT).split(","))
                        .map(String::strip).collect(Collectors.toSet());
                return RecipeData.bundled().recipes().stream()
                        .filter(r -> selected.contains(r.kind().name())).toList();
            });
        };
        apply.run();
        context.own((Subscription) () -> active.close());
        context.own(settings.onChange(KINDS, ignored -> apply.run()));
    }
}
