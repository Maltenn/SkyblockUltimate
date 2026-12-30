package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.DungeonsTest.chat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.time.InstantSource;
import java.util.List;
import java.util.Locale;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Whole runs as the game sends them, every feature at its default, only real facts: what does the player get to read? */
class WholeRunTest {
    private long now;
    private ReplayHarness game;
    private int second;

    @Test
    void aDefaultRunSaysEachThingOnce(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, (InstantSource) () -> Instant.ofEpochMilli(now),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.warp("mini77CK", "dungeon", "Mango", "0b1e2f34-0000-0000-0000-000000000000");
        side(0, 0);
        game.accept(chat("[NPC] Mort: Here, I found this map when I first entered the dungeon."));
        run(5, 0, 1, 0, 0, "[✦]");
        run(60, 20, 6, 20, 1, "[✦]", "Player2 has obtained Wither Key!");
        run(10, 22, 7, 24, 1, "[✦]", "Player2 opened a WITHER door!");
        run(60, 50, 15, 50, 3, "[✔]", "Player2 has obtained Blood Key!", "The BLOOD DOOR has been opened!",
                "[BOSS] The Watcher: Oh.. hello?");
        run(40, 70, 21, 70, 4, "[✔]", "[BOSS] The Watcher: That will be enough for now.",
                "PUZZLE FAIL! Player2 killed a Blaze in the wrong order! Yikes!");
        run(20, 96, 29, 100, 5, "[✔]", "[BOSS] The Watcher: You have proven yourself. You may pass.");
        run(20, 100, 30, 100, 5, "[✔]", "[BOSS] Maxor: WELL! WELL! WELL! LOOK WHO'S HERE!");
        run(90, 100, 31, 100, 5, "[✔]", "                        ☠ Defeated Maxor, Storm, Goldor, and Necron in 05m 41s",
                "                         Team Score: 305 (S+)");
        assertEquals(List.of(), game.errors());
        var said = game.said();
        assertEquals(said.stream().distinct().toList(), said, "nothing twice");
        assertEquals(List.of("dungeons.callouts line: Puzzle failed"), said(said, "dungeons.callouts"),
                "keys and Blood are on the cards");
        assertEquals(List.of("dungeons.blood banner: Kill blood"), said(said, "dungeons.blood"));
        assertTrue(said.contains("dungeons.score notice: 300 score · S+ reached"), said.toString());
        assertTrue(said.size() <= 8, said.toString());
    }

    /**
     * Four runs in a row as a Mage in a party of five: F1 with a disconnect at Bonzo, F5 with one in the clear, F7
     * with one in the terminals, M7 with a death at Necron. The timeline is written to {@code build/whole-run.txt}: read it after
     * changing what a dungeon feature shows or says.
     */
    @Test
    void fourRunsInARow(@TempDir Path folder) throws java.io.IOException {
        var screen = new RunScreen(folder);
        screen.enter("77CK", "F1");
        clear(screen, false, false, true, "You come back by yourself");
        bonzo(screen);
        over(screen, 30);
        screen.enter("12AB", "F5");
        clear(screen, false, true, false, BOSS);
        livid(screen);
        over(screen, 0);
        screen.enter("80D", "F7");
        clear(screen, true, false, true, BOSS);
        necron(screen, true, false);
        end(screen, "Maxor, Storm, Goldor, and Necron");
        over(screen, 30);
        screen.enter("41F", "M7");
        clear(screen, true, false, false, BOSS);
        necron(screen, false, true);
        dragons(screen);
        over(screen, 0);
        java.nio.file.Files.createDirectories(Path.of("build"));
        java.nio.file.Files.write(Path.of("build", "whole-run.txt"), screen.log);
        assertEquals(List.of(), screen.game.errors());
    }

    private static final String BOSS = "You come back when the boss starts";

