package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.price.*;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.MagicFind;
import io.github.maltenn.skyblockultimate.api.skyblock.ProgressReading;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Waypoints;
import java.util.*;

@RegisterFeature(id = "items.recipe_book", where = RegisterFeature.Where.ALWAYS)
public final class RecipeBook implements Feature {
    public static final Id ID = Id.of("items.recipe_book");
    public static final Id OPEN = Id.of(ID + ".open");
    public static final Id VIEWED = Id.of(ID + ".viewed");
    public static final Setting<String> PRICE = Setting.choice(ID + ".price", "instant", "instant", "order");
    public static final Setting<Boolean> CAN_MAKE = Setting.toggle(ID + ".can_make", true);
    private Subscription screen;

    /** Tiered pets share the suffix separator with levelled consumables and shards. */
    public static boolean petKey(String key) {
        return key.indexOf(';') > 0 && !key.startsWith("POTION_")
                && !key.startsWith("ATTRIBUTE_SHARD_") && !key.contains("_RUNE;");
    }

    /** An item's name by its price key, {@code ENCHANTMENT_LOOTING_NEW_5} to {@code Looting V Book}. */
    public static String name(Prices prices, String key) {
        return RecipeBookSearch.label(prices, key);
    }

    public static List<String> suggestions(Recipes recipes, Prices prices, String input) {
        return RecipeBookSearch.index(recipes, prices).suggest(input);
    }

    public static boolean matches(Recipes recipes, Prices prices, String input) {
        return !RecipeBookSearch.index(recipes, prices).find(RecipeBookCommand.run(input)).keys().isEmpty();
    }

    @Override public void activate(FeatureContext context) {
        // Which collection tiers are open, so that locked recipes can stand last.
        ProgressReading.READING.join(context);
        var triggers = context.service(Triggers.class);
        context.own((Subscription) this::close);
        MagicFind.READING.join(context);
        context.own(triggers.listen(OPEN, fields -> {
            if (screen != null || !context.gameContext().onSkyblock()) return;
            var request = RecipeBookCommand.run(fields.getOrDefault("query", "").toString());
            if (!request.error().isEmpty()) return;
            var recipes = context.service(Recipes.class);
            var prices = context.service(Prices.class);
            var index = RecipeBookSearch.index(recipes, prices);
            var results = index.find(request);
            if (results.keys().isEmpty()) return;
            var settings = context.service(Settings.class);
            var details = new RecipeBookDetails(recipes, prices, context.service(CraftCosts.class),
                    settings, context.service(Values.class), context.service(InventoryQuery.class),
                    context.service(io.github.maltenn.skyblockultimate.api.track.Trackers.class));
            var menu = new RecipeBookModel(index, request, results, details, settings,
                    waypoints(context), fieldsOut -> triggers.fire(VIEWED, fieldsOut), this::close, () -> screen = null,
                    settings.get(CraftChoices.ENABLED) ? context.service(java.time.InstantSource.class) : null,
                    context.service(MenuPanels.class)::refresh);
            context.service(ClientMenus.class).open(context.featureId(), menu).ifPresent(handle -> {
                screen = handle;
                menu.opened();
            });
        }));
    }

    private static Waypoints waypoints(FeatureContext context) {
        try {
            return context.service(Waypoints.class);
        } catch (IllegalStateException absent) {
            return null;
        }
    }

    private void close() {
        if (screen != null) screen.close();
        screen = null;
    }
}
