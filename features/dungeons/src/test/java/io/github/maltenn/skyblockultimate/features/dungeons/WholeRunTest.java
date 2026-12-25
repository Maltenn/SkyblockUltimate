package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.DungeonsTest.chat;
import static org.junit.jupiter.api.Assertions.assertEquals;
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

/** One F7 run as the game sends it, every feature at its default, only real facts: what does the player get to read? */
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
