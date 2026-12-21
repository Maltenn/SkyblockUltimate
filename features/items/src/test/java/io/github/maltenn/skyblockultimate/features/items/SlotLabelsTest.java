package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.SlotText.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.setting.SettingsStore;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class SlotLabelsTest {
    private SettingsStore settings;

    @BeforeEach
    void setup() {
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        settings = new SettingsStore(thread);
    }

    static SkyblockItem item(String data, String name, String... lore) {
        return ItemReader.read(ItemReader.parseJson(data), name, List.of(lore), 1).orElseThrow();
    }

    private static SkyblockItem stack(String id, String... lore) {
        return item("{\"id\":\"" + id + "\"}", id, lore);
    }

    private void check(Setting<Boolean> toggle, SkyblockItem item, String label, int colour) {
        assertEquals(Optional.of(SlotDecoration.text(label, colour)), SlotLabels.item(item, settings), item.name());
        settings.set(toggle, false);
        empty(item);
        settings.reset(toggle);
    }

    private void empty(SkyblockItem item) {
        assertTrue(SlotLabels.item(item, settings).isEmpty(), item.name());
    }

    @Test
    void tiersAndPotionBands() {
        check(MASTER_STAR, stack("FIRST_MASTER_STAR"), "1", RED);
        check(MASTER_STAR, stack("FIFTH_MASTER_STAR"), "5", RED);
        check(MASTER_SKULL, stack("MASTER_SKULL_TIER_7"), "7", AQUA);
        String data = "{\"id\":\"KEY\"}";
        check(KUUDRA_KEY, item(data, "Kuudra Key"), "1", WHITE);
        check(KUUDRA_KEY, item(data, "Basic Kuudra Key"), "1", WHITE);
        check(KUUDRA_KEY, item(data, "Hot Kuudra Key"), "2", AQUA);
        check(KUUDRA_KEY, item(data, "Burning Kuudra Key"), "3", GREEN);
        check(KUUDRA_KEY, item(data, "Fiery Kuudra Key"), "4", GOLD);
        check(KUUDRA_KEY, item(data, "Infernal Kuudra Key"), "5", RED);
        empty(item(data, "Cold Kuudra Key"));
        check(DUNGEON_POTION, item(data, "Dungeon II Potion"), "2", WHITE);
        check(DUNGEON_POTION, item(data, "Dungeon III Potion"), "3", AQUA);
        check(DUNGEON_POTION, item(data, "Dungeon VI Potion"), "6", GOLD);
        empty(item(data, "Dungeon VIII Potion"));
    }

    @Test
    void capAndDistancePreferDataAndFallBackToLore() {
        var boots = item("{\"id\":\"RANCHERS_BOOTS\",\"ranchers_speed\":410}", "Boots", "Current Speed Cap: 300");
        check(RANCHERS_SPEED, boots, "410", RED);
        check(RANCHERS_SPEED, stack("RANCHERS_BOOTS", "Speed: +50", "Current Speed Cap: 399"), "399", GREEN);
        settings.set(RANCHERS_CAP, 410L);
        check(RANCHERS_SPEED, boots, "410", GREEN);
        check(RANCHERS_SPEED, stack("RANCHERS_BOOTS", "Current Speed Cap: 1000"), "1k", RED);
        check(PREHISTORIC_EGG, item("{\"id\":\"PREHISTORIC_EGG\",\"blocks_walked\":4200}", "Egg"), "4.2k", WHITE);
        check(PREHISTORIC_EGG, stack("PREHISTORIC_EGG", "Blocks Walked: 12,000"), "12k", WHITE);
        empty(stack("RANCHERS_BOOTS"));
        empty(stack("RANCHERS_BOOTS", "Speed: +50"));
        empty(stack("PREHISTORIC_EGG"));
    }

    @Test
    void bonusesHarvestsAndOwnedVacuums() {
        check(EVOLVING, stack("DISCRITE", "Current Bonus: +12.5\ue010 Health"), "12.5", GREEN);
        check(EVOLVING, stack("DARK_CACAO_TRUFFLE", "Current Bonus: +14\ue051 Cocoa Beans Fortune"), "14", GREEN);
        check(EVOLVING, stack("ROSEWATER_FLASK", "Current Bonus: +2 Growth Stages"), "2", GREEN);
        empty(stack("NEW_ITEM", "Current Bonus: +12"));
        for (int n = 0; n <= 4; n++) {
            check(LARVA_HOOK, stack("LARVA_HOOK", "You may harvest " + n + " larvas per hook."), "" + n, n < 2 ? RED : n < 4 ? GOLD : GREEN);
        }
        check(VACUUM_PESTS, stack("TURBO_VACUUM", "Pests in Bag: 39"), "39", WHITE);
        check(VACUUM_PESTS, stack("HOOVERIUS", "Pests Stored: 40"), "40+", GOLD);
        check(VACUUM_PESTS, stack("VACUUM", "Pests Stored: 1,200"), "1.2k", GOLD);
        empty(stack("VACUUM", "Seller: Pat", "Pests Stored: 40"));
        empty(stack("VACUUM", "Pests Stored: 1", "Trading with: Pat"));
    }

    @Test
    void malformedOrHugeNumbers() {
        String huge = "9".repeat(5000);
        empty(stack("MASTER_SKULL_TIER_" + huge));
        empty(stack("MASTER_SKULL_TIER_X"));
        empty(stack("MOBY_DUCK", "Current Bonus: +..%", "Current Bonus: " + huge));
        empty(stack("VACUUM", "Pests: 1,,2"));
        empty(stack("LARVA_HOOK", "You may harvest " + huge + " larvas per hook."));
        empty(item("{\"id\":\"PREHISTORIC_EGG\",\"blocks_walked\":-22}", "Egg"));
    }

    @Test
    void liveItemVariants() {
        check(RANCHERS_SPEED, stack("RANCHERS_BOOTS", "Current Speed Cap: 400 500"), "500", RED);
        check(EVOLVING, stack("TRAINING_WEIGHTS", "Time Held: 0 Minutes", "Strength Gain: +12\ue00d"), "12", GREEN);
        check(EVOLVING, stack("BOTTLE_OF_JYRRE", "Intelligence Bonus: 7"), "7", GREEN);
        check(EVOLVING, stack("MOBY_DUCK", "Current Bonus: +30\u262f Fishing Wisdom"), "30", GREEN);
        check(VACUUM_PESTS, stack("VACUUM", "Vacuum Bag: 1 Pest"), "1", WHITE);
        check(VACUUM_PESTS, stack("VACUUM", "Vacuum Bag: 444 Pests"), "40+", GOLD);
        empty(stack("VACUUM", "Click to trade!", "Vacuum Bag: 1,652 Pests"));
    }
}