    /** With the map in the hand it says who is where, dead or low, and the team card is not needed. */
    @Test
    void theMapSpeaksForTheTeam(@TempDir Path folder) {
        var screen = new RunScreen(folder);
        var map = new MapFixtures().tile(0, 30).tile(1, 63).tile(2, 63).tile(6, 63).tile(7, 63)
                .tile(3, 85).fill(21, 11, 4, 4, 63).fill(41, 11, 4, 4, 63).fill(61, 11, 4, 4, 85).fill(11, 21, 4, 4, 63)
                .mark(0, "frame").mark(1, "player").mark(2, "player").mark(6, "player").mark(7, "player");
        screen.game.services().setDungeonMaps(new io.github.maltenn.skyblockultimate.api.world.DungeonMaps() {
            @Override public boolean available() { return true; }
            @Override public java.util.Optional<io.github.maltenn.skyblockultimate.api.world.MapPicture> latest() {
                return java.util.Optional.of(map.picture(1));
            }
        });
        screen.enter("77CK", "F7");
        screen.tab(0, 0, 0, 0);
        screen.start();
        screen.seconds(40);
        for (String mate : List.of("Player2", "Player3", "Player4", "Player5")) {
            assertTrue(screen.card("dungeons.map").contains(mate), screen.cards.toString());
        }
        screen.dead("Player3", true);
        screen.seconds(15);
        assertTrue(screen.card("dungeons.map").contains("Dead"), screen.cards.toString());
        assertFalse(screen.up.containsKey("dungeons.teammates"), screen.up.toString());
        // The map, the run, the next step, and its words under the crosshair for a moment.
        assertTrue(screen.mostCards <= 4, screen.crowd);
        assertEquals(3, screen.cards.keySet().stream().filter(id -> !id.equals("dungeons.copilot_aim")).count(), screen.cards.toString());
        assertEquals(List.of(), screen.game.errors());
    }

    /** What must hold for every run, then out to the Dungeon Hub. */
    private static void over(RunScreen screen, int savers) {
        var said = new java.util.ArrayList<>(screen.said());
        // One per section of the terminals.
        said.removeIf(line -> line.startsWith("dungeons.terminal_hud line: Last task:"));
        assertEquals(said.stream().distinct().toList(), said, "nothing twice");
        assertTrue(said.size() <= 10, said.toString());
        assertTrue(screen.mostCards <= 4, screen.crowd);
        assertTrue(screen.up.getOrDefault("dungeons.invincibility", 0) <= savers, "death savers rest: " + screen.up);
        assertTrue(screen.up.getOrDefault("dungeons.teammates", 0) <= 150, "the team rests while all are well: " + screen.up);
        assertEquals(List.of(), screen.run("-card dungeons.score"), "up all run long, with the blood room and the boss");
        for (String noise : List.of("???", "Talk to them", "Gate: ", "Ready up")) {
            assertEquals(List.of(), screen.run(noise), "nothing to act on");
        }
        assertFalse(screen.run("+card dungeons.score").getFirst().matches(".*(Deaths|Milestone|Blood done).*"),
                "nothing left from the run before");
        screen.leave();
        assertEquals(List.of(), screen.cards.keySet().stream().filter(id -> id.startsWith("dungeons.")).toList());
    }

