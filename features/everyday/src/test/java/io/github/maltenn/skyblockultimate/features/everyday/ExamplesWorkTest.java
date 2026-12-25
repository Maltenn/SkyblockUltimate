package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.core.keys.KeyShare;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/** Every command an error or an empty list tells the player to type must work as written. */
class ExamplesWorkTest {
    @Test void shortCommands() {
        var result = AliasCommand.run("", "", "add cry warp crypt");
        assertEquals("cry warp crypt", result.custom().strip());
        var wrong = assertThrows(IllegalArgumentException.class, () -> AliasCommand.run("", "", "add 9a warp crypt"));
        assertTrue(wrong.getMessage().contains("start with a letter"), wrong.getMessage());
    }

    @Test void menuButtonsAndWheel() {
        var nav = new NavBook(NavCommand.run("", "add forge minecraft:compass warp forge", KeyShare::risk).saved());
        var button = nav.buttons().getLast();
        assertEquals(List.of("forge", "warp forge"), List.of(button.id(), button.command()));
        assertEquals("pets", new NavBook(NavCommand.run("", "move pets 1", KeyShare::risk).saved()).buttons().getFirst().id());
        assertNotNull(NavCommand.run("", "confirm pets on", KeyShare::risk).saved());
        var wheel = new RadialBook(RadialCommand.run("[]", "add forge minecraft:compass warp forge", ignored -> Optional.empty()).saved());
        assertEquals("warp forge", wheel.entries.getLast().command());
    }

    @Test void collectionLog() {
        for (String boss : List.of("revenant", "f7", "kuudra")) {
            var result = CollectionCommand.run("kc " + boss + " 1532");
            assertEquals(boss, result.edit().get("source"), result.message());
        }
        assertEquals("Added to your log: Warden Heart", CollectionCommand.run("add Warden Heart").message());
    }

    @Test void timersAndTasks() {
        var finish = TimerInput.parse("finish a", List.of("a", "b", "c"));
        assertEquals(List.of(TimerInput.Action.FINISH, "a"), List.of(finish.action(), finish.slot()));
        assertEquals(240, TimerInput.parse("4m", List.of("a", "b", "c")).seconds());
        String saved = TodoCommand.run("", "add pets Feed the pets").saved();
        assertTrue(TodoCommand.run(saved, "done pets").done());
        assertNotNull(TodoCommand.run(saved, "label pets Feed the pets").saved());
        assertNotNull(TodoCommand.run(saved, "count pets 5").saved());
        assertNotNull(TodoCommand.run(saved, "on pets dungeon.run_finished floor=F7").saved());
        assertNotNull(TodoCommand.run(saved, "reset pets daily 5").saved());
        assertNotNull(TodoCommand.run(saved, "reset pets hours 12").saved());
        assertNotNull(TodoCommand.run(saved, "template mining").saved());
        assertNotNull(TodoCommand.run(saved, "clear confirm").saved());
    }
}
