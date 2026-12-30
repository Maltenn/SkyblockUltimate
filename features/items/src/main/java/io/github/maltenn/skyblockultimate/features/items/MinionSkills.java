package io.github.maltenn.skyblockultimate.features.items;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

final class MinionSkills {
    private static final Map<String, String> SKILLS = categories();

    private MinionSkills() {}

    static Optional<String> skillOf(String minionName) {
        return Optional.ofNullable(SKILLS.get(minionName));
    }

    private static Map<String, String> categories() {
        var skills = new HashMap<String, String>();
        add(skills, "Combat", "Blaze", "Cave Spider", "Creeper", "Enderman", "Ghast", "Magma Cube",
                "Skeleton", "Slime", "Spider", "Vampire", "Zombie");
        // Slayer minions provisionally award Combat XP.
        add(skills, "Combat", "Inferno", "Revenant", "Sven", "Tarantula", "Voidling");
        add(skills, "Farming", "Cactus", "Carrot", "Chicken", "Cocoa Beans", "Cow", "Melon", "Mushroom",
                "Nether Wart", "Pig", "Potato", "Pumpkin", "Rabbit", "Sheep", "Sugar Cane",
                "Sunflower", "Wheat");
        add(skills, "Fishing", "Clay", "Cod", "Fishing", "Lily Pad", "Pufferfish", "Salmon", "Sponge", "Squid",
                "Tropical Fish");
        add(skills, "Mining", "Coal", "Cobblestone", "Copper", "Diamond", "Emerald", "End Stone", "Glowstone",
                "Gold", "Gravel", "Hard Stone", "Ice", "Iron", "Lapis", "Mithril", "Mycelium",
                "Obsidian", "Quartz", "Red Sand", "Redstone", "Sand", "Snow");
        add(skills, "Foraging", "Acacia", "Birch", "Dark Oak", "Flower", "Jungle", "Oak", "Spruce");
        return Map.copyOf(skills);
    }

    private static void add(Map<String, String> skills, String skill, String... names) {
        for (String name : names) skills.put(name + " Minion", skill);
    }
}
