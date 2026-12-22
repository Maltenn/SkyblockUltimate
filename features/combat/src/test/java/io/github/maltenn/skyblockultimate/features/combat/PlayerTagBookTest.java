package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.PlayerProfile;
import org.junit.jupiter.api.Test;

class PlayerTagBookTest {
    private static final String ID = "00000000-0000-4000-8000-000000000001";

    @Test
    void delimitersAndDamagedLines() {
        String saved = "Name||gold|a|;,=\"重\" ✦\nFriend||red|";
        var book = PlayerTagBook.parse("broken\n" + saved + "\nInvalid!||red|\nName|bad|red|\nPlayer1||red|§c");
        assertEquals(4, book.problems().size());
        assertEquals(saved, book.save());
        assertEquals(book.entries(), PlayerTagBook.parse(book.save()).entries());
        assertThrows(IllegalArgumentException.class, () -> new PlayerTagBook.Entry("Name", "", "§", "gold"));
    }

    @Test
    void uuidTakesPrecedenceOverCaseAndReusedNames() {
        var book = PlayerTagBook.parse("Name||gold|carry");
        assertNotNull(book.byName("nAME"));
        var profile = new PlayerProfile(1, "Name", ID);
        assertTrue(book.learn(profile));
        assertFalse(book.learn(profile));
        assertNull(book.byName("Name"));
        assertTrue(book.learn(new PlayerProfile(2, "Friend", ID)));
        assertEquals("Friend", book.byUuid(ID).name());
        assertNull(book.named("Name"));
        var other = new PlayerProfile(3, "Name", ID.replace('1', '2'));
        assertFalse(book.learn(other));
        assertNull(book.match(other.uuid(), other.name()));
        assertNull(book.match(other.uuid(), "Friend"));
        assertEquals(book.byUuid(ID), PlayerTagBook.parse(book.save()).byUuid(ID));
    }

    @Test
    void capAppliesToParsingAndCommands() {
        var lines = new StringBuilder();
        for (int i = 0; i <= 100; i++) lines.append("Player").append(i).append("||yellow|note\n");
        var book = PlayerTagBook.parse(lines.toString());
        assertEquals(100, book.size());
        assertEquals(1, book.problems().size());
        assertThrows(IllegalArgumentException.class, () -> PlayerTagCommand.run(book.save(), "Friend carry"));
        assertEquals("Tagged Player1", PlayerTagCommand.run(book.save(), "Player1 carry").message());
    }
}
