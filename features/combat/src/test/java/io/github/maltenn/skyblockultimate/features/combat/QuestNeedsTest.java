package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.features.combat.QuestNeeds.Now;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class QuestNeedsTest {
    private static SkyblockItem item(String id, Map<String, Integer> enchantments) {
        return new SkyblockItem(id, Optional.empty(), id, List.of(), 1, Optional.empty(), "", false, Optional.empty(), 0, 0,
                false, enchantments, Map.of(), List.of(), Optional.empty(), Map.of());
    }

    private static InventorySnapshot bag(SkyblockItem... items) {
        var slots = new HashMap<Integer, SkyblockItem>();
        for (var item : items) slots.put(slots.size(), item);
        return new InventorySnapshot(slots);
    }

    private static Now with(InventorySnapshot bag, Long mana, String bait, String window, String time, String boss) {
        return new Now(bag, false, mana, bait, window, 90L, time, b -> boss, b -> 40L, 12_400d);
    }

    private static String steps(String name, Now now) {
        var category = FactionQuest.classify(name, true);
        var text = new StringBuilder();
        for (var step : QuestNeeds.of(new FactionQuest(category, name, 1, 0, FactionQuest.State.TODO), now))
            text.append(step.state()).append(' ').append(step.text()).append('\n');
        return text.toString();
    }

    @Test
    void whatAFishNeeds() {
        var rod = bag(item("INFERNO_ROD", Map.of()));
        assertEquals("TODO Bring a lava rod\nTODO Have 1,200 mana · you have 850\n", steps("Mana Ray", with(bag(), 850L, "", "", "", "")));
        assertEquals("DONE Enough mana\n", steps("Mana Ray", with(rod, 1200L, "", "", "", "")));
        assertEquals("TODO Use Corrupted Bait\n", steps("Obfuscated-1", with(rod, null, "Fish Bait", "", "", "")));
        assertEquals("DONE The right bait is on\n", steps("Obfuscated-1", with(rod, null, "Corrupted Bait", "", "", "")));
        assertEquals("DONE The right bait is on\n", steps("Obfuscated-2", with(rod, null, "Obfuscated Fish 1 Bronze", "", "", "")));
        assertEquals("TODO Use an Obfuscated-2 as bait\n", steps("Obfuscated-3", with(rod, null, "Obfuscated Fish 1 Bronze", "", "", "")));
        assertEquals("TIP Use Corrupted Bait\n", steps("Obfuscated-1", with(rod, null, "", "", "", "")), "nobody knows");
        assertEquals("TODO Use a Starter Lava Rod\n", steps("Vanille", with(rod, null, "", "", "", "")));
        assertEquals("TODO Starter Lava Rod without enchantments\n",
                steps("Vanille", with(bag(item("STARTER_LAVA_ROD", Map.of("lure", 1))), null, "", "", "", "")));
        assertEquals("DONE Use your Starter Lava Rod\n",
                steps("Vanille", with(bag(item("STARTER_LAVA_ROD", Map.of())), null, "", "", "", "")));
        assertTrue(steps("Gusher", with(rod, null, "", "waiting", "", "")).startsWith("LATER Wait for the right time"));
        assertTrue(steps("Gusher", with(rod, null, "", "open", "", "")).startsWith("DONE The time is right"));
        assertEquals("TIP 10 to 15 min after an eruption\n", steps("Gusher", Now.UNKNOWN));
        assertEquals("", steps("Blobfish", with(rod, null, "", "", "", "")));
    }

    @Test
    void whatTheOthersNeed() {
        assertEquals("LATER Blazes come from 5pm to 9am\nTIP Or buy 1 for 12.4k coins\n",
                steps("Blaze Ashes", with(null, null, "", "", "12:10pm", "")));
        for (String night : List.of("5:00pm", "12:10am", "8:50am"))
            assertEquals("TIP Or buy 1 for 12.4k coins\n", steps("Blaze Ashes", with(null, null, "", "", night, "")), night);
        assertTrue(steps("Ashfang", with(null, null, "", "", "", "waiting")).startsWith("LATER Back in about 40s"));
        assertTrue(steps("Ashfang", with(null, null, "", "", "", "alive")).startsWith("DONE Alive now"));
        assertEquals("TODO Take off your armor\nTIP Talk to Master Tao, pick Force\nTIP Reach 800 points\n",
                steps("Force Rank A", new Now(null, true, null, "", "", null, "", b -> "", b -> null, null)));
        assertEquals("TIP Talk to Master Tao, pick Mastery\nTIP Fight without armor\n", steps("Mastery Rank F", Now.UNKNOWN));
        assertTrue(steps("Kill Kuudra Hot Tier", Now.UNKNOWN).contains("A higher tier counts too"));
        assertFalse(steps("Kill Kuudra Infernal Tier", Now.UNKNOWN).contains("higher"));
        assertFalse(steps("Rescue Mission", Now.UNKNOWN).isEmpty());
    }
}
