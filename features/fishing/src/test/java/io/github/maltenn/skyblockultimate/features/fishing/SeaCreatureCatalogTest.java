package io.github.maltenn.skyblockultimate.features.fishing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.HashSet;
import java.util.List;
import org.junit.jupiter.api.Test;

class SeaCreatureCatalogTest {
    @Test
    void catalogueIsUnambiguousIncludingAlternatesAndInlineDoubles() {
        var keys = new HashSet<String>();
        assertFalse(SeaCreatureCatalog.all().isEmpty());
        for (var species : SeaCreatureCatalog.all()) {
            assertTrue(keys.add(species.key()));
            assertTrue(species.key().matches("[a-z][a-z0-9]*(_[a-z0-9]+)*"));
            assertEquals(species, SeaCreatureCatalog.byKey(species.key()).orElseThrow());
            assertTrue(SeaCreatureCatalog.categories().contains(species.category()));
            if (List.of("legendary", "mythic").contains(species.rarity())) assertTrue(species.rare());
            var pattern = SeaCreatureSpecies.PATTERNS.get(species);
            assertTrue(pattern.regex().length() < TextPattern.MAX_REGEX_LENGTH);
            assertTrue(pattern.examples().containsAll(species.messages()));
            for (String line : species.messages()) {
                assertEquals(species, unique(line));
                assertEquals(species, unique("Double Hook! " + line));
            }
        }
    }

    @Test
    void allExistingCatchesHaveExactlyOneOwner() {
        FishingTracker.COMMON.forEach(SeaCreatureCatalogTest::unique);
        for (var rare : SeaCreatureAlerts.CREATURES) {
            for (String line : rare.pattern().examples()) {
                var species = unique(line);
                assertEquals(rare.name(), species.name());
                assertTrue(species.rare());
            }
        }
    }

    /**
     * docs/game/guides/fishing.md, and the "RARE SEA CREATURE" line in the lore of NotEnoughUpdates-REPO's mob items
     * (commit d4765041). SkyHanni-REPO's file is older than 0.27.2 and says something else for most of these.
     */
    @Test
    void raritiesOfThisPatch() {
        java.util.Map.ofEntries(java.util.Map.entry("Frosty", "uncommon"), java.util.Map.entry("Nurse Shark", "uncommon"),
                java.util.Map.entry("Grinch", "rare"), java.util.Map.entry("Scarecrow", "uncommon"),
                java.util.Map.entry("Grim Reaper", "mythic"), java.util.Map.entry("Blue Shark", "rare"),
                java.util.Map.entry("Lava Blaze", "epic"), java.util.Map.entry("Lava Pigman", "epic"),
                java.util.Map.entry("Moogma", "uncommon"), java.util.Map.entry("Magma Slug", "uncommon"),
                java.util.Map.entry("Taurus", "epic"), java.util.Map.entry("Thunder", "legendary"),
                java.util.Map.entry("Carrot King", "rare")).forEach((name, rarity) ->
                assertEquals(rarity, SeaCreatureCatalog.all().stream().filter(s -> s.name().equals(name))
                        .findFirst().orElseThrow().rarity(), name));
    }

    private static SeaCreatureCatalog.Species unique(String line) {
        var matches = SeaCreatureSpecies.PATTERNS.entrySet().stream()
                .filter(e -> e.getValue().compiled().matcher(line).matches()).toList();
        assertEquals(1, matches.size(), line);
        assertFalse(SeaCreatureSpecies.DOUBLE_HOOK.compiled().matcher(line).matches());
        return matches.getFirst().getKey();
    }

    @Test
    void announcementRequiresAWholeLine() {
        var pattern = SeaCreatureSpecies.DOUBLE_HOOK;
        assertTrue(pattern.regex().length() < TextPattern.MAX_REGEX_LENGTH);
        assertTrue(pattern.compiled().matcher("It's a Double Hook! Nice!").matches());
        assertFalse(pattern.compiled().matcher("Steve: Double Hook!").matches());
        assertFalse(pattern.compiled().matcher("Double Hook! Another message").matches());
    }
}
