package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.ItemKeyPressed;
import io.github.maltenn.skyblockultimate.api.item.Recipe;
import io.github.maltenn.skyblockultimate.api.item.RecipeKind;
import io.github.maltenn.skyblockultimate.api.item.RecipeStack;
import io.github.maltenn.skyblockultimate.api.item.Recipes;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.Id;
import java.util.Comparator;
import java.util.Optional;

/**
 * From a material to the recipe of its compact form, Cobblestone to Enchanted Cobblestone. This only answers:
 * the platform sends the one command, for one press of the key by the player.
 */
@RegisterFeature(id = "items.compact_recipe")
public final class CompactRecipe implements Feature {
    public static final Id ID = Id.of("items.compact_recipe");
    /** What most compact forms take. Leather also makes a backpack from 80, Sugar Cane also paper from 192. */
    private static final long USUAL = 160;

    @Override
    public void activate(FeatureContext context) {
        // The platform owns the key and asks resolve() when it is pressed.
    }

    /** The command without its slash, an empty text when no compact form is known, nothing when this is no item. */
    public static Optional<String> resolve(ItemKeyPressed event, Prices prices, Recipes recipes) {
        String id = event.item().map(SkyblockItem::id).orElse("");
        if (id.equals("SKYBLOCK_MENU")) return Optional.empty();
        // Sack rows carry no id, only the name.
        String key = id.isEmpty() ? prices.idForName(WikiTitles.clean(event)).orElse("")
                : prices.priceKey(event.item().orElseThrow());
        if (key.isEmpty()) return Optional.empty();
        return Optional.of(form(key, prices, recipes).map(form -> "viewrecipe " + form).orElse(""));
    }

    /**
     * The item crafted from nothing but this one, fewer than went in. Hats, talismans and armor are made that way too,
     * but the Bazaar does not sell them.
     */
    static Optional<String> form(String key, Prices prices, Recipes recipes) {
        return recipes.using(key).stream()
                .filter(recipe -> recipe.kind() == RecipeKind.CRAFTING && recipe.outputs().size() == 1
                        && recipe.inputs().stream().allMatch(input -> input.key().equals(key)))
                .filter(recipe -> made(recipe).count() < used(recipe) && made(recipe).key().matches("[A-Z0-9_]+")
                        && !made(recipe).key().equals(key))
                .filter(recipe -> prices.bazaarBuy(made(recipe).key()).isPresent()
                        || prices.bazaarSell(made(recipe).key()).isPresent())
                .max(Comparator.<Recipe>comparingInt(recipe -> used(recipe) == USUAL ? 1 : 0)
                        .thenComparingLong(CompactRecipe::used)
                        .thenComparing(recipe -> made(recipe).key(), Comparator.reverseOrder()))
                .map(recipe -> made(recipe).key());
    }

    private static RecipeStack made(Recipe recipe) { return recipe.outputs().getFirst(); }

    private static long used(Recipe recipe) { return recipe.inputs().stream().mapToLong(RecipeStack::count).sum(); }
}
