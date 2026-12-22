package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.skyblock.TabList;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class DungeonReadTest {
    @Test
    void clockFollowsLivePatternsAndNewRuns() {
        var clock = new RunClock();
        var side = List.of("The Catacombs (F7)", "Time Elapsed: 48s");
        assertTrue(clock.update(side));
        try {
            TextPattern.applyRemote(Map.of(), DungeonText.TIME.key()::equals);
            clock.update(side);
            assertFalse(clock.started());
        } finally {
            TextPattern.applyRemote(Map.of(), ignored -> false);
        }
        assertTrue(clock.update(List.of("The Catacombs (F7)", "Time Elapsed: 14s")));
        assertEquals(14, clock.seconds());
        assertTrue(clock.started());
    }

    @Test
    void puzzleReadsFollowBothPatternsAndChangedRows() {
        var reader = new PuzzleRows();
        var tab = new TabList(List.of("Tic Tac Toe: [✦]"), List.of(), List.of());
        var row = DungeonText.PUZZLE.compiled();
        var name = CluePatterns.TIC.compiled();
        assertEquals(List.of("✦"), reader.read(tab, row, name));
        assertEquals(List.of(), reader.read(tab, row, CluePatterns.QUIZ.compiled()));
        assertEquals(List.of("✦"), reader.read(tab, row, name));
        assertEquals(List.of(), reader.read(tab, DungeonText.FLOOR.compiled(), name));
        var done = new TabList(List.of("Tic Tac Toe: [✔]"), List.of(), List.of());
        assertEquals(List.of("✔"), reader.read(done, row, name));
    }

    @Test
    void repeatedNamesStillRespectChangedDangerSettingsAndTags() {
        var classifier = new MobClass();
        var ordinary = MobClassTest.mob(1, "Zombie", "Zombie");
        var off = new MobClass.Rules("", 0);
        classifier.begin();
        assertEquals(MobClass.Kind.NONE, classifier.read(ordinary, off));
        classifier.begin();
        assertEquals(MobClass.Kind.DANGER, classifier.read(ordinary, new MobClass.Rules("Zombie", 0)));
        assertEquals(MobClass.Kind.DANGER, classifier.read(ordinary, new MobClass.Rules("", 100)));
        assertEquals(MobClass.Kind.NONE, classifier.read(ordinary, off));
        assertEquals(MobClass.Kind.STARRED, classifier.read(MobClassTest.mob(1, "Zombie", "✯ Zombie"), off));
    }
}
