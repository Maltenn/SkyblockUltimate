package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.MenuClick;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class NpcHistoryTest {
    private static final String ONE = "00000000-0000-0000-0000-000000000001";
    private static final String TWO = "00000000-0000-0000-0000-000000000002";
    private Instant now = Instant.ofEpochSecond(1_800_000_000L);
    private ReplayHarness game;

    @BeforeEach void start(@TempDir Path folder) {
        var module = new GeneratedModule().modules().iterator().next();
        var features = module.features().stream().filter(f -> f.id().value().equals("items.npc_history")).toList();
        game = ReplayHarness.withServices(folder, () -> now, new ModuleDescriptor(module.id(), module.dependsOn(), features));
        game.warp("mini1", "hub", "Apple", ONE);
    }

    @AfterEach void healthy() { assertEquals(List.of(), game.errors()); }

    private void chat(String line) { game.accept(new Facts.Chat(GameText.of(line), false)); }

    private static SlotItem offer(int slot, String name, int count, String... costs) {
        var lore = new ArrayList<GameText>();
        lore.add(GameText.of("Cost"));
        for (String cost : costs) lore.add(GameText.of(cost));
        lore.add(GameText.of(""));
        lore.add(GameText.of("Click to trade!"));
        return new SlotItem(slot, "minecraft:paper", null, count, GameText.of(name), lore);
    }

    private void shop(SlotItem... offers) {
        game.accept(new Facts.MenuOpened(1, GameText.of("Fear Mongerer"), 54));
        game.accept(new Facts.MenuContents(1, List.of(offers)));
    }

    private void click(int slot) {
        game.kernel().events().post(new MenuClick(slot, 0, now.toEpochMilli()));
    }

    private void later(long seconds) {
        now = now.plusSeconds(seconds);
        game.ticks(1);
    }

    /** The lines the command prints, or its one answer. */
    private List<String> shops(String input) {
        game.forgetWhatWasSaid();
        String answer = game.services().modCommands().run(("shops " + input).strip()).text();
        return answer.isEmpty() ? game.alerts().stream().filter(line -> line.contains(" \u00B7 "))
                .map(line -> line.substring(line.indexOf("[SBU] ") + 6)).toList() : List.of(answer);
    }

    @Test void theCostComesFromTheClickedSlot() {
        assertEquals(List.of("No trades at NPC shops yet"), shops(""));
        shop(offer(10, "Candy Ring", 1, "Green Candy x80", "5,000 Coins"), offer(11, "Treasure Bait", 16, "320 Coins"));
        click(10);
        click(11);
        chat("You bought Candy Ring!");
        chat("You bought Candy Ring!");
        chat("You bought Treasure Bait x32!");
        later(120);
        chat("You sold Lily Pad x64 for 640 Coins!");
        chat("You bought back Lily Pad x64 for 640 Coins!");
        assertEquals(List.of("Bought back 64\u00D7 Lily Pad \u00B7 640 coins \u00B7 just now",
                "Sold 64\u00D7 Lily Pad \u00B7 640 coins \u00B7 just now",
                "Bought 32\u00D7 Treasure Bait \u00B7 640 coins \u00B7 2m ago",
                "Bought 2\u00D7 Candy Ring \u00B7 160\u00D7 Green Candy + 10k coins \u00B7 2m ago"), shops(""));
        assertEquals(1, shops("bait").size());
        assertEquals(List.of("No trades with \"hyperion\""), shops("hyperion"));
        assertEquals(List.of("Shop history cleared"), shops("clear"));
        assertEquals(List.of("No trades at NPC shops yet"), shops(""));
    }

    @Test void aLateLineOrAnotherItemHasNoCost() {
        shop(offer(10, "Candy Ring", 1, "Green Candy x80"));
        click(10);
        chat("You bought Mechamind Chip!");
        later(30);
        chat("You bought Candy Ring!");
        chat("You bought Casanova for 970,000 Coins!");
        assertEquals(List.of("Bought Casanova \u00B7 970k coins \u00B7 just now",
                "Bought Candy Ring \u00B7 cost not read \u00B7 just now",
                "Bought Mechamind Chip \u00B7 cost not read \u00B7 just now"), shops(""));
    }

    @Test void eachProfileHasItsOwnAndAWarpKeepsIt() {
        chat("You sold Lily Pad x1 for 10 Coins!");
        game.warp("mini2", "hub", "Banana", TWO);
        assertEquals(List.of("No trades at NPC shops yet"), shops(""));
        chat("You sold Oak Log x2 for 4 Coins!");
        game.warp("mini3", "garden", "Apple", ONE);
        assertEquals(List.of("Sold Lily Pad \u00B7 10 coins \u00B7 just now"), shops(""));
        game.kernel().services().get(Trackers.class).setPaused(true);
        chat("You sold Lily Pad x1 for 10 Coins!");
        assertEquals(List.of("Sold Lily Pad \u00B7 10 coins \u00B7 just now"), shops(""), "paused");
    }

    @Test void theListIsShortAndSurvivesDamage() {
        var trades = new NpcTrades();
        for (int i = 0; i < 40; i++) {
            trades.add(new NpcTrades.Trade(NpcTrades.Kind.BOUGHT, "Item " + i, 1, 0, Map.of("Bat Talisman", 2L), true, i));
        }
        assertEquals(NpcTrades.LIMIT, trades.all().size());
        assertEquals(trades.all(), NpcTrades.decode(trades.encode()).all());
        assertEquals(1, NpcTrades.decode("nonsense\nSOLD\tA\t-1\t2\ttrue\t3\nSOLD\tA\t1\t2\ttrue\t3").all().size());
    }
}
