package io.github.maltenn.skyblockultimate.features.combat;

/** Skyblocker KuudraProfileData and ChestValue, Odin and NEU amounts. The coins are list
 * prices, as in our guide: KeyBook takes the discount of the reputation off them. Gates are the titles of the faction. */
enum KeyTier {
    BASIC("Basic", 200_000, 2, 0),
    HOT("Hot", 400_000, 4, 1_000),
    BURNING("Burning", 750_000, 16, 3_000),
    FIERY("Fiery", 1_500_000, 40, 7_000),
    INFERNAL("Infernal", 3_000_000, 80, 12_000);

    static final String STAR = "CORRUPTED_NETHER_STAR";
    static final String STAR_NAME = "Nether Star";
    final int number = ordinal() + 1;
    final String id, label;
    final long coins, material, gate, stars = 2;

    KeyTier(String name, long coins, long material, long gate) {
        label = name;
        id = ordinal() == 0 ? "KUUDRA_TIER_KEY" : "KUUDRA_" + name() + "_TIER_KEY";
        this.coins = coins;
        this.material = material;
        this.gate = gate;
    }

    static KeyTier byId(String id) {
        for (var tier : values()) if (tier.id.equals(id)) return tier;
        return null;
    }

    static KeyTier byNumber(int number) {
        return number >= 1 && number <= values().length ? values()[number - 1] : null;
    }
}
