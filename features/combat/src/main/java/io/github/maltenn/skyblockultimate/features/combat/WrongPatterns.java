package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.skyblock.GummyPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;
import java.util.Optional;

final class WrongPatterns {
    /** Source: SkyHanni HideMobNames.kt (slayer.hidemobname); OBSERVED */
    static final TextPattern MOB = TextPattern.of("mob.combat.slayer_line_mob",
            "(?<zombie>Zombie|Zombie Villager|Crypt Ghoul|Graveyard Zombie)|"
                    + "(?<spider>Dasher Spider|Weaver Spider|Splitter Spider|Voracious Spider|Silverfish|Flaming Spider)|"
                    + "(?<wolf>Wolf|Howling Spirit|Pack Spirit)|"
                    + "(?<enderman>Enderman|Voidling Fanatic)|"
                    + "(?<blaze>Blaze|Mutated Blaze|Bezal|Smoldering Blaze)",
            "Zombie", "Zombie Villager", "Crypt Ghoul", "Graveyard Zombie",
            "Dasher Spider", "Weaver Spider", "Splitter Spider", "Voracious Spider", "Silverfish", "Flaming Spider",
            "Wolf", "Howling Spirit", "Pack Spirit",
            "Enderman", "Voidling Fanatic",
            "Blaze", "Mutated Blaze", "Bezal", "Smoldering Blaze");

    /** Source: SkyHanni SlayerApi.kt (checkTypeForCurrentArea), SlayerQuestWarning.kt (Stronghold); Skyblocker Area.java (Dragon's Nest, Stillgore Château); OBSERVED */
    static final TextPattern AREA = TextPattern.of("sidebar.combat.slayer_area",
            "(?<zombie>Graveyard|Crypts|Revenant Cave)|"
                    + "(?<spider>Spider Mound|Arachne's Burrow|Arachne's Sanctuary|Burning Desert)|"
                    + "(?<wolf>Ruins|Howling Cave|Soul Cave|Spirit Cave|Restless Cave)|"
                    + "(?<enderman>Void Sepulture|Zealot Bruiser Hideout|Dragon's Nest)|"
                    + "(?<blaze>Stronghold|The Wasteland|Smoldering Tomb)|"
                    + "(?<vampire>Stillgore Château|Oubliette)",
            "Graveyard", "Crypts", "Revenant Cave",
            "Spider Mound", "Arachne's Burrow", "Arachne's Sanctuary", "Burning Desert",
            "Ruins", "Howling Cave", "Soul Cave", "Spirit Cave", "Restless Cave",
            "Void Sepulture", "Zealot Bruiser Hideout", "Dragon's Nest",
            "Stronghold", "The Wasteland", "Smoldering Tomb",
            "Stillgore Château", "Oubliette");

    /** Source: SkyHanni BlockNotSpawnable.kt (slayer.notspawnable); OBSERVED */
    static final TextPattern NOT_SPAWNABLE = TextPattern.of("menu.combat.slayer_not_spawnable",
            "(?:Only inside The Rift!|Doesn't exist here!)", "Only inside The Rift!", "Doesn't exist here!");
    /** Source: Skysoft item_list/items.json and recorded Slayer weapon lore; OBSERVED */
    static final TextPattern WEAPON = GummyPatterns.WEAPON;
    static final List<TextPattern> ALL = List.of(MOB, AREA, NOT_SPAWNABLE, WEAPON);

    static Optional<SlayerLevels> line(TextPattern pattern, String name) {
        var match = pattern.compiled().matcher(name);
        if (match.matches()) {
            for (var line : SlayerLevels.values()) {
                if (match.namedGroups().containsKey(line.type) && match.group(line.type) != null) {
                    return Optional.of(line);
                }
            }
        }
        return Optional.empty();
    }
}
