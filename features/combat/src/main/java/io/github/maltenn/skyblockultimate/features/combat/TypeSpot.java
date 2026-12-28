package io.github.maltenn.skyblockultimate.features.combat;

import java.util.Collection;
import java.util.Comparator;
import java.util.List;

/**
 * The easiest mob for a type and where it is, easiest first. From docs/game/guides/first-day.md (part 3), the wiki's
 * pages on the mobs, read 2026-12-28, and the type icons on name tags in our recordings. What opens a place is in
 * docs/game/guides/islands-and-travel-scrolls.md.
 *
 * @param combat the Combat level its island asks for, 0 without one
 * @param gate what else stands between a new player and the mob
 */
record TypeSpot(MobType type, String mob, String place, int combat, Gate gate) {
    enum Gate {
        /** Open to everybody who has the Combat level. */
        NONE,
        /** Another skill level, a quest line or a rare spawn. */
        OTHER,
        /** Only while an event or a mayor's perk runs. */
        EVENT
    }

    private static final List<TypeSpot> ALL = List.of(
            new TypeSpot(MobType.UNDEAD, "Graveyard Zombie", "Hub", 0, Gate.NONE),
            new TypeSpot(MobType.AQUATIC, "Sea Walker", "fish in the Hub", 0, Gate.NONE),
            new TypeSpot(MobType.ARTHROPOD, "Splitter Spider", "Spider's Den", 1, Gate.NONE),
            new TypeSpot(MobType.SKELETAL, "Flint Skeleton", "Spider's Den", 1, Gate.NONE),
            // One in twenty sea creatures of the Hub, from Fishing I.
            new TypeSpot(MobType.CONSTRUCT, "Outpost Protector", "fish in the Hub", 0, Gate.NONE),
            new TypeSpot(MobType.ENDER, "Enderman", "The End", 12, Gate.NONE),
            new TypeSpot(MobType.WITHER, "Obsidian Defender", "The End", 12, Gate.NONE),
            new TypeSpot(MobType.INFERNAL, "Blaze", "Crimson Isle", 22, Gate.NONE),
            // Farming I for the launch pad.
            new TypeSpot(MobType.ANIMAL, "Chicken or Pig", "The Barn", 0, Gate.OTHER),
            // Fishing V.
            new TypeSpot(MobType.ARCANE, "Sea Guardian", "fish in the Hub", 0, Gate.OTHER),
            // Golemforge chapters.
            new TypeSpot(MobType.CUBIC, "Emerald Slime", "Deep Caverns", 0, Gate.OTHER),
            new TypeSpot(MobType.HUMANOID, "Goblin", "Dwarven Mines", 0, Gate.OTHER),
            new TypeSpot(MobType.SUBTERRANEAN, "Goblin", "Dwarven Mines", 0, Gate.OTHER),
            new TypeSpot(MobType.GLACIAL, "Glacite Walker", "Dwarven Mines", 0, Gate.OTHER),
            // SkyBlock Level 5.
            new TypeSpot(MobType.PEST, "Any pest", "Garden", 0, Gate.OTHER),
            // Foraging XII.
            new TypeSpot(MobType.TIMID, "Coralot", "Galatea", 0, Gate.OTHER),
            new TypeSpot(MobType.CRITTER, "Coralot", "Galatea", 0, Gate.OTHER),
            new TypeSpot(MobType.WOODLAND, "Chillshot", "Galatea", 0, Gate.OTHER),
            // Rare, from Goblin Eggs or while mining.
            new TypeSpot(MobType.SHIELDED, "Golden Goblin", "Dwarven Mines", 0, Gate.OTHER),
            new TypeSpot(MobType.ELUSIVE, "Diamond Goblin", "Dwarven Mines", 0, Gate.OTHER),
            // Heart of the Mountain 4 and a pass; the Fairy Grotto.
            new TypeSpot(MobType.AIRBORNE, "Butterfly", "Crystal Hollows", 0, Gate.OTHER),
            // A lava sea creature.
            new TypeSpot(MobType.MAGMATIC, "Fire Eel", "Crimson Isle", 22, Gate.OTHER),
            new TypeSpot(MobType.FROZEN, "Frozen Steve", "Jerry's Workshop", 0, Gate.EVENT),
            new TypeSpot(MobType.SPOOKY, "Crazy Witch", "Spooky Festival", 0, Gate.EVENT),
            new TypeSpot(MobType.MYTHOLOGICAL, "Minos Hunter", "Diana's burrows", 0, Gate.EVENT));

    /**
     * What the player can surely reach first, then what asks for something we do not read, then what needs a higher
     * Combat level, and last what only an event brings.
     */
    static List<TypeSpot> of(Collection<MobType> types, long combat) {
        return ALL.stream().filter(spot -> types.contains(spot.type))
                .sorted(Comparator.comparingInt(spot -> spot.rank(combat))).toList();
    }

    private int rank(long level) {
        if (gate == Gate.EVENT) return 3;
        if (locked(level)) return 2;
        // A Combat level above I that is not known is no sure thing either.
        return gate == Gate.OTHER || level == 0 && combat > 1 ? 1 : 0;
    }

    /** False while the player's level is not known (0). */
    boolean locked(long level) {
        return level > 0 && level < combat;
    }

    String where(long level) {
        return locked(level) ? place + ", Combat " + (combat == 12 ? "XII" : combat == 22 ? "XXII" : "I") : mob + " · " + place;
    }
}
