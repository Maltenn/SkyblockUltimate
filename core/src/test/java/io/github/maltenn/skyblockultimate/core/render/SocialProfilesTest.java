package io.github.maltenn.skyblockultimate.core.render;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.core.render.SocialProfiles.Join;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class SocialProfilesTest {
    private static final UUID NPC = UUID.fromString("00000000-0000-2000-8000-000000000001");
    private static final UUID UNKNOWN = UUID.fromString("00000000-0000-1000-8000-000000000002");
    private static final UUID ACCOUNT = UUID.randomUUID();

    @Test void accountNamesAreAsciiAndBounded() {
        assertFalse(SocialProfiles.accountName(null));
        for (String name : List.of("", "!A-a", "abc ", "Luke-1", "é", "12345678901234567"))
            assertFalse(SocialProfiles.accountName(name), name);
        for (String name : List.of("a", "_", "aB09_12345678901"))
            assertTrue(SocialProfiles.accountName(name), name);
    }

    @Test void onlyKnownFakesAreRemoved() {
        var names = Map.of(NPC, "Banker", ACCOUNT, "!A-a", UNKNOWN, "Player");
        assertEquals(Set.of(NPC, ACCOUNT), SocialProfiles.excluded(names.keySet(), names::get, id -> false));
        assertTrue(SocialProfiles.excluded(names.keySet(), names::get, id -> true).isEmpty());
        assertTrue(SocialProfiles.excluded(List.of(NPC), id -> null, id -> false).isEmpty());
    }

    /** Building the list again scrolls it to the top, so an ordinary join must not. */
    @Test void onlyAReplacedRowNeedsTheListBuiltAgain() {
        UUID other = UUID.randomUUID();
        var names = Map.of(NPC, "Banker", ACCOUNT, "Test", UNKNOWN, "test", other, "Other");
        assertEquals(Join.ADD, SocialProfiles.join(List.of(ACCOUNT), other, names::get, id -> false));
        assertEquals(Join.ADD, SocialProfiles.join(List.of(ACCOUNT, other), other, names::get, id -> false));
        assertEquals(Join.ADD, SocialProfiles.join(List.of(ACCOUNT), UNKNOWN, names::get, id -> true));
        assertEquals(Join.LEAVE_OUT, SocialProfiles.join(List.of(ACCOUNT), NPC, names::get, id -> false));
        assertEquals(Join.LEAVE_OUT, SocialProfiles.join(List.of(ACCOUNT), UNKNOWN, names::get, id -> false));
        assertEquals(Join.REBUILD, SocialProfiles.join(List.of(other, UNKNOWN), ACCOUNT, names::get, id -> false));
    }

    @Test void protectedRowsThenAccountsWinRegardlessOfOrder() {
        var names = Map.of(ACCOUNT, "Test", UNKNOWN, "test");
        for (var ids : List.of(List.of(ACCOUNT, UNKNOWN), List.of(UNKNOWN, ACCOUNT))) {
            assertEquals(Set.of(UNKNOWN), SocialProfiles.excluded(ids, names::get, id -> false));
            assertEquals(Set.of(ACCOUNT), SocialProfiles.excluded(ids, names::get, UNKNOWN::equals));
            assertTrue(SocialProfiles.excluded(ids, names::get, id -> true).isEmpty());
        }
    }
}
