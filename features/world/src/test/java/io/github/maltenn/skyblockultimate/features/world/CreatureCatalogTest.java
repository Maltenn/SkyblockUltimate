package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;

class CreatureCatalogTest {
    private final CreatureCatalog catalog = new CreatureCatalog(Set.of("new beast"));

    @Test
    void catalogAndTiers() {
        assertEquals(13, catalog.all().size());
        assertEquals("LEGENDARY", catalog.resolve("sPhInX").minGriffin());
        assertEquals(catalog.resolve("Siamese Lynxes"), catalog.resolve("siamese lynx"));
        assertEquals("gaia_construct", catalog.resolve("Ancient Royal Gaia Construct").key());
        assertEquals(RareKind.INQUISITOR, catalog.resolve("Exalted Minos Inquisitor").kind());
        assertTrue(catalog.resolve("Ancient New Beast").rare());
        assertEquals(RareKind.OTHER_RARE, catalog.resolve("New Beast").kind());
    }

    @Test
    void learnsFullName() {
        var learned = catalog.resolve("New Visitor");
        assertFalse(learned.rare());
        assertEquals("new_visitor", learned.key());
        assertSame(learned, catalog.resolve("new  visitor"));
        assertNotNull(catalog.resolve(""));
        assertNotNull(catalog.resolve("???"));
    }

    @Test
    void aSpeciesWithoutAGriffinRankFitsEveryGriffin() {
        var beast = catalog.resolve("New Beast");
        assertEquals("", beast.minGriffin());
        for (String rank : new String[]{"common", "MYTHIC", "???"}) assertTrue(beast.eligible(Optional.of(rank)));
        assertFalse(catalog.resolve("Sphinx").eligible(Optional.of("epic")));
        assertTrue(catalog.resolve("Sphinx").eligible(Optional.of("legendary")));
        assertTrue(catalog.resolve("Sphinx").eligible(Optional.empty()));
    }

    /** docs/game/guides/diana.md: which Griffin digs up which creature. */
    @Test
    void griffinRanks() {
        var ranks = new java.util.TreeMap<String, java.util.Set<String>>();
        for (var species : new CreatureCatalog(Set.of()).all())
            ranks.computeIfAbsent(species.minGriffin(), k -> new java.util.TreeSet<>()).add(species.key());
        assertEquals(java.util.Map.of(
                "COMMON", Set.of("minos_hunter", "siamese_lynxes"),
                "UNCOMMON", Set.of("stranded_nymph", "cretan_bull"),
                "RARE", Set.of("gaia_construct", "harpy"),
                "EPIC", Set.of("minotaur", "minos_champion"),
                "LEGENDARY", Set.of("sphinx", "minos_inquisitor"),
                "MYTHIC", Set.of("manticore", "king_minos")), ranks);
        assertEquals("harpy", catalog.resolve("Exalted Harpy").key());
        assertFalse(catalog.resolve("Minos Champion").rare());
        // A name the player adds as rare stays rare, also when we know the creature.
        assertTrue(new CreatureCatalog(Set.of("minos champion")).resolve("Minos Champion").rare());
    }

    @Test
    void whatOneCatalogueLearnsStaysOutOfTheNext() {
        catalog.resolve("New Visitor");
        var fresh = new CreatureCatalog(Set.of());
        assertEquals(12, fresh.all().size());
        assertFalse(fresh.resolve("New Beast").rare());
    }

    @Test
    void everyTagOfADianaMobIsReadAndOtherMobsAreRuledOutFirst() {
        for (var pattern : java.util.List.of(InfoPatterns.TAG, InfoPatterns.HITS))
            for (String tag : pattern.examples()) assertTrue(catalog.possible(tag), tag);
        for (var species : catalog.all()) {
            assertTrue(catalog.possible("[Lv95] Exalted " + species.name().toUpperCase(java.util.Locale.ROOT) + " 1/2❤"));
        }
        assertTrue(catalog.possible("[Lv95] Azrael 1/2❤"));
        assertFalse(catalog.possible("[Lv15] Zombie 100/200❤"));
    }
}