    /** The clear as a party plays it: keys, a blessing, milestones, a death, a mask, a failed puzzle, Blood. */
    private static void clear(RunScreen screen, boolean mimic, boolean rejoin, boolean mask, String ghost) {
        screen.tab(0, 0, 0, 0);
        screen.say("Player2 is now ready!", "[MVP+] Me is now ready!",
                "[MVP+] Me has started the dungeon countdown. The dungeon will begin in 1 minute.");
        screen.seconds(5);
        assertFalse(screen.card("dungeons.copilot").isEmpty(), "the role, once ready");
        screen.start();
        screen.seconds(20);
        screen.cleared(8);
        screen.tab(2, 4, 0, 0, "???: [✦]", "???: [✦]");
        screen.say("Player2 has obtained Wither Key!");
        screen.seconds(8);
        screen.say("Player2 opened a WITHER door!", "DUNGEON BUFF! Player3 found a Blessing of Power V!");
        screen.bar("1,234/1,234❤     300/300✎ Mana     1/5 Secrets");
        screen.seconds(15);
        screen.say("Mage Milestone ❶: You have dealt 300,000 Total Damage so far! 45s");
        screen.cleared(30);
        screen.tab(8, 22, 2, 0, "Water Board: [✦]", "???: [✦]");
        screen.seconds(30);
        screen.say(" ☠ You were killed by Zombie Grunt and became a ghost.");
        screen.dead("Me", true);
        screen.tab(9, 24, 2, 1, "Water Board: [✦]", "???: [✦]");
        screen.seconds(12);
        assertEquals(ghost, screen.card("dungeons.copilot"), "the way back, and nothing else");
        assertTrue(screen.card("dungeons.teammates").contains("Dead"), screen.cards.toString());
        screen.say(" ❣ You were revived by Player5!");
        screen.dead("Me", false);
        screen.tab(9, 24, 2, 1, "Water Board: [✦]", "???: [✦]");
        screen.seconds(10);
        if (mask) screen.say("Your Bonzo's Mask saved your life!");
        screen.seconds(20);
        if (rejoin) {
            screen.rejoin(40);
            screen.seconds(8);
            assertEquals("Solve Water Board +1", screen.card("dungeons.copilot"), "back in the same run");
        }
        screen.say("Player2 has obtained Blood Key!");
        screen.seconds(5);
        screen.say("The BLOOD DOOR has been opened!", "[BOSS] The Watcher: Oh.. hello?");
        screen.cleared(55);
        screen.tab(16, 50, 3, 1, "Water Board: [✔]", "Three Weirdos: [✦]");
        screen.seconds(22);
        screen.say("[BOSS] The Watcher: Let's see how you can handle this.");
        screen.seconds(8);
        screen.say("[BOSS] The Watcher: That will be enough for now.",
                "Mage Milestone ❷: You have dealt 750,000 Total Damage so far! 150s");
        screen.say(" ☠ Player3 was killed by Shadow Assassin and became a ghost.");
        screen.dead("Player3", true);
        screen.seconds(6);
        screen.say(" ❣ Player3 was revived by Player5!");
        screen.dead("Player3", false);
        screen.seconds(14);
        screen.say("PUZZLE FAIL! Player2 was fooled by Baxter! Yikes!");
        screen.tab(22, 70, 4, 1, "Water Board: [✔]", "Three Weirdos: [✖] (Player2)");
        screen.cleared(80);
        screen.seconds(20);
        screen.say("[BOSS] The Watcher: You have proven yourself. You may pass.");
        if (mimic) screen.say("Party > [MVP+] Player4: Mimic Killed!");
        screen.cleared(96);
        screen.tab(29, 100, 5, 1, "Water Board: [✔]", "Three Weirdos: [✖] (Player2)");
        screen.seconds(40);
        if (!rejoin) screen.say("Mage Milestone ❸: You have dealt 1,500,000 Total Damage so far! 250s");
        screen.cleared(100);
        screen.tab(30, 100, 5, 1, "Water Board: [✔]", "Three Weirdos: [✖] (Player2)");
        screen.seconds(20);
    }

    private static void bonzo(RunScreen screen) {
        screen.say("[BOSS] Bonzo: Gratz for making it this far, but I'm basically unbeatable.");
        screen.seconds(30);
        screen.say("[BOSS] Bonzo: Oh noes, you got me.. what ever will I do?!");
        screen.seconds(4);
        screen.say("[BOSS] Bonzo: Oh I'm dead!");
        screen.seconds(10);
        screen.rejoin(8);
        screen.seconds(7);
        assertTrue(screen.card("dungeons.copilot").contains("Kill Bonzo again"), "the fight goes on: " + screen.cards);
        screen.say("[BOSS] Bonzo: Alright, maybe I'm just weak after all..");
        screen.seconds(5);
        end(screen, "Bonzo");
    }

    private static void livid(RunScreen screen) {
        screen.say("[BOSS] Livid: Welcome, you've arrived right on time. I am Livid, the Master of Shadows.");
        screen.seconds(15);
        screen.say("[BOSS] Livid: Oh my shadows! Come forth!");
        screen.seconds(30);
        screen.say("[BOSS] Crimson Livid: Impossible! How did you figure out which one I was?!");
        screen.seconds(5);
        end(screen, "Livid");
    }

