package io.github.maltenn.skyblockultimate.features.everyday;

import static io.github.maltenn.skyblockultimate.features.everyday.PartyPatterns.*;
import static org.junit.jupiter.api.Assertions.*;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import java.util.List;
import org.junit.jupiter.api.Test;

class PartyPatternsTest {
    @Test void examples() {
        var catalog = new PatternCatalog();
        PartyPanel.registerPatterns(catalog::observed, catalog::unverified);
        for (var key : ALL) {
            for (String example : key.examples()) assertTrue(catalog.compiled(key).matcher(example).matches(), example);
        }
    }

    @Test void domainsDoNotOverlap() {
        assertFalse(MEMBER_JOINED.compiled().matcher("Party > Alex: joined the party.").matches());
        assertFalse(MEMBER_LEFT.compiled().matcher("You left the party.").matches());
        for (var pair : List.of(List.of(MEMBER_JOINED, YOU_JOINED), List.of(LEADER_PROMOTED, ROLE_CHANGED))) {
            for (var pattern : pair) {
                for (String line : pattern.examples()) {
                    assertFalse(pair.get(1 - pair.indexOf(pattern)).compiled().matcher(line).matches());
                }
            }
        }
    }

    @Test void transfersAndNames() {
        var m = TRANSFERRED.compiled().matcher(TRANSFERRED.examples().getFirst());
        assertTrue(m.matches());
        assertEquals("Throwpo", m.group("left"));
        assertNull(m.group("by"));
        assertTrue(m.reset(TRANSFERRED.examples().getLast()).matches());
        assertEquals("CalMWolfs", m.group("by"));
        assertNull(m.group("left"));
        var list = NAME_IN_LIST.compiled().matcher("[VIP] FungalBeatle550, Alex ● [VIP] Bob ●");
        assertEquals(List.of("FungalBeatle550", "Alex", "Bob"), list.results().map(r -> r.group("player")).toList());
    }
}
