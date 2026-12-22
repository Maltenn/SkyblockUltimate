package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.TeamBook.Sort.*;
import static io.github.maltenn.skyblockultimate.features.dungeons.TeamBook.State.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;
import org.junit.jupiter.api.Test;

class TeamBookTest {
    private final TeamBook book = new TeamBook();
    private final LeapRoster roster = new LeapRoster();

    private void tab(String... lines) {
        var list = List.of(lines);
        roster.tab(list);
        book.tab(roster.members(), PartyRoster.size(list), list, 0);
    }

    private List<TeamBook.Change> side(long now, String... lines) {
        return book.sidebar(TeamSidebar.read(List.of(lines)), now);
    }

    private TeamBook.Mate first() {
        return book.mates(TAB).getFirst();
    }

    @Test
    void identityClassesAndOrder() {
        tab("Party (5)", "Ash (Mage XL)");
        assertFalse(first().self());
        assertTrue(book.missingClasses().isEmpty());
        tab("Party (5)", "Ash (Mage XL)", "Bay (Tank)", "Elm (Mage)", "Oak (Archer)", "Sun (Healer)");
        side(0, "[M] ash 5000", "[T] Bay DEAD", "[M] Elm 4000");
        assertFalse(book.mates(TAB).stream().anyMatch(TeamBook.Mate::self));
        side(1, "[M] ash 5000", "[T] Bay DEAD", "[M] Elm 1200", "[A] Oak 3000");
        book.self(OptionalLong.of(500), OptionalLong.of(1000));
        assertEquals(5, book.mates(TAB).size());
        assertEquals("Ash", first().name());
        assertEquals(40, first().level().orElseThrow());
        var me = book.mates(CLASS).getFirst();
        assertTrue(me.self());
        assertEquals("Sun", me.name());
        assertEquals(50, me.percent().orElseThrow());
        assertEquals("Elm", book.mates(HEALTH).getFirst().name());
        assertEquals(DEAD, book.mates(HEALTH).getLast().state());
        assertEquals(List.of(DungeonClass.BERSERK), book.missingClasses());
        assertEquals(List.of(DungeonClass.MAGE), book.duplicateClasses());
        book.reset();
        assertTrue(book.mates(TAB).isEmpty());
        assertEquals(0, book.deaths());
        assertFalse(book.pending());
        tab("Ash (Mage)");
        assertTrue(first().self());
        assertTrue(first().health().isEmpty());
        book.died("You", 4);
        assertEquals(DEAD, first().state());
    }

    @Test
    void samplesHysteresisAndCooldownArePerPlayer() {
        side(0, "[M] Ash 700");
        side(100, "[M] Ash 600");
        assertTrue(first().percent().isEmpty());
        assertInstanceOf(TeamBook.Low.class, side(200, "[M] Ash 140", "[X] Oak 1000").getFirst());
        assertEquals(20, first().percent().orElseThrow());
        assertTrue(book.mates(TAB).getLast().cls().isEmpty());
        assertEquals(1, side(300, "[M] Ash 308", "[X] Oak 200").size());
        assertEquals(LOW, first().state());
        assertInstanceOf(TeamBook.Recovered.class, side(400, "[M] Ash 315").getFirst());
        assertEquals(ALIVE, first().state());
        assertTrue(side(500, "[M] Ash 200").isEmpty());
        assertEquals(LOW, first().state());
        assertTrue(side(9000, "[M] Ash 210").isEmpty());
        side(9100, "[M] Ash 400");
        assertEquals(1, side(9200, "[M] Ash 150").size());
    }

    @Test
    void deathAndReviveEdges() {
        side(1, "[M] Ash 5000");
        assertInstanceOf(TeamBook.Died.class, book.died("ASH", 1000).getFirst());
        assertTrue(side(1500, "[M] Ash DEAD").isEmpty());
        assertEquals(1000, first().deadSince().orElseThrow());
        assertEquals(1, first().deaths());
        var change = assertInstanceOf(TeamBook.Revived.class,
                book.revived("Ash", Optional.of("Bay"), 5300).getFirst());
        assertEquals(4, change.deadSeconds());
        assertEquals("Bay", change.by().orElseThrow());
        assertTrue(side(5400, "[M] Ash DEAD").isEmpty());
        assertTrue(side(5500, "[M] Ash 300").isEmpty());
        assertEquals(300, first().peak().orElseThrow());
        assertTrue(first().percent().isEmpty());
        side(6000, "[M] Ash DEAD");
        assertTrue(book.died("Ash", 6500).isEmpty());
        assertEquals(6500, first().deadSince().orElseThrow());
        assertInstanceOf(TeamBook.Revived.class, side(7500, "[M] Ash 1000").getFirst());
        assertTrue(book.revived("Ash", Optional.empty(), 7600).isEmpty());
        assertEquals(2, first().revives());
        assertEquals(2, first().deaths());
    }

    @Test
    void ghostInBothListsAndClassReturning() {
        tab("Bay (Tank)", "Oak (Mage)");
        side(0, "[T] Bay 10000");
        side(1000, "[T] Bay DEAD");
        tab("Bay (Tank)", "Oak (Mage)");
        assertEquals(DEAD, first().state());
        tab("Bay (DEAD)", "Oak (Mage)");
        assertEquals(1, first().deaths());
        roster.tab(List.of("Bay (Tank)", "Oak (Mage)"));
        var revived = assertInstanceOf(TeamBook.Revived.class, book.tab(roster.members(), 4100).getFirst());
        assertEquals(3, revived.deadSeconds());
        assertEquals(1, first().revives());
        assertTrue(side(4200, "[T] Bay 2000").isEmpty());
        assertEquals(2000, first().peak().orElseThrow());
    }

    @Test
    void offlineAndContiguousExtras() {
        tab("Bay (Tank)", "Ult Cooldown: READY", "Revives: 2", "Oak (Mage)", "Stats", "Revives: 4", "Ash (Healer)");
        assertEquals("READY", first().ult().orElseThrow());
        assertEquals(2, first().reviveStones().orElseThrow());
        assertTrue(book.mates(TAB).get(1).reviveStones().isEmpty());
        side(0, "[T] Bay 5000", "[M] Oak 3000");
        side(10, "[M] Oak 3000");
        assertTrue(book.pending());
        book.tick(5010);
        assertEquals(ALIVE, first().state());
        book.tick(5011);
        assertEquals(OFFLINE, first().state());
        assertEquals(ALIVE, book.mates(TAB).getLast().state());
        assertFalse(book.pending());
        side(6000, "[T] Bay 5000", "[M] Oak 3000");
        assertEquals(ALIVE, first().state());
    }

    @Test
    void listsThatLagBehindTheDeathLineDoNotRevive() {
        tab("Bay (Tank)", "Oak (Mage)");
        side(0, "[T] Bay 10000");
        assertEquals(1, book.died("Bay", 1000).size());
        assertTrue(side(1100, "[T] Bay 9000").isEmpty());
        roster.tab(List.of("Bay (Tank)", "Oak (Mage)"));
        assertTrue(book.tab(roster.members(), 1200).isEmpty());
        assertTrue(side(1500, "[T] Bay DEAD").isEmpty());
        assertEquals(DEAD, first().state());
        assertEquals(1, first().deaths());
        assertEquals(0, first().revives());
        assertInstanceOf(TeamBook.Revived.class, side(2000, "[T] Bay 5000").getFirst());
        book.died("Bay", 10_000);
        assertInstanceOf(TeamBook.Revived.class, side(13_000, "[T] Bay 5000").getFirst());
    }
}
