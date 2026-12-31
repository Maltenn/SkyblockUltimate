package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.setting.Setting;

class McGrubberTest extends VerminReplay {
    @Test
    void recordedConsumablesPage() {
        profile(1);
        location("hub");
        menu("Tasks ➜ Consumables", "MCGRUBBER_BURGER", "XP Task", "", "Gain +5 XP by eating a McGrubber's",
                "Burger!", "(Caps at 5 burgers!)", "", "Total Progress: 0%", "                          0/25 XP", "",
                "This task is worth 0% of your Total", "SkyBlock XP!", "", "This task can be completed 5 times!");
        assertEquals(0L, get(McGrubber.STACKS));
        assertEquals(5L, get(McGrubber.LEFT));
    }

    @Test
    void menuInHubAndProfileSwitch() {
        profile(1);
        location("hub");
        assertFalse(harness.hud().widgets().contains(Id.of("world.mcgrubber")));
        menu("Miscellaneous ➜ Consumable Items", "MCGRUBBER_BURGER", "Total Progress: 60%");
        assertEquals(3L, get(McGrubber.STACKS));
        assertEquals(2L, get(McGrubber.LEFT));
        assertEquals(36L, get(McGrubber.SECONDS));
        assertEquals(15L, get(McGrubber.MOTES));
        profile(2);
        assertTrue(harness.session().values().get(McGrubber.STACKS).isEmpty());
        chat("You have 1 Grubber Stack");
        assertEquals(1L, get(McGrubber.STACKS));
        profile(1);
        chat("You have 5 Grubber Stacks");
        assertEquals(3L, get(McGrubber.STACKS));
    }

    @Test
    void learnedBonusChatAndOverride() {
        assertTrue(harness.hud().widgets().contains(Id.of("world.mcgrubber")));
        settings.set(RiftMotes.BONUS_PERCENT, 15.0);
        assertEquals(3L, get(McGrubber.STACKS));
        var changes = listen("world.mcgrubber_changed");
        chat("You have 4 Grubber Stacks");
        assertEquals(3L, changes.getFirst().get("previous"));
        assertEquals("CHAT", changes.getFirst().get("source"));
        settings.set(RiftMotes.BONUS_PERCENT, 5.0);
        assertEquals(4L, get(McGrubber.STACKS));
        settings.set(McGrubber.OVERRIDE, 0L);
        menu("Miscellaneous > Consumable Items", "MCGRUBBER_BURGER", "Total Progress: 100%");
        assertEquals(0L, get(McGrubber.STACKS));
        settings.set(McGrubber.OVERRIDE, -1L);
        assertEquals(4L, get(McGrubber.STACKS));
        settings.set(Setting.toggle("world.mcgrubber.enabled", true), false);
        harness.kernel().features().refresh();
        assertTrue(harness.session().values().get(McGrubber.STACKS).isEmpty());
    }

    @Test
    void theFirstOrbTellsTheBurgers() {
        chat("ORB! Picked up +105 Motes!");
        assertTrue(harness.session().values().get(McGrubber.STACKS).isEmpty(), "no time, so another kind of orb");
        chat("ORB! Picked up +105 Motes, recovered +2ф Rift Time!");
        assertEquals(2L, get(McGrubber.STACKS));
        chat("You have 3 Grubber Stacks");
        assertEquals(3L, get(McGrubber.STACKS));
    }

    @Test
    void orbIsEvidenceOnly() {
        chat("You have 3 Grubber Stacks");
        chat("ORB! Picked up +10 Motes!");
        chat("ORB! Picked up +25 Motes, recovered +2ф Rift Time!");
        var tracker = harness.services().trackers().tracker(Id.of("world_mcgrubber"));
        assertEquals("25@3", tracker.label("orb_seen").orElseThrow());
        assertEquals(3L, get(McGrubber.STACKS));
    }
}