    private static void necron(RunScreen screen, boolean rejoin, boolean death) {
        screen.say("[BOSS] Maxor: WELL! WELL! WELL! LOOK WHO'S HERE!");
        screen.seconds(40);
        screen.say("[BOSS] Storm: Pathetic Maxor, just like expected.");
        screen.seconds(20);
        screen.say("[BOSS] Storm: ENERGY HEED MY CALL!");
        screen.seconds(20);
        screen.say("[BOSS] Storm: I should have known that I stood no chance.");
        screen.seconds(5);
        screen.say("[BOSS] Goldor: Who dares trespass into my domain?");
        screen.seconds(8);
        int[] terminals = {4, 5, 4, 4};
        for (int section = 0; section < 4; section++) {
            int all = terminals[section] + 3;
            if (section == 1 && rejoin) screen.rejoin(15);
            for (int i = 1; i <= all; i++) {
                String who = i % 3 == 0 ? "Me" : "Player4";
                screen.say(who + (i <= terminals[section] ? " activated a terminal! (" : i < all ? " activated a lever! ("
                        : " completed a device! (") + i + "/" + all + ")");
                screen.seconds(3);
            }
            // The terminals are counted again from the next task line; who did what before is gone.
            if (section == 1 && rejoin) {
                assertTrue(screen.card("dungeons.score").contains("Section 2/4  8/8"), screen.cards.toString());
            }
            if (section < 3) screen.say("The gate has been destroyed!");
            screen.seconds(3);
        }
        screen.say("The Core entrance is opening!");
        screen.seconds(25);
        screen.say("[BOSS] Necron: You went further than any human before, congratulations.");
        screen.seconds(5);
        screen.say("[BOSS] Necron: Finally, I heard so much about you. The Eye likes you very much.");
        screen.seconds(20);
        if (death) {
            screen.say(" ☠ You were crushed by Necron and became a ghost.");
            screen.dead("Me", true);
            screen.seconds(30);
            assertEquals("", screen.card("dungeons.copilot"), "nobody has a Revive Stone");
        } else {
            screen.seconds(30);
        }
        screen.say("[BOSS] Necron: All this, for nothing...");
        screen.seconds(3);
    }

    private static void dragons(RunScreen screen) {
        screen.seconds(10);
        screen.dead("Me", false);
        screen.say(" ❣ You were revived by Player5!", "Player2 picked the Corrupted Green Relic!",
                "Player3 picked the Corrupted Red Relic!", "Player4 picked the Corrupted Orange Relic!",
                "Player5 picked the Corrupted Purple Relic!");
        screen.seconds(4);
        screen.say("Me picked the Corrupted Blue Relic!");
        screen.seconds(2);
        assertFalse(screen.card("dungeons.copilot").contains("Take"), "the relic is taken");
        screen.seconds(20);
        for (String line : List.of("Oh, this one hurts!", "I have more of those.", "My soul is disposable.",
                "Oh, this one hurts!", "I have more of those.")) {
            screen.seconds(12);
            screen.say("[BOSS] Wither King: " + line);
        }
        screen.seconds(5);
        end(screen, "Maxor, Storm, Goldor, and Necron");
    }

    private static void end(RunScreen screen, String boss) {
        screen.say("                        ☠ Defeated " + boss + " in 08m 41s",
                "                         Team Score: 305 (S+)", "                   Total Damage as Mage: 3,234,567",
                "                              Secrets Found: 14");
        screen.seconds(30);
    }

    private static List<String> said(List<String> all, String feature) {
        return all.stream().filter(line -> line.startsWith(feature + " ")).toList();
    }

    private void side(int seconds, int cleared) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("12/24/26 m77CK"),
                GameText.of(" ⏣ The Catacombs (F7)"),
                GameText.of("Time Elapsed: " + String.format(Locale.ROOT, "%02dm %02ds", seconds / 60, seconds % 60)),
                GameText.of("Cleared: " + cleared + "% (100)"))));
    }

    private void run(int seconds, int cleared, int rooms, int secrets, int crypts, String puzzle, String... lines) {
        for (int i = 0; i < seconds; i++) {
            second++;
            now += 1000;
            side(second, cleared);
            game.ticks(20);
        }
        game.accept(new Facts.TabList(GameText.of(""), GameText.of(""), List.of(GameText.of("Team Deaths: 0"),
                GameText.of("Secrets Found: " + secrets / 2), GameText.of("Secrets Found: " + secrets + "%"),
                GameText.of("Completed Rooms: " + rooms), GameText.of("Crypts: " + crypts),
                GameText.of("Puzzles: (1)"), GameText.of(" Water Board: " + puzzle))));
        for (String line : lines) game.accept(chat(line));
        game.ticks(20);
    }
}
