package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.skyblock.ChatReceived;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.BlockMined;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class OreProfitTest {
    private static final String PROFILE = "00000000-0000-0000-0000-000000000001";
    private Instant now = Instant.EPOCH;
    private ReplayHarness game;
    private Tracker tracker;

    @BeforeEach void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> now,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.warp("mini1", "mining_3", "Apple", PROFILE);
        tracker = game.services().trackers().tracker(Id.of("mining_ore"));
        now = now.plusSeconds(60);
    }

    @AfterEach void healthy() {
        assertEquals(List.of(), game.errors());
    }

    private void mine(String block) {
        game.kernel().events().post(new BlockMined("minecraft:" + block, new Vec3(1, 2, 3), now.toEpochMilli()));
    }

    private void inventory(String id, int count) {
        var slots = new HashMap<Integer, SkyblockItem>();
        for (int i = 0; count > 0 && i < 36; i++, count -= 64) {
            slots.put(i, new SkyblockItem(id, Optional.empty(), "", List.of(), Math.min(count, 64), Optional.empty(),
                    "", false, Optional.empty(), 0, 0, false, Map.of(), Map.of(), List.of(), Optional.empty(), Map.of()));
        }
        game.kernel().events().post(new InventorySnapshot(slots));
    }

    private void sack(String... lines) {
        game.kernel().events().post(new ChatReceived("[Sacks] +12 items. (Last 30s.)", List.of(lines)));
    }

    private void chat(String line) {
        game.accept(new Facts.Chat(GameText.of(line), false));
    }

    @Test void rawAndCompactedForms() {
        for (Ore ore : Ore.ALL) {
            assertEquals(new Ore.Form(ore, 1), Ore.find(ore.label));
            assertEquals(Ore.find(ore.raw), Ore.find(ore.label));
            assertEquals(new Ore.Form(ore, ore == Ore.HARD_STONE ? 576 : 160), Ore.find("Enchanted " + ore.label));
            assertEquals(Ore.find(ore.enchanted), Ore.find("Enchanted " + ore.label));
        }
        assertEquals(331776, Ore.find("CONCENTRATED_STONE").units());
        assertEquals(new Ore.Form(Ore.REDSTONE, 1), Ore.find("Redstone Dust"));
        assertEquals(new Ore.Form(Ore.REDSTONE, 160), Ore.find("Enchanted Redstone Dust"));
        assertEquals(new Ore.Form(Ore.LAPIS, 25600), Ore.find("Enchanted Lapis Lazuli Block"));
        assertEquals(25600, Ore.find("Enchanted Gold Block").units());
    }

    @Test void everyMinedOreAcceptsRawAndEnchantedSackRows() {
        var blocks = Map.ofEntries(
                Map.entry(Ore.MITHRIL, "cyan_terracotta"), Map.entry(Ore.TITANIUM, "polished_diorite"),
                Map.entry(Ore.GLACITE, "packed_ice"), Map.entry(Ore.TUNGSTEN, "clay"),
                Map.entry(Ore.HARD_STONE, "stone"), Map.entry(Ore.GOLD, "gold_block"),
                Map.entry(Ore.IRON, "iron_ore"), Map.entry(Ore.COAL, "coal_ore"),
                Map.entry(Ore.COBBLESTONE, "cobblestone"), Map.entry(Ore.EMERALD, "emerald_ore"),
                Map.entry(Ore.ICE, "ice"), Map.entry(Ore.DIAMOND, "diamond_ore"),
                Map.entry(Ore.LAPIS, "lapis_ore"), Map.entry(Ore.REDSTONE, "redstone_ore"),
                Map.entry(Ore.QUARTZ, "nether_quartz_ore"), Map.entry(Ore.OBSIDIAN, "obsidian"));
        for (var entry : blocks.entrySet()) {
            Ore ore = entry.getKey();
            mine(entry.getValue());
            sack("+7 " + ore.label + " (Mining Sack, Mining Sack)",
                    "+1 Enchanted " + ore.label + " (Enchanted Mining Sack)");
            assertEquals(7 + ore.ratio, tracker.session(ore.counter), ore.label);
        }
        game.warp("mini2", "mineshaft", "Apple", PROFILE);
        now = now.plusSeconds(40);
        mine("terracotta");
        sack("+7 Umber (Mining Sack)", "+1 Enchanted Umber (Enchanted Mining Sack)");
        assertEquals(167, tracker.session("umber"));
    }

    @Test void sackCompactionPricesEachGainOnce() {
        game.prices().bazaar("MITHRIL_ORE", 2, 1).bazaar("ENCHANTED_MITHRIL", 640, 480);
        mine("prismarine");
        sack("+20 Mithril (Mining Sack)\n-160 Mithril (Mining Sack)", "+1 Enchanted Mithril (Enchanted Mining Sack)");
        assertEquals(60, tracker.session("coins"));
        sack("-160 Mithril (Mining Sack)", "+1 Enchanted Mithril (Enchanted Mining Sack)");
        sack("-20 Mithril (Mining Sack)");
        assertEquals(20, tracker.session("units"));
        now = now.plusSeconds(30);
        game.prices().bazaar("ENCHANTED_MITHRIL", 960, 800);
        mine("gray_wool");
        sack("+1 Enchanted Mithril (Enchanted Mining Sack)");
        assertEquals(180, tracker.session("mithril"));
        assertEquals(860, tracker.session("coins"));
        var values = game.kernel().services().get(Values.class);
        assertEquals("Mithril", values.get(OreProfit.TOP).orElseThrow());
        assertEquals(860L, values.get(OreProfit.COINS).orElseThrow());
        assertEquals(103200L, values.get(OreProfit.RATE).orElseThrow());
        tracker.resetSession();
        assertEquals(0L, values.get(OreProfit.COINS).orElseThrow());
    }

    @Test void ironmanFullInventoryAndTransfers() {
        game.prices().npc("TITANIUM_ORE", 7).bazaar("TITANIUM_ORE", 100, 90);
        game.prices().valuation(Valuation.NPC);
        inventory("TITANIUM_ORE", 2300);
        mine("polished_diorite");
        inventory("TITANIUM_ORE", 2304);
        inventory("TITANIUM_ORE", 2300);
        inventory("TITANIUM_ORE", 2304);
        inventory("", 0);
        sack("+2,304 Titanium (Mining Sack)");
        assertEquals(4, tracker.session("units"));
        assertEquals(28, tracker.session("coins"));
    }

    @Test void oldInventoryCompactsAndWithdrawalsDoNotEarn() {
        inventory("MITHRIL_ORE", 160);
        mine("prismarine");
        inventory("ENCHANTED_MITHRIL", 1);
        sack("-64 Mithril (Mining Sack)");
        inventory("MITHRIL_ORE", 224);
        assertEquals(0, tracker.session("units"));
    }

    @Test void rewardsAreHeldForTheWholeSummary() {
        game.warp("mini2", "mineshaft", "Apple", PROFILE);
        now = now.plusSeconds(40);
        for (int delay : List.of(5, 30)) {
            mine("terracotta");
            chat("  UMBER CORPSE LOOT! ");
            chat("    Enchanted Umber x2");
            now = now.plusSeconds(delay);
            sack("+2 Enchanted Umber (Enchanted Mining Sack)", "+7 Umber (Mining Sack)");
        }
        assertEquals(14, tracker.session("umber"));
        for (String header : List.of("  CHEST LOCKPICKED ", "  EXCAVATION COMPLETE", "  CRYSTAL NUCLEUS LOOT BUNDLE")) {
            mine("terracotta");
            chat(header);
            chat("    Umber x24");
            sack("+24 Umber (Mining Sack)");
        }
        assertEquals(14, tracker.session("units"));
    }

    @Test void inventoryBeforeWithdrawalAndLootUsesTheOriginalQuote() {
        game.prices().npc("MITHRIL_ORE", 5);
        inventory("", 0);
        mine("prismarine");
        inventory("MITHRIL_ORE", 3);
        inventory("MITHRIL_ORE", 67);
        game.prices().npc("MITHRIL_ORE", 9);
        now = now.plusSeconds(30);
        sack("-64 Mithril (Mining Sack)");
        mine("prismarine");
        inventory("MITHRIL_ORE", 77);
        chat("  CHEST LOCKPICKED ");
        chat("    Mithril x10");
        assertEquals(3, tracker.session("units"));
        assertEquals(15, tracker.session("coins"));
    }

    @Test void menuClaimsNeverEarn() {
        inventory("", 0);
        int held = 0;
        for (String title : List.of("Bazaar", "The Forge", "Mining Sack")) {
            mine("prismarine");
            game.accept(new Facts.MenuOpened(1, GameText.of(title), 54));
            game.accept(new Facts.MenuClosed(1));
            inventory("MITHRIL_ORE", ++held);
            now = now.plusSeconds(30);
            sack("+30 Mithril (Mining Sack)");
            now = now.plusSeconds(10);
        }
        assertEquals(0, tracker.session("units"));
    }

    @Test void pauseMissingPricesWarpAndProfile() {
        inventory("", 0);
        game.services().trackers().setPaused(true);
        mine("gray_wool");
        inventory("MITHRIL_ORE", 5);
        sack("+30 Mithril (Mining Sack)");
        game.services().trackers().setPaused(false);
        mine("gray_wool");
        inventory("MITHRIL_ORE", 7);
        assertEquals(2, tracker.session("units"));
        assertEquals(0, tracker.session("coins"));
        game.warp("mini2", "dynamic", "Apple", PROFILE);
        game.warp("mini3", "mining_3", "Apple", PROFILE);
        mine("gray_wool");
        inventory("MITHRIL_ORE", 60);
        sack("+1,000 Mithril (Mining Sack)");
        assertEquals(2, tracker.session("units"));
        chat("Profile ID: 00000000-0000-0000-0000-000000000002");
        inventory("MITHRIL_ORE", 64);
        assertEquals(0, tracker.session("units"));
    }
}
