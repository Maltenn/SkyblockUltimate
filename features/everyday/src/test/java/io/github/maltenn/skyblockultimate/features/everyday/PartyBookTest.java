package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;
import static io.github.maltenn.skyblockultimate.api.skyblock.PartyRole.*;
import io.github.maltenn.skyblockultimate.api.skyblock.PartyInfo;
import io.github.maltenn.skyblockultimate.api.skyblock.PartyMember;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class PartyBookTest {
    private long now;
    private final PartyBook book = new PartyBook(() -> Instant.ofEpochMilli(now));
    private final PartyMember me = new PartyMember(new UUID(0, 1).toString(), LEADER, true);
    private final PartyMember a = new PartyMember(new UUID(0, 2).toString(), MEMBER, false);
    private final PartyMember b = new PartyMember(new UUID(0, 3).toString(), MODERATOR, false);
    private final PartyInfo packet = new PartyInfo(true, List.of(me, a), 1);

    @Test void packetAndChanges() {
        book.youJoined("Bob");
        book.packet(packet, id -> Optional.of(id.equals(a.uuid()) ? "Alex" : "Me"));
        assertEquals("Alex", book.others().getFirst().label());
        assertTrue(book.youLead());
        assertNull(book.packet(packet, id -> Optional.empty()));
        assertEquals(List.of("Bob"), book.joined("Bob").joined());
        assertEquals(3, book.size());
        book.transferred("Bob", "Me", null);
        assertEquals(2, book.size());
        assertEquals("Bob", book.leader().orElseThrow());
        assertTrue(book.ended("left").ended());
        assertEquals(0, book.size());
        assertNull(book.ended("left"));
        book.packet(packet, id -> Optional.empty());
        assertEquals("Alex", book.others().getFirst().label());
    }

    @Test void onlyUniquePair() {
        book.joined("Alex");
        book.packet(packet, id -> Optional.empty());
        assertEquals("Alex", book.others().getFirst().label());
        var other = new PartyBook(() -> Instant.EPOCH);
        other.partyingWith(List.of("Bob", "Alex"));
        other.packet(new PartyInfo(true, List.of(me, a, b), 0), id -> Optional.empty());
        assertTrue(other.others().stream().allMatch(e -> e.name().isEmpty()));
    }

    @Test void repeatedListPreservesIdentitiesAndDoesNotSimulateChanges() {
        book.packet(packet, id -> Optional.of(id.equals(a.uuid()) ? "Alex" : "Me"));
        book.listHeader(2);
        assertNull(book.listRow("Leader", List.of("Me")));
        assertNull(book.listRow("Members", List.of("Alex")));
        assertEquals(a.uuid(), book.others().getFirst().key());
    }

    @Test void completeListIdentifiesSelfByElimination() {
        book.joined("Alex");
        book.listHeader(2);
        book.listRow("Leader", List.of("Me"));
        book.listRow("Members", List.of("Alex"));
        assertTrue(book.youLead());
        assertEquals(1, book.others().size());
    }

    @Test void manualListWindow() {
        assertNull(book.listRow("Leader", List.of("Bob")));
        book.listHeader(3);
        book.listRow("Leader", List.of("Bob"));
        book.listRow("Moderators", List.of("Alex"));
        assertTrue(book.others().stream().anyMatch(e -> e.role() == MODERATOR));
        now = 2001;
        assertNull(book.listRow("Leader", List.of("Kim")));
        assertEquals(List.of("Bob"), book.transferred("Alex", "Bob", null).left());
        assertEquals("Alex", book.leader().orElseThrow());
    }
}
