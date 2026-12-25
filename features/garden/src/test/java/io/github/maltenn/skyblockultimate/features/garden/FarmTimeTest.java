package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.maltenn.skyblockultimate.api.item.Recipe;
import io.github.maltenn.skyblockultimate.api.item.RecipeKind;
import io.github.maltenn.skyblockultimate.api.item.RecipeStack;
import io.github.maltenn.skyblockultimate.api.item.Recipes;
import java.lang.reflect.Proxy;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

class FarmTimeTest {
    private static Recipe craft(String out, int made, String in, int needed) {
        return new Recipe(out, RecipeKind.CRAFTING, List.of(stack(in, needed)), List.of(stack(out, made)), 0,
                Optional.empty(), Optional.empty(), Optional.empty());
    }

    private static RecipeStack stack(String id, int count) {
        return new RecipeStack(id, count, 0);
    }

    private static Recipes catalogue(Recipe... all) {
        return (Recipes) Proxy.newProxyInstance(Recipes.class.getClassLoader(), new Class<?>[]{Recipes.class},
                (proxy, method, args) -> Stream.of(all).filter(r -> r.id().equals(args[0])).toList());
    }

    private final Recipes recipes = catalogue(craft("HAY", 1, "WHEAT", 144), craft("TIGHT", 1, "HAY", 160),
            craft("CAKE", 1, "EGG", 1));

    @Test
    void goesDownToThePlainCrop() {
        assertEquals(OptionalLong.of(3600), FarmTime.seconds(List.of(Map.entry("TIGHT", 2L)), recipes,
                Map.of("Wheat", 46_080L)));
        assertEquals(OptionalLong.of(1800), FarmTime.seconds(List.of(Map.entry("CARROT_ITEM", 500L)), recipes,
                Map.of("Carrot", 1000L)));
    }

    @Test
    void silentWhenAnythingElseGoesInOrThePaceIsUnknown() {
        assertEquals(OptionalLong.empty(), FarmTime.seconds(List.of(Map.entry("CAKE", 1L)), recipes, Map.of("Wheat", 9L)));
        assertEquals(OptionalLong.empty(), FarmTime.seconds(List.of(Map.entry("HAY", 1L)), recipes, Map.of()));
        assertEquals(OptionalLong.empty(), FarmTime.seconds(List.of(), recipes, Map.of()));
    }
}
