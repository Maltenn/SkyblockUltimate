package io.github.maltenn.skyblockultimate.features.everyday;

import static io.github.maltenn.skyblockultimate.features.everyday.RaffleRead.*;
import static io.github.maltenn.skyblockultimate.features.everyday.RaffleRead.State.*;
import static org.junit.jupiter.api.Assertions.*;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class RaffleReadTest {
    private final RaffleRead tasks = new RaffleRead(kind("Raffle Tasks").orElseThrow());
    private final RaffleRead prizes = new RaffleRead(kind("Previous Raffles").orElseThrow());

    private static MenuItem item(String icon, String... lore) {
        return new MenuItem(4, "minecraft:" + icon, Optional.empty(), 1, "Example", List.of(lore));
    }

    @Test void lastRecognizedLineWinsRegardlessOfIcon() {
        for (var icon : List.of("map", "paper", "filled_map", "book")) {
            assertEquals(new Slot(4, "Example", TASK_OPEN),
                    tasks.slot(item(icon, "Description", "INCOMPLETE")).orElseThrow());
            assertEquals(TASK_DONE, tasks.slot(item(icon, "INCOMPLETE", "COMPLETE", "")).orElseThrow().state());
            assertEquals(TASK_OPEN, tasks.slot(item(icon, "COMPLETE", " INCOMPLETE ", "Footer")).orElseThrow().state());
        }
        assertTrue(tasks.slot(item("paper", "Complete tasks to earn tickets")).isEmpty());
        assertTrue(tasks.slot(item("glass_pane")).isEmpty());
        assertTrue(prizes.slot(item("arrow", "Go Back")).isEmpty());
    }

    @Test void onlyStatesForThisMenu() {
        var waiting = item("book", "Click to reveal your prize!", "", "Footer");
        assertEquals(PRIZE_WAITING, prizes.slot(waiting).orElseThrow().state());
        assertTrue(tasks.slot(waiting).isEmpty());
        for (var line : List.of("You claimed your prize!", "You've claimed this raffle!")) {
            var claimed = item("gold_block", "Click to reveal your prize!", line, "");
            assertEquals(PRIZE_CLAIMED, prizes.slot(claimed).orElseThrow().state());
            assertTrue(tasks.slot(claimed).isEmpty());
        }
        assertTrue(prizes.slot(item("map", "COMPLETE", "INCOMPLETE")).isEmpty());
    }
}
