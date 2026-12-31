package io.github.maltenn.skyblockultimate.features.combat;

import static io.github.maltenn.skyblockultimate.features.combat.SlayerLevels.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;

class KillCheckTest {
    private final KillCheck check = new KillCheck(2, 3, 5);

    private void quest(String text) {
        check.quest(Optional.of(ZOMBIE), text, 0);
        check.progress(0, 0);
    }

    private void spiders(long at) {
        check.kill("Dasher Spider", Set.of(SPIDER), at);
        check.kill("Dasher Spider", Set.of(SPIDER), at + 100);
    }

    @Test
    void beforeAfterAndBetween() {
        quest("0/500 Combat XP");
        check.progress(1, 1000);
        spiders(2000);
        spiders(4000);
        check.progress(2, 5000);
        check.kill("Dasher Spider", Set.of(SPIDER), 8000);
        check.progress(3, 8100);
        check.kill("Dasher Spider", Set.of(SPIDER), 8200);
        assertTrue(check.settle(11000).isEmpty());
        assertEquals(0, check.wrongKills());
    }

    @Test
    void targetWindowAndRoundedBar() {
        for (String text : List.of("0/500 Combat XP", "4.2k/4.8k Combat XP")) {
            check.reset();
            quest(text);
            check.kill("Dasher Spider", Set.of(SPIDER), 0);
            check.settle(2500);
            spiders(31000);
            assertTrue(check.settle(33000).isEmpty());
            var warning = check.settle(33100).orElseThrow();
            assertEquals(KillCheck.Kind.WRONG_TARGET, warning.kind());
            assertEquals(SPIDER, warning.mobLine());
            assertEquals(3, check.wrongKills());
            assertTrue(check.settle(34000).isEmpty());
        }
    }

    @Test
    void exactStreakAndStep() {
        for (String text : List.of("38/40 Kills", "1,234/4.8k Combat XP", "4.2k/4.8k Combat XP")) {
            check.reset();
            quest(text);
            check.kill("Mystery Mob", Set.of(), 10);
            check.kill("Mystery Mob", Set.of(), 300);
            assertTrue(check.settle(2500).isEmpty());
            check.progress(50, 3000);
            assertEquals(0, check.streak());
            for (int i = 0; i < 3; i++) check.kill("Zombie", Set.of(ZOMBIE), 6000 + i);
            assertTrue(check.settle(9000).isEmpty(), "the sidebar may still count them");
            var warning = check.settle(12100);
            if (text.startsWith("4.2")) assertTrue(warning.isEmpty());
            else assertEquals(KillCheck.Kind.UNCOUNTED, warning.orElseThrow().kind());
        }
    }

    /** Live capture 2026-12-31: the count jumped from 6 to 14 up to 2 s after our warning. */
    @Test
    void aLateJumpOfTheSidebarIsProgress() {
        quest("6/26 Kills");
        for (int i = 0; i < 8; i++) check.kill("Crypt Ghoul", Set.of(ZOMBIE), 1000 + i * 100);
        assertTrue(check.settle(4500).isEmpty());
        check.progress(14, 5000);
        assertTrue(check.settle(8000).isEmpty());
        assertEquals(0, check.streak());
    }

    /** Same capture: the goal went from 51 to 26 and the count stayed. */
    @Test
    void aNewGoalIsProgress() {
        check.quest(Optional.of(ZOMBIE), "6/51 Kills", 0);
        check.progress(6, 0);
        for (int i = 0; i < 3; i++) check.kill("Crypt Ghoul", Set.of(ZOMBIE), 1000 + i);
        check.quest(Optional.of(ZOMBIE), "6/26 Kills", 1500);
        check.progress(6, 1500);
        assertTrue(check.settle(20_000).isEmpty());
    }

    @Test
    void fightAndLineChangesDiscardPendingKills() {
        quest("Slay the boss!");
        spiders(0);
        assertTrue(check.settle(3000).isEmpty());
        quest("0/500 Combat XP");
        spiders(4000);
        check.quest(Optional.of(WOLF), "0/500 Combat XP", 5000);
        assertTrue(check.settle(7000).isEmpty());
        assertEquals(0, check.wrongKills());
    }

    @Test
    void gapGraceAndRestart() {
        spiders(0);
        assertTrue(check.settle(3000).isEmpty());
        check.ended("failed", 4000);
        spiders(5000);
        assertTrue(check.settle(8000).isEmpty());
        spiders(10000);
        var warning = check.settle(13000).orElseThrow();
        assertEquals(KillCheck.Kind.NO_QUEST, warning.kind());
        assertEquals("failed", warning.reason());
        spiders(20000);
        assertTrue(check.settle(23000).isEmpty());
        check.started(24000);
        check.ended("cancelled", 25000);
        spiders(31000);
        check.started(32000);
        assertTrue(check.settle(35000).isEmpty());
    }
}
