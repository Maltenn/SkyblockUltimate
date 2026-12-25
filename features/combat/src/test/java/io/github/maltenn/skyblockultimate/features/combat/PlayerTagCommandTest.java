package io.github.maltenn.skyblockultimate.features.combat;

import static io.github.maltenn.skyblockultimate.features.combat.PlayerTagCommand.run;
import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class PlayerTagCommandTest {
    @Test
    void allEditsAreExplicit() {
        assertEquals("No player tags yet. Add one: /sbu tag Steve carry", run("", "").message());
        assertTrue(run("broken", "list").message().contains("Line 1"));
        assertEquals("Name has no tag. Add one: /sbu tag Name carry", run("", "Name").message());
        assertEquals("Name has no tag", run("", "Name off").message());
        assertNull(run("", "Name off").saved());
        var add = run("", "Name carry, owes 2m");
        assertEquals("Tagged Name", add.message());
        assertEquals("Name: carry, owes 2m (yellow)", run(add.saved(), "name").message());
        String saved = run(add.saved(), "NAME colour aqua").saved();
        saved = run(saved, "Name updated").saved();
        assertEquals(saved, run(saved, "Name updated").saved());
        saved = run(saved, "Friend color red").saved();
        assertEquals("Name: updated (aqua)\nFriend: no note (red)", run(saved, "list").message());
        assertNull(run(saved, "").saved());
        var removed = run(saved, "name off");
        assertEquals("Removed the tag of Name", removed.message());
        assertEquals("Name has no tag. Add one: /sbu tag Name carry", run(removed.saved(), "Name").message());
        assertNull(run(saved, "* off").saved(), "asks first");
        assertTrue(run(saved, "* off").message().endsWith("To do it: /sbu tag clear confirm"));
        assertEquals("No player tags to remove", run("", "* off").message());
        assertEquals("", run(saved, "* off confirm").saved());
    }

    @Test
    void importAddsAndNeverTakesAway() {
        String id = "691d6a3b-23ea-4541-80b5-771facc73b16", other = "691d6a3b-23ea-4541-80b5-771facc73b11";
        String mine = "Old|" + id + "|red|carry";
        var names = PlayerTagCommand.read(mine, "One, Two,three\nold\nFour owes 2m\n!! bad\n");
        assertEquals("Added 4 · 1 not read", names.message());
        var book = PlayerTagBook.parse(names.saved());
        assertEquals(java.util.List.of("Old", "One", "Two", "three", "Four"),
                book.entries().stream().map(PlayerTagBook.Entry::name).toList());
        assertEquals("carry", book.named("old").note());
        assertEquals("owes 2m", book.named("four").note());
        // Your own export comes back as it was, also under a new name.
        assertEquals(mine, PlayerTagCommand.read("", mine).saved());
        assertEquals("Nothing new in the clipboard", PlayerTagCommand.read(mine, mine).message());
        assertEquals("Old|" + id + "|aqua|new", PlayerTagCommand.read(mine, "Renamed|" + id + "|aqua|new").saved());
        assertNull(PlayerTagCommand.read(mine, "Old|" + other + "|aqua|somebody else").saved());
        assertNull(PlayerTagCommand.read(mine, "").saved());
        assertEquals("One: owes 2, or 3 (yellow)", run(PlayerTagCommand.read("", "One owes 2, or 3").saved(), "one").message());
        // A clipboard may hold anything, also far too much of it.
        var many = new StringBuilder();
        for (int i = 0; i < 20_000; i++) many.append('p').append(i).append(", ");
        assertEquals("Added 100 · 19900 not read", PlayerTagCommand.read("", many.toString()).message());
    }

    @Test
    void suggestsTheLobbyAndWhatFitsATag() {
        var tab = java.util.List.of("[290] Skirtwearer", "[14] ColombianoGood", "Players (2)");
        String mine = "Zed||red|carry";
        assertEquals(java.util.List.of("Zed", "ColombianoGood", "Skirtwearer", "edit", "list", "import", "export"),
                PlayerTagCommand.suggest(mine, tab, ""));
        assertEquals(java.util.List.of("Skirtwearer"), PlayerTagCommand.suggest(mine, tab, "sk"));
        assertEquals(java.util.List.of("zed off"), PlayerTagCommand.suggest(mine, tab, "zed o"));
        assertTrue(PlayerTagCommand.suggest(mine, tab, "zed colour a").contains("zed colour aqua"));
        assertEquals(java.util.List.of(), PlayerTagCommand.suggest(mine, tab, "Skirtwearer "));
    }

    @Test
    void rejectsInvalidInput() {
        assertThrows(IllegalArgumentException.class, () -> PlayerTagBook.checkName("a b"));
        for (String input : new String[]{"a".repeat(17), "Name! note", "list note", "Name §a",
                "Name " + "x".repeat(25), "* anything", "Name colour"}) {
            assertThrows(IllegalArgumentException.class, () -> run("", input), input);
        }
        var failure = assertThrows(IllegalArgumentException.class, () -> run("", "Name color unknown"));
        assertTrue(failure.getMessage().contains("dark_aqua"));
        failure = assertThrows(IllegalArgumentException.class, () -> run("", "* off Bob"));
        assertEquals("To remove all tags: /sbu tag clear. To remove one: /sbu tag remove Steve", failure.getMessage());
        assertEquals("Tagged a", run("", "a b").message());
    }

    @Test
    void aLineWithAMistakeSurvivesTheNextEdit() {
        String saved = "Name||gold|carry\nFriend||purpel|owes 2m\nName||red|twice";
        assertEquals("Name||gold|trusted\nFriend||purpel|owes 2m", run(saved, "Name trusted").saved());
        assertEquals("Friend||purpel|owes 2m", run(saved, "Name off").saved());
    }
}
