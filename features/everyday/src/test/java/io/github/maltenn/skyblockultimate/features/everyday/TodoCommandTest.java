package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class TodoCommandTest {
    private String saved = "";

    private TodoBook edit(String input) {
        var result = TodoCommand.run(saved, input);
        assertFalse(result.message().isBlank());
        assertNotNull(result.saved());
        saved = result.saved();
        var book = new TodoBook(saved);
        assertEquals(List.of(), book.problems());
        return book;
    }

    @Test void commands() {
        assertEquals("daily", edit("add test My task").find("test").reset());
        assertEquals("Shouted", edit("LABEL test Shouted").find("test").label());
        assertEquals("New label", edit("label test New label").find("test").label());
        assertEquals(5, edit("reset test daily 5").find("test").hour());
        assertEquals(0, edit("reset test daily").find("test").hour());
        assertEquals("mon,fri", edit("reset test Fri, monday 19").find("test").reset());
        assertEquals(19, edit("reset test mon,fri 19").find("test").hour());
        assertEquals("sat", edit("reset test sat").find("test").reset());
        assertEquals("1,15", edit("reset test 15, 1 5").find("test").reset());
        assertEquals(5, edit("reset test 1,15 5").find("test").hour());
        assertEquals("31", edit("reset test last").find("test").reset());
        // As the card and the list write it.
        for (String hour : List.of("5 PM", "5pm", "17", "17:00")) {
            assertEquals(17, edit("reset test 1,15 " + hour).find("test").hour(), hour);
            assertEquals(17, edit("reset test mon fri " + hour).find("test").hour(), hour);
            assertEquals("mon,fri", edit("reset test mon, fri " + hour).find("test").reset(), hour);
        }
        assertEquals(0, edit("reset test daily 12 AM").find("test").hour());
        assertEquals(12, edit("reset test daily 12 PM").find("test").hour());
        for (String wrong : List.of("13 PM", "0 am", "5:30", "24", "noon"))
            assertThrows(IllegalArgumentException.class, () -> TodoCommand.run(saved, "reset test daily " + wrong), wrong);
        assertEquals("minecraft:cake", edit("icon test cake").find("test").icon());
        assertEquals("minecraft:cake", edit("label test Again").find("test").icon());
        assertThrows(IllegalArgumentException.class, () -> TodoCommand.run(saved, "icon test a cake"));
        assertEquals("", edit("icon test").find("test").icon());
        edit("label test New label");
        assertEquals(12, edit("reset test hours 12").find("test").hours());
        assertEquals("once", edit("reset test once").find("test").reset());
        assertEquals(4, edit("count test 4").find("test").count());
        var task = edit("on test mining.fetchur_done item=Red Wool").find("test");
        assertEquals("item", task.field());
        assertEquals("Red Wool", task.value());
        assertTrue(TodoCommand.run(saved, "").message().contains("test · New label · once · 4 times · mining.fetchur_done"));
        assertEquals(TodoCommand.run(saved, ""), TodoCommand.run(saved, "list"));
        task = edit("chat test my line").find("test");
        assertEquals("", task.trigger());
        assertEquals("my line", task.chat());
        assertEquals("", edit("off test").find("test").chat());
        assertEquals(List.of("hub", "garden"), edit("only test HUB garden").find("test").islands());
        assertTrue(edit("only test").find("test").islands().isEmpty());
        edit("add b B");
        assertEquals("b", edit("move b 1").tasks().getFirst().id());
        assertEquals(1, edit("remove test").tasks().size());
        var ask = TodoCommand.run(saved, "clear");
        assertTrue(ask.message().endsWith("To do it: /sbu todo clear confirm"), ask.message());
        assertTrue(edit("clear confirm").tasks().isEmpty());
    }

    @Test void answersSayWhatToDo() {
        assertTrue(TodoCommand.run("", "").message().contains("/sbu todo add pets"));
        for (String wrong : List.of("nonsense", "add", "add pets", "done nobody", "template nothing", "import nothing"))
            assertTrue(assertThrows(IllegalArgumentException.class, () -> TodoCommand.run("", wrong)).getMessage()
                    .matches(".*(/sbu todo |sbu-todo1:).*"), wrong);
    }

    @Test void packs() {
        assertTrue(TodoCommand.run("", "template").message().contains("routine (2)"));
        assertEquals(1, edit("template mining").tasks().size());
        assertEquals("Added 0, already there or no room: 1", TodoCommand.run(saved, "template mining").message());
        edit("template dungeons");
        edit("template routine");
        var share = TodoCommand.run(saved, "share");
        assertTrue(share.message().contains("copy"));
        saved = "";
        assertEquals(4, edit("import " + share.share()).tasks().size());
        assertEquals("Added 0, already there or no room: 4", TodoCommand.run(saved, "import " + share.share()).message());
    }

    @Test void marksAndErrors() {
        edit("add a A");
        for (String op : List.of("done", "undo")) {
            var result = TodoCommand.run(saved, op + " a");
            assertEquals("a", result.mark());
            assertEquals(op.equals("done"), result.done());
            assertNull(result.saved());
        }
        for (String bad : List.of("done b", "undo b", "wat", "on a", "chat a", "template bad", "reset a hours"))
            assertThrows(IllegalArgumentException.class, () -> TodoCommand.run(saved, bad));
    }
}
