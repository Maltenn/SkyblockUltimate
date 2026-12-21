package io.github.maltenn.skyblockultimate.features.combat;

enum KeyFaction {
    MAGE("ENCHANTED_MYCELIUM", "Enchanted Mycelium"),
    BARBARIAN("ENCHANTED_RED_SAND", "Enchanted Red Sand");

    final String id, material;

    KeyFaction(String id, String material) {
        this.id = id;
        this.material = material;
    }

    static KeyFaction fromName(String name) {
        for (var faction : values()) if (faction.name().equalsIgnoreCase(name)) return faction;
        return null;
    }
}
