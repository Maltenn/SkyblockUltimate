package io.github.maltenn.skyblockultimate.features.combat;

import java.util.Collection;
import java.util.Comparator;
import java.util.List;

/**
 * The easiest mob for a type and where it is, easiest first. From docs/game/guides/first-day.md (part 3), the wiki's
 * Mob Types page of 2026-12-28 and the type icons on name tags in our recordings.
 *
 * @param combat the Combat level its island asks for, 0 without one
 */
record TypeSpot(MobType type, String mob, String place, int combat) {
    private static final List<TypeSpot> ALL = List.of(
            new TypeSpot(MobType.UNDEAD, "Graveyard Zombie", "Hub", 0),
            new TypeSpot(MobType.ANIMAL, "Chicken or Pig", "The Barn", 0),
            new TypeSpot(MobType.AQUATIC, "Sea Walker", "fish in the Hub", 0),
            new TypeSpot(MobType.ARTHROPOD, "Splitter Spider", "Spider's Den", 1),
            new TypeSpot(MobType.SKELETAL, "Flint Skeleton", "Spider's Den", 1),
            new TypeSpot(MobType.ARCANE, "Sea Guardian", "fish in the Hub", 0),
            new TypeSpot(MobType.CUBIC, "Emerald Slime", "Deep Caverns", 0),
            new TypeSpot(MobType.HUMANOID, "Goblin", "Dwarven Mines", 0),
            new TypeSpot(MobType.SUBTERRANEAN, "Goblin", "Dwarven Mines", 0),
            new TypeSpot(MobType.GLACIAL, "Glacite Walker", "Dwarven Mines", 0),
            new TypeSpot(MobType.PEST, "Any pest", "Garden", 0),
            new TypeSpot(MobType.FROZEN, "Frozen Steve", "Jerry's Workshop", 0),
            new TypeSpot(MobType.CONSTRUCT, "Outpost Protector", "fish in the Hub", 0),
            new TypeSpot(MobType.ENDER, "Enderman", "The End", 12),
            new TypeSpot(MobType.WITHER, "Obsidian Defender", "The End", 12),
            new TypeSpot(MobType.SPOOKY, "Crazy Witch", "Spooky Festival", 0),
            new TypeSpot(MobType.SHIELDED, "Golden Goblin", "Dwarven Mines", 0),
            new TypeSpot(MobType.ELUSIVE, "Diamond Goblin", "Dwarven Mines", 0),
            new TypeSpot(MobType.AIRBORNE, "Butterfly", "Crystal Hollows", 0),
            new TypeSpot(MobType.MYTHOLOGICAL, "Minos Hunter", "Diana's burrows", 0),
            new TypeSpot(MobType.TIMID, "Coralot", "Galatea", 0),
            new TypeSpot(MobType.CRITTER, "Coralot", "Galatea", 0),
            new TypeSpot(MobType.WOODLAND, "Chillshot", "Galatea", 0),
            new TypeSpot(MobType.INFERNAL, "Blaze", "Crimson Isle", 22),
            new TypeSpot(MobType.MAGMATIC, "Fire Eel", "Crimson Isle", 22));

    /** Easiest first; what needs a higher Combat level comes last. */
    static List<TypeSpot> of(Collection<MobType> types, long combat) {
        return ALL.stream().filter(spot -> types.contains(spot.type))
                .sorted(Comparator.comparing(spot -> spot.locked(combat))).toList();
    }

    /** False while the player's level is not known (0). */
    boolean locked(long level) {
        return level > 0 && level < combat;
    }

    String where(long level) {
        return locked(level) ? place + ", Combat " + (combat == 12 ? "XII" : combat == 22 ? "XXII" : "I") : mob + " · " + place;
    }
}
