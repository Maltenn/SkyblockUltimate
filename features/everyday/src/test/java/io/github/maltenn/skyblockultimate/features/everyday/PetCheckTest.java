package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PetCheckTest {
    private static final String ID = "691d6a3b-23ea-4541-80b5-771facc73b1";
    private Instant now = Instant.ofEpochMilli(1_800_000_000_000L);
    private ReplayHarness game;
    private int xp = 1_000, servers;

    @BeforeEach
    void start(@TempDir Path folder) {
        var module = new GeneratedModule().modules().getFirst();
        game = ReplayHarness.withServices(folder, () -> now, new ModuleDescriptor(module.id(), module.dependsOn(),
                module.features().stream().filter(f -> Set.of("everyday.pet_check").contains(f.id().value())).toList()));
        go("hub");
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), game.errors());
    }

    private void go(String island) {
        game.warp("mini" + ++servers + "A", island, "Banana", ID + 1);
    }

    private void summon(String pet) {
        chat("You summoned your " + pet + "!");
    }

    private void chat(String line) {
        game.accept(new Facts.Chat(GameText.of(line), false));
    }

    private void wait(int seconds) {
        for (int i = 0; i < seconds; i++) {
            now = now.plusSeconds(1);
            game.ticks(20);
        }
    }

    /** One gain every five seconds. */
    private void train(String skill, int seconds) {
        for (int i = 0; i < seconds; i += 5) {
            wait(5);
            xp += 10;
            game.accept(new Facts.Chat(GameText.of("+10 " + skill + " (" + xp + "/900,000)"), true));
        }
    }

    private List<String> said() {
        return game.said().stream().filter(s -> s.startsWith("everyday.pet_check ")).map(s -> s.substring(s.indexOf(": ") + 2)).toList();
    }

    private void run(String island, String pet) {
        go(island);
        summon(pet);
        wait(120);
        go("hub");
    }

    @Test
    void aGatheringPetLeftOutInADungeon() {
        run("dungeon", "Ender Dragon");
        assertEquals(List.of(), said());
        summon("Elephant");
        go("dungeon");
        wait(5);
        assertEquals(List.of(), said());
        wait(5);
        assertEquals(List.of("Elephant is still out · your usual dungeon pet: Ender Dragon"), said());
        // A rejoin of the same run is no new start.
        game.warp("mini" + servers + "A", "dungeon", "Banana", ID + 1);
        wait(20);
        assertEquals(1, said().size());
    }

    @Test
    void keptOutAfterTheLineItIsTheirChoice() {
        run("dungeon", "Ender Dragon");
        run("dungeon", "Elephant");
        run("dungeon", "Elephant");
        assertEquals(1, said().size());
    }

    @Test
    void whoLevelsGatheringPetsInRunsIsLeftAlone() {
        for (String pet : List.of("Elephant", "Scatha", "Squid")) run("dungeon", pet);
        assertEquals(List.of(), said());
    }

    @Test
    void nothingToCompareWithIsNoNews() {
        summon("Elephant");
        go("dungeon");
        wait(20);
        go("kuudra");
        wait(20);
        assertEquals(List.of(), said());
    }

    @Test
    void autopetIsFaster() {
        run("dungeon", "Ender Dragon");
        summon("Elephant");
        go("dungeon");
        wait(3);
        chat("Autopet equipped your [Lvl 100] Tiger! VIEW RULE");
        wait(30);
        assertEquals(List.of(), said());
    }

    @Test
    void quietForOtherPets() {
        run("dungeon", "Ender Dragon");
        for (String pet : List.of("Tiger", "Bingo", "Precursor Drone", "Owl", "Made Up Thing")) {
            summon(pet);
            go("dungeon");
            wait(15);
            go("hub");
        }
        summon("Elephant");
        chat("Your pet is now holding Exp Share.");
        go("dungeon");
        wait(15);
        assertEquals(List.of(), said());
    }

    @Test
    void slayerQuestsAreOneStretch() {
        for (String pet : List.of("Tiger", "Scatha")) {
            summon(pet);
            for (int quest = 0; quest < 4; quest++) {
                chat("  SLAYER QUEST STARTED!");
                train("Combat", 60);
            }
            now = now.plusSeconds(1_200);
        }
        assertEquals(List.of("Scatha is still out · your usual Slayer pet: Tiger"), said());
    }

    @Test
    void aSteadyMinuteOfAnotherSkill() {
        summon("Mooshroom Cow");
        train("Farming", 200);
        now = now.plusSeconds(1_200);
        summon("Scatha");
        train("Farming", 50);
        assertEquals(List.of(), said());
        train("Farming", 30);
        assertEquals(List.of("Scatha is still out · your usual Farming pet: Mooshroom Cow"), said());
        train("Farming", 600);
        assertEquals(1, said().size());
    }

    @Test
    void aFewGainsOrTwoSkillsAtOnceSayNothing() {
        summon("Squid");
        train("Fishing", 200);
        now = now.plusSeconds(1_200);
        summon("Scatha");
        for (int i = 0; i < 5; i++) {
            train("Fishing", 10);
            wait(60);
        }
        for (int i = 0; i < 20; i++) {
            train("Fishing", 5);
            train("Mining", 5);
        }
        assertEquals(List.of(), said());
    }

    @Test
    void anotherProfileHasItsOwnHabits() {
        run("dungeon", "Ender Dragon");
        game.warp("other", "hub", "Apple", ID + 2);
        summon("Elephant");
        game.warp("other2", "dungeon", "Apple", ID + 2);
        wait(20);
        assertEquals(List.of(), said());
    }

    @Test
    void theLastTenRoundsCount() {
        var habits = new PetHabits();
        for (int i = 0; i < 12; i++) habits.add(i < 2 ? "Elephant" : i % 3 == 0 ? "Tiger" : "Ender Dragon");
        var read = PetHabits.read(habits.encode() + "\nover the end");
        assertEquals(habits.encode(), read.encode());
        assertEquals("Ender Dragon", read.usual().orElseThrow());
        assertTrue(read.used("tiger") && !read.used("Elephant"));
        assertTrue(PetHabits.read("\u00a7\n\n").usual().isEmpty());
        run("dungeon", "Ender Dragon");
        assertEquals("Ender Dragon", game.kernel().services().get(Trackers.class).tracker(Id.of("everyday.pet_check"))
                .label("dungeon").orElseThrow());
    }
}
