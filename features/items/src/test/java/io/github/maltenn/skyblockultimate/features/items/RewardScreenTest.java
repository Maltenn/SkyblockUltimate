package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import org.junit.jupiter.api.Test;
import io.github.maltenn.skyblockultimate.api.skyblock.*;

class RewardScreenTest {
    private Menu menu(int slot, String name, List<String> lore) {
        return new Menu("unknown", "Experiment Over", Optional.empty(), 54,
                List.of(new MenuItem(slot, "book", Optional.empty(), 1, name, lore)));
    }

    @Test void slotsAndBoundaries() {
        var lore = new ArrayList<>(List.of("Stakes: Metaphysical", "Rewards:"));
        lore.addAll(ExperimentPatterns.REWARD.examples());
        lore.addAll(List.of("+3 Superpairs clicks", "Click to claim rewards!", " + Smite VII"));
        var read = RewardScreen.read(menu(13, "Superpairs", lore)).orElseThrow();
        assertEquals(ExperimentTask.SUPERPAIRS, read.task());
        assertEquals(SuperpairsTier.METAPHYSICAL, read.tier());
        assertEquals(8, read.rewards().size());
        assertEquals(ExperimentTask.CHRONOMATRON, RewardScreen.read(menu(11, "Chronomatron", lore)).orElseThrow().task());
        assertTrue(RewardScreen.read(menu(7, "Ultrasequencer", lore)).isPresent());
        lore.remove("Rewards:");
        assertTrue(RewardScreen.read(menu(13, "Superpairs", lore)).isEmpty());
    }

    @Test void fallback() {
        var read = RewardScreen.fromChat(ExperimentTask.SUPERPAIRS, List.of("149k Enchanting Exp", "Caster V"));
        assertEquals(List.of(new RewardLine.Xp(149000, ""), new RewardLine.Book("Caster", 5, "Caster V")), read.rewards());
    }
}
