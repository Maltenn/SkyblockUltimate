package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;
import io.github.maltenn.skyblockultimate.api.item.MenuButtons.State;
import io.github.maltenn.skyblockultimate.core.keys.KeyShare;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import org.junit.jupiter.api.Test;

class RadialBookTest {
    private static String edit(String saved, String command) {
        return RadialCommand.run(saved, command, KeyShare::risk).saved();
    }

    @Test void defaultsAndModes() {
        var book = new RadialBook("");
        assertEquals(List.of("is", "hub", "warp garden", "storage", "pets", "wardrobe", "sacks", "bz"),
                book.entries.stream().map(RadialBook.Entry::command).toList());
        assertEquals(book.entries, new RadialBook(book.format()).entries);
        assertEquals(book.slices("private_island"), book.slices("dynamic"));
        var home = new RadialBook(edit("[]", "add home STONE warp home"));
        assertEquals(State.CURRENT, home.slices("dynamic").getFirst().state());
        assertEquals(State.CURRENT, book.slices("garden").get(2).state());
        String saved = edit("[]", "add dig STONE warp mining_3 Dig");
        saved = edit(saved, "only dig crystal_hollows");
        assertEquals(1, new RadialBook(saved).slices("crystal_hollows").size());
        assertTrue(new RadialBook(saved).slices("hub").isEmpty());
        saved = edit(saved, "only dig dwarven_mines private_island garden");
        saved = edit(saved, "hide dig dynamic garden");
        var filtered = new RadialBook(saved);
        assertTrue(filtered.slices("private_island").isEmpty());
        assertTrue(filtered.slices("garden").isEmpty());
        assertEquals(State.CURRENT, filtered.slices("mining_3").getFirst().state());
    }

    @Test void editsAndSharing() {
        String saved = edit("", "remove hub");
        saved = edit(saved, "add zoom minecraft:spyglass sbu zoom Zoom in");
        saved = edit(saved, "move zoom 1");
        assertEquals("sbu zoom", new RadialBook(saved).entries.getFirst().command());
        saved = edit(saved, "label zoom Look closer");
        saved = edit(saved, "icon zoom STONE");
        String code = RadialCommand.run(saved, "share", KeyShare::risk).share();
        assertTrue(code.startsWith("sbu-radial1:"));
        assertEquals(saved, edit("", "import " + code));
        String kept = saved;
        assertThrows(IllegalArgumentException.class, () -> edit(kept, "reset zoom"));
        assertNull(edit(saved, "reset"), "asks first");
        assertEquals("", edit(saved, "Reset confirm"));
        assertEquals("sbu settings zoom", new RadialBook(edit("[]",
                "add options STONE \"sbu settings zoom\" Settings")).entries.getFirst().command());
        for (String command : List.of("move hub 0", "move hub x", "add", "nonsense", "add full STONE pets", "remove nope",
                "label hub", "icon hub bad", "import bogus", "import sbu-radial1:!", "import sbu-radial1:e30=")) {
            assertThrows(IllegalArgumentException.class, () -> edit("", command));
        }
    }

    @Test void badEntriesAndLimits() {
        String mixed = """
                [null,{},{"id":"bad","label":"Bad","icon":"bad","command":"pets"},
                 {"id":"risk","label":"Trade","icon":"STONE","command":"/trade someone"},
                 {"id":"chain","label":"Two","icon":"STONE","command":"hub;is"},
                 {"id":"ok","label":"Pets","icon":"BONE","command":"pets"}]
                """;
        assertEquals(2, new RadialBook(mixed).entries.size());
        assertTrue(new RadialBook("oops").entries.isEmpty());
        String code = Base64.getEncoder().encodeToString(mixed.getBytes(StandardCharsets.UTF_8));
        var result = RadialCommand.run("", "import sbu-radial1:" + code, KeyShare::risk);
        assertTrue(result.message().contains("Skipped risk"));
        assertTrue(result.message().contains("Skipped bad"));
        assertEquals(1, new RadialBook(result.saved()).entries.size());
        String extra = new RadialBook("").format();
        extra = extra.substring(0, extra.length() - 1) + "," + mixed.substring(1);
        assertEquals(8, new RadialBook(extra).entries.size());
        assertTrue(RadialCommand.run(extra, "list", KeyShare::risk).message().contains("the wheel holds 8"));
    }
}
