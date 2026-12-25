package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import org.junit.jupiter.api.Test;

class NavBookTest {
    @Test void parsingAndEdits() {
        var book = new NavBook("");
        assertEquals(14, book.buttons().size());
        var broken = new NavBook("bad");
        assertEquals(book.buttons(), broken.buttons());
        assertFalse(broken.problems().isEmpty());
        var partial = new NavBook(book.json().replace("minecraft:bone", "bad:item"));
        assertEquals(13, partial.buttons().size());
        assertEquals(1, partial.problems().size());
        assertEquals(book.buttons(), NavBook.importShare(book.share()).buttons());
        book.move("pets", 1);
        assertEquals("pets", book.buttons().getFirst().id());
        book.remove("pets");
        assertEquals(13, book.buttons().size());
        book.reset();
        for (String id : new String[]{"a", "b"})
            book.add(new NavButton(id, id, "A", "a", false, null, null, "", null, null));
        assertEquals(16, book.buttons().size());
        assertThrows(IllegalArgumentException.class, () -> book.add(NavDefaults.ALL.get(3)));
    }

    @Test void invalidSharesAreAtomic() {
        var json = new NavBook("").json();
        for (var bad : new String[]{json.replace("minecraft:bone", "bad:x"),
                json.replace("\"command\":\"pets\"", "\"command\":\"pets;is\"")}) {
            String share = NavBook.PREFIX + Base64.getEncoder().encodeToString(bad.getBytes(StandardCharsets.UTF_8));
            assertThrows(IllegalArgumentException.class, () -> NavBook.importShare(share));
        }
    }

    @Test void commandEditsValidateAndPreserveMetadata() {
        String saved = "";
        for (String edit : new String[]{"remove pets", "add pets minecraft:bone /pets All Pets", "move pets 1",
                "label pets My Pets", "icon pets BONE", "confirm pets on", "only pets hub garden", "hide pets garden"})
            saved = NavCommand.run(saved, edit).saved();
        var pets = new NavBook(saved).buttons().getFirst();
        assertEquals("My Pets", pets.label());
        assertEquals("BONE", pets.icon());
        assertTrue(pets.confirm() && pets.currentTypes().contains("pets"));
        assertEquals(2, pets.islands().size());
        assertTrue(pets.hideIslands().contains("garden"));
        assertThrows(IllegalArgumentException.class, () -> NavCommand.run("", "add a A /pets;is"));
        assertThrows(IllegalArgumentException.class, () -> NavCommand.run("", "confirm pets no"));
        for (String wrong : new String[]{"move pets x", "move pets", "remove nobody", "add", "nonsense", "import"}) {
            String said = assertThrows(IllegalArgumentException.class, () -> NavCommand.run("", wrong), wrong).getMessage();
            assertTrue(said.contains("/sbu nav "), said);
        }
        String kept = saved;
        assertThrows(IllegalArgumentException.class, () -> NavCommand.run(kept, "reset pets"));
        assertNull(NavCommand.run(saved, "reset").saved(), "asks first");
        assertEquals("", NavCommand.run(saved, "Reset confirm").saved());
    }

    @Test
    void aWrongPositionIsExplained() {
        for (String edit : List.of("move pets", "move pets abc", "move pets -1", "move pets 99999999999", "move pets \u0663")) {
            assertEquals("Say which place: /sbu nav move pets 1",
                    assertThrows(IllegalArgumentException.class, () -> NavCommand.run("", edit)).getMessage(), edit);
        }
    }
}
