package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.features.garden.MutationTable.Mutation;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

class MutationTableTest {
    private static final MutationTable TABLE = MutationTable.BUNDLED;

    private static Mutation of(String id) {
        return TABLE.forId(id).orElseThrow();
    }

    @Test
    void everyMutationHasPlantsOrAWay() {
        assertEquals(40, TABLE.byId().size());
        for (var mutation : TABLE.byId().values()) {
            assertTrue(mutation.needs().isEmpty() != mutation.way().isEmpty(), mutation.name());
            assertTrue(mutation.rank() >= 0, mutation.name());
            // A plant has 8 slots around it, a 2x2 one 12 and a 3x3 one 16.
            int around = 4 * mutation.size() + 4;
            assertTrue(mutation.needs().stream().mapToInt(MutationTable.Need::slots).sum() <= around, mutation.name());
        }
    }

    @Test
    void theGuideAgrees() {
        assertEquals("6 Coalroot, 2 Thornshade", needs("CHLORONITE"));
        assertEquals("2 Snoozling slots, 6 Do-not-eat-shroom", needs("PUFFERCLOUD"));
        assertEquals("4 Creambloom, 3 Dustgrain, 3 Witherbloom, 3 Duskbloom, 3 Thornshade", needs("SNOOZLING"));
        assertEquals(15, of("ASHWREATH").chance());
        assertEquals(6, of("LONELILY").chance());
        // Six slots of a 3x3 plant are two plants.
        assertEquals(2, of("PLANTBOY_ADVANCE").needs().getFirst().plants());
        assertEquals(6, of("PLANTBOY_ADVANCE").needs().getLast().plants());
    }

    private static String needs(String id) {
        return of(id).needs().stream().map(Object::toString).collect(Collectors.joining(", "));
    }

    @Test
    void namesAsTheyAreTyped() {
        assertEquals("DO_NOT_EAT_SHROOM", TABLE.typed("do not eat shroom").orElseThrow().id());
        assertEquals("CHLORONITE", TABLE.typed("chlor").orElseThrow().id());
        assertEquals("ALL_IN_ALOE", TABLE.typed("aloe").orElseThrow().id());
        assertEquals("ALL_IN_ALOE", TABLE.forName("All In Aloe").orElseThrow().id());
        assertTrue(TABLE.forName("aloe").isEmpty());
        assertTrue(TABLE.typed("ch").isEmpty(), "several start like this");
        assertTrue(TABLE.typed("wheat").isEmpty());
        assertTrue(TABLE.typed("?").isEmpty());
    }

    @Test
    void whatItIsUsedFor() {
        assertEquals("PHANTOMLEAF TIMESTALK", TABLE.usedFor("SHELLFRUIT").stream().map(Mutation::id)
                .collect(Collectors.joining(" ")));
        assertTrue(TABLE.usedFor("TIMESTALK").isEmpty());
    }
}
