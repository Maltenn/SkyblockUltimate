package io.github.maltenn.skyblockultimate.core.alert;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ToldInChatTest {
    private long now;
    private final ToldInChat told = new ToldInChat(() -> now);

    @Test
    void theHeadingDecidesWhetherChatSaidItAlready() {
        told.server("Your Booster Cookie runs out soon!");
        assertFalse(told.news("items.cookie_bits", "Booster Cookie · ends in 6 hours"));
        assertTrue(told.news("mining.forge", "Forge ready · Cookie"), "one word of the detail is not the news");
        now += 2_000_000_000L;
        assertTrue(told.news("items.cookie_bits", "Booster Cookie low · ends in 6 hours"), "after a moment one word more is news");
    }

    @Test
    void aReminderThatWaitedIsNotSaidUnderTheSameWords() {
        told.server("   » Talk to Maddox to claim your Zombie Slayer XP!");
        now += 4_000_000_000L;
        assertFalse(told.news("combat.slayer_rewards", "Talk to Maddox · no slayer quest"));
        now += 3_000_000_000L;
        assertTrue(told.news("combat.slayer_rewards", "Talk to Maddox · no slayer quest"), "that line is long gone");
    }

    @Test
    void whatAnotherPlayerWroteCountsOnlyForNewsOfThatLine() {
        told.server("Party > [MVP+] Ash: x: 78, y: 72, z: 90 | Minos Inquisitor spawned!");
        assertFalse(told.news("world.diana_share", "Inquisitor from Ash"));
        told.server("[88] Melon: who can talk to maddox");
        now += 4_000_000_000L;
        assertTrue(told.news("combat.slayer_rewards", "Talk to Maddox · no slayer quest"));
    }

    @Test
    void aFeaturesOwnLineCountsForItAlone() {
        told.own("garden.pests", "Pests spawned in plot 4");
        assertFalse(told.news("garden.pests", "Pests · plot 4"));
        assertTrue(told.news("garden.visitors", "Pests · plot 4"));
    }

    @Test
    void aCountThatGoesOnFallingIsToldOnce() {
        assertTrue(told.news("fishing.bait", "Bait low · 20 left"));
        now += 1_000_000_000L;
        assertFalse(told.news("fishing.bait", "Bait low · 19 left"));
        now += 6_000_000_000L;
        assertTrue(told.news("fishing.bait", "Bait low · 10 left"));
    }
}
