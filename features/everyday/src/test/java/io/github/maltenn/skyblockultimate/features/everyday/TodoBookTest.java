package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Base64;
import java.util.List;
import org.junit.jupiter.api.Test;

class TodoBookTest {
    private static TodoTask task(String id) {
        return new TodoTask(id, "§aCollect §bitems", "daily", 0, 0, 1, "", "", "", "", List.of("HUB"));
    }

    @Test void partialRead() {
        var book = new TodoBook("""
                [{"id":"A","label":"One"},null,{"id":"a","label":"Duplicate"},
                 {"count":"1","label":"Bad","id":"bad"},{"id":"two","label":"Two"}]
                """);
        assertEquals(3, book.problems().size());
        assertEquals(2, book.tasks().size());
        assertEquals(1, book.find("a").count());
        assertEquals("Two", book.find("two").label());
        assertFalse(new TodoBook("[{}").problems().isEmpty());
        assertEquals("Collect items", task("a").label());
        assertEquals(List.of("hub"), task("A").islands());
    }

    @Test void limits() {
        for (String id : List.of("", "x".repeat(25), "a-b"))
            assertThrows(IllegalArgumentException.class, () -> task(id));
        var book = new TodoBook("");
        book.add(task("x".repeat(24)));
        book.add(task("a"));
        assertThrows(IllegalArgumentException.class, () -> book.add(task("A")));
        for (int i = 2; i < 50; i++) book.add(task("t" + i));
        assertThrows(IllegalArgumentException.class, () -> book.add(task("last")));
        for (String edit : List.of("label a §a", "label a " + "a".repeat(41), "count a 0", "count a 101",
                "reset a daily -1", "reset a daily 24", "reset a hours 0", "reset a hours 169",
                "on a todos.x", "on a everyday.todo_mark", "chat a ab", "on a mining.test a=b c=d"))
            assertThrows(IllegalArgumentException.class, () -> TodoCommand.run(book.save(), edit), edit);
        for (String edit : List.of("label a " + "a".repeat(40), "count a 100", "reset a daily 23", "reset a hours 168"))
            assertNotNull(TodoCommand.run(book.save(), edit).saved());
    }

    @Test void orderAndSharing() {
        var book = new TodoBook("");
        book.add(task("a"));
        assertEquals(new TodoBook.Added(1, 1), book.appendAll(List.of(task("a"), task("b"))));
        book.move("b", 1);
        assertEquals("b", book.tasks().getFirst().id());
        assertThrows(IllegalArgumentException.class, () -> book.move("b", 0));
        assertEquals(book.tasks(), TodoBook.importShare(book.share()).tasks());
        assertFalse(book.share().contains("="));
        book.remove("b");
        assertEquals(List.of(task("a")), book.tasks());
        for (String input : List.of("bad", TodoBook.PREFIX + "$", TodoBook.PREFIX + "a".repeat(8000),
                TodoBook.PREFIX + Base64.getUrlEncoder().encodeToString("[{}]".getBytes(java.nio.charset.StandardCharsets.UTF_8)),
                TodoBook.PREFIX + "ew"))
            assertThrows(IllegalArgumentException.class, () -> TodoBook.importShare(input));
    }
}
