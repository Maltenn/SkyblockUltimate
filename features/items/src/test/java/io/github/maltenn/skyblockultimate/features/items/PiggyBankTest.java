package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.SackStock;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.world.EntityAttacked;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.PlayerVitals;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PiggyBankTest {
    private static final String CRACK = "You died and your piggy bank cracked!";
    private static final String BROKE = "You died, lost 50,000 coins and your piggy bank broke!";
    private ReplayHarness game;

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        warp("mini1A", "hub");
    }

    private void warp(String server, String mode) {
        game.warp(server, mode, "Apple", "00000000-0000-0000-0000-000000000001");
    }

    private void chat(String text) {
        game.accept(new Facts.Chat(GameText.of(text), false));
    }

    private List<String> lines() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
        return game.said().stream().filter(s -> s.contains("Piggy bank")).toList();
    }

    @Test
    void oncePerServerEvenAfterRejoining() {
        chat(CRACK);
        game.ticks(79);
        assertTrue(lines().isEmpty());
        game.ticks(2);
        assertTrue(lines().getFirst().contains("Piggy bank cracked · Enchanted Pork · /gfs enchanted_pork 8"));
        chat(BROKE);
        game.ticks(100);
        warp("mini1A", "hub");
        chat(CRACK);
        game.ticks(100);
        assertEquals(1, lines().size());
        warp("mini2B", "dynamic");
        chat(BROKE.replace("50,000", "50,000.25"));
        game.ticks(100);
        assertEquals(2, lines().size());
        assertTrue(lines().getLast().contains("broken"));
    }

    @Test
    void waitsAfterRespawnAndFurtherDamage() {
        chat(CRACK);
        game.ticks(50);
        chat(BROKE);
        game.accept(new Facts.Chat(GameText.of("0/100❤"), true));
        game.ticks(100);
        assertTrue(lines().isEmpty());
        game.accept(new Facts.Chat(GameText.of("100/100❤"), true));
        game.ticks(60);
        game.accept(new Facts.Chat(GameText.of("90/100❤"), true));
        game.ticks(60);
        assertTrue(lines().isEmpty());
        game.ticks(21);
        assertEquals(1, lines().size());
        assertTrue(lines().getFirst().contains("broken"));
    }

    @Test
    void ignoresQuotesRunsAndOldWorld() {
        chat("Party > Name: " + CRACK);
        chat("Name: " + BROKE);
        game.ticks(100);
        chat(CRACK);
        warp("mini2B", "dungeon");
        chat(BROKE);
        game.ticks(100);
        warp("mini3C", "kuudra");
        chat(CRACK);
        game.ticks(100);
        warp("mini4D", "hub");
        game.kernel().settings().set(Setting.toggle("items.piggy_bank.enabled", true), false);
        game.kernel().features().refresh();
        chat(CRACK);
        game.ticks(100);
        assertTrue(lines().isEmpty());
    }

    @Test
    void liveHealthAndAttacksDelayTheLine() {
        class Player implements PlayerPosition {
            int hp;
            @Override public boolean available() { return true; }
            @Override public Optional<Vec3> feet() { return Optional.empty(); }
            @Override public Optional<PlayerVitals> vitals() {
                return Optional.of(new PlayerVitals(hp, 20, 0, 300, 300, false));
            }
        }
        var player = new Player();
        game.services().setPlayerPosition(player);
        game.accept(new Facts.Chat(new GameText(CRACK, "§c" + CRACK), false));
        game.ticks(100);
        player.hp = 20;
        game.ticks(60);
        game.kernel().events().post(new EntityAttacked(1, new Vec3(2, 70, 5), 0));
        game.ticks(60);
        assertTrue(lines().isEmpty());
        game.ticks(20);
        assertEquals(1, lines().size());
    }

    private String sacks(long amount, boolean exact, long time) {
        var stock = new SackStock(List.of(new SackStock.Entry("Enchanted Pork", Optional.empty(), amount, exact, time)));
        return PiggyBank.pork(match -> false, stock, 100_000_000);
    }

    @Test
    void onlyRecentExactReadings() {
        assertEquals("8 Enchanted Pork in your sacks", sacks(12, true, 99_999_999));
        assertEquals("needs 8 Enchanted Pork", sacks(0, true, 99_999_999));
        assertEquals("Enchanted Pork", sacks(10, true, 0));
        assertEquals("Enchanted Pork", sacks(10, false, 99_999_999));
        assertEquals("Enchanted Pork", sacks(10, true, 100_000_001));
    }

    @Test
    void countsSplitStacks() {
        var stack = new SkyblockItem("ENCHANTED_PORK", Optional.empty(), "Enchanted Pork", List.of(), 4,
                Optional.empty(), "", false, Optional.empty(), 0, 0, false, Map.of(), Map.of(), List.of(),
                Optional.empty(), Map.of());
        assertEquals("8 Enchanted Pork in your inventory",
                PiggyBank.pork(match -> match.test(stack) || match.test(stack), null, 0));
    }
}
