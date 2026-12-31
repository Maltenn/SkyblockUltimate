package io.github.maltenn.skyblockultimate.features.combat;

import static io.github.maltenn.skyblockultimate.features.combat.FactionQuest.Category.*;
import static io.github.maltenn.skyblockultimate.features.combat.FactionQuest.State.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.SackStock;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import java.util.*;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class FactionQuestBookTest {
    private final FactionQuestBook book = new FactionQuestBook();

    private void read(String... rows) { book.tab(List.of(rows), Assertions::fail); }
    private FactionQuest first() { return book.quests.values().iterator().next(); }

    @Test void editorPreviewStaysCompact() {
        var card = assertInstanceOf(Element.Box.class, FactionQuestCard.preview());
        var body = assertInstanceOf(Element.Flow.class, card.child());
        assertEquals(5, body.children().size(), "Faction, reputation, title gap and two quests");
        for (var row : body.children()) {
            if (row instanceof Element.Flow flow) assertTrue(flow.horizontal(), "No nested sections");
        }
    }

    @Test void categories() {
        var dropped = new ArrayList<String>();
        book.tab(List.of(" ✖ Rescue Mission", " ✔ Digested Mushrooms x20", " ✖ Slugfish x1",
                " ✖ Kill Kuudra Basic Tier", " ✖ Ashfang", " ✖ Balance Rank S", " ✖ Mystery"), dropped::add);
        assertEquals(List.of("Mystery"), dropped);
        assertEquals(List.of(Rescue, Fetch, Fishing, Kuudra, Miniboss, Dojo),
                book.quests.values().stream().map(FactionQuest::category).toList());
        for (String test : FactionQuest.TESTS) assertEquals(Dojo, FactionQuest.classify(test + " Rank A", false));
        assertEquals(READY, book.quests.get("Digested Mushrooms").state());
    }

    @Test void inventoryAndSacks() {
        read(" ✖ Digested Mushrooms x20");
        var sacks = new SackStock(List.of(new SackStock.Entry(first().name(), Optional.empty(), 10, true, 1)));
        book.fetch(Map.of(first().name(), 2L), sacks);
        assertEquals(12, first().progress());
        book.fetch(Map.of(first().name(), 11L), sacks);
        assertEquals(20, first().progress());
        assertEquals(READY, first().state());
    }

    @Test void fallbackAndBoard() {
        read(" ✖ Ashfang");
        book.kill(CrimsonBoss.ASHFANG);
        assertEquals(2, first().amount());
        assertEquals(TODO, first().state());
        book.board("Miniboss", List.of("miniboss 1 time!"));
        assertEquals(1, first().amount());
        assertEquals(READY, first().state());
        read(" ✖ Mage Outlaw");
        book.board("Miniboss", List.of("Kill the Mage Outlaw miniboss 2 times!"));
        book.kill(CrimsonBoss.MAGE_OUTLAW);
        book.kill(CrimsonBoss.MAGE_OUTLAW);
        assertEquals(READY, first().state());
        assertEquals(1, book.kills.size());
    }

    @Test void matchingTierPersistenceAndReset() {
        read(" ✖ Kill Kuudra Basic Tier", " ✖ Bladesoul");
        book.finish(KeyTier.BASIC);
        assertEquals(READY, first().state());
        read(" ✖ Kill Kuudra Burning Tier");
        book.finish(KeyTier.HOT);
        assertEquals(TODO, first().state());
        book.finish(KeyTier.FIERY);
        assertEquals(READY, first().state(), "that tier or higher");
        read(" ✖ Kill Kuudra Basic Tier", " ✖ Bladesoul");
        book.finish(KeyTier.BASIC);
        book.kill(CrimsonBoss.BLADESOUL);
        book.today = 110;
        book.faction = KeyFaction.MAGE;
        book.reputation.put(book.faction, 9600L);
        var restored = FactionQuestBook.decode(book.encode());
        assertEquals(book.encode(), restored.encode());
        assertFalse(restored.tab(List.of(" ✖ Bladesoul"), Assertions::fail));
        assertTrue(restored.tab(List.of(" ✖ Rescue Mission"), Assertions::fail));
        assertTrue(restored.runs.isEmpty() && restored.kills.isEmpty());
        assertEquals(0, restored.today);
        assertEquals(9600, restored.best());
    }

    @Test void aRepeatedQuestNameStillStartsANewDay() {
        read(" ✔ Rescue Mission", " ✖ Bladesoul");
        book.board("Rescue", List.of("COMPLETE"));
        book.kill(CrimsonBoss.BLADESOUL);
        book.today = 50;
        assertFalse(book.tab(List.of(" ✔ Rescue Mission"), Assertions::fail));
        assertFalse(book.tab(List.of(" ✔ Rescue Mission", " ✖ Bladesoul"), Assertions::fail));
        assertEquals(CLAIMED, book.quests.get("Rescue Mission").state());
        assertTrue(book.tab(List.of(" ✖ Rescue Mission", " ✖ Ashfang"), Assertions::fail));
        assertEquals(TODO, book.quests.get("Rescue Mission").state());
        assertTrue(book.kills.isEmpty());
        assertEquals(0, book.today);
    }

    @Test void thresholds() {
        assertEquals("Neutral", FactionTitles.title(0));
        assertEquals("Neutral", FactionTitles.title(999));
        assertEquals("Friendly", FactionTitles.title(1000));
        assertEquals("Trusted", FactionTitles.title(3000));
        assertEquals("Honored", FactionTitles.title(11999));
        assertEquals("Hero", FactionTitles.title(12000));
        assertNull(FactionTitles.next(12000));
    }
}
