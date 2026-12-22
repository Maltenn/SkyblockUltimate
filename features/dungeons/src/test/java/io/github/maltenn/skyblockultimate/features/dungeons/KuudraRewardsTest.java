package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class KuudraRewardsTest {
    @Test
    void tiesLossesUnknownsRepricingAndMenuChanges(@TempDir Path folder) {
        var prices = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                new GeneratedModule().modules().getFirst()).prices();
        prices.name("REWARD", "Reward").lowestBin("REWARD", 500).npc("REWARD", 100);
        var rewards = new KuudraRewards(prices);
        var one = List.of("Contents", "Reward", "", "550 Coins");
        var two = List.of("Contents", "Reward x2", "", "1,050 Coins");
        var partial = List.of("Contents", "Unknown", "", "FREE");
        var first = new MenuItem(1, "chest", Optional.empty(), 1, "Gold", one);
        var menu = new Menu("kuudra_rewards", "", Optional.empty(), 54, List.of(first,
                new MenuItem(2, "chest", Optional.empty(), 1, "Wood", two),
                new MenuItem(3, "chest", Optional.empty(), 1, "Stone", partial)));
        assertTrue(rewards.mark(one, menu).orElseThrow().highlight().isPresent());
        assertTrue(rewards.mark(two, menu).orElseThrow().highlight().isPresent());
        assertTrue(rewards.mark(partial, menu).orElseThrow().highlight().isEmpty());
        prices.valuation(Valuation.NPC);
        assertTrue(rewards.mark(two, menu).orElseThrow().highlight().isEmpty());
        prices.npc("REWARD", 600);
        rewards.clear();
        assertTrue(rewards.mark(one, menu).orElseThrow().highlight().isEmpty());
        var smaller = new Menu(menu.type(), menu.title(), menu.titleDetail(), 54, List.of(first));
        assertTrue(rewards.mark(one, smaller).orElseThrow().highlight().isPresent());
    }
}
