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
