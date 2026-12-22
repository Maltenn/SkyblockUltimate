package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import java.util.HashMap;
import java.util.Map;

enum HikerFood {
    STEAK("from a cow.", "Steak", "cooked_beef", "Cooked Beef"),
    CHICKEN("meat from a fowl.", "Cooked Chicken", "cooked_chicken"),
    MELON("red on the inside, green on the outside.", "Melon Slice", "melon_slice", "Melon"),
    POTATO("a cooked potato.", "Baked Potato", "baked_potato"),
    STEW("a stew.", "Rabbit Stew", "rabbit_stew"),
    PORK("a grilled meat.", "Cooked Porkchop", "cooked_porkchop"),
    APPLE("red and crunchy.", "Apple", "apple"),
    BREAD("made of wheat.", "Bread", "bread");

    private static final Map<String, HikerFood> FOODS = new HashMap<>();
    static {
        for (var food : values()) FOODS.put(food.description, food);
    }

    final String description;
    final String item;
    final String icon;
    private final String[] aliases;

    HikerFood(String description, String item, String icon, String... aliases) {
        this.description = description;
        this.item = item;
        this.icon = "minecraft:" + icon;
        this.aliases = aliases;
    }

    static HikerFood find(String description) {
        return FOODS.get(description);
    }

    boolean matches(SkyblockItem stack) {
        if (icon.equals(stack.iconId()) || item.equalsIgnoreCase(stack.name())) return true;
        for (String alias : aliases) if (alias.equalsIgnoreCase(stack.name())) return true;
        return false;
    }
}
