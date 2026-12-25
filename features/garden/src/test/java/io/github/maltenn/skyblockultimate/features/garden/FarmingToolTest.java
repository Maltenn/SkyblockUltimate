package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.EquipmentSnapshot;
import io.github.maltenn.skyblockultimate.api.item.ItemGained;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.BlockBroken;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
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

class FarmingToolTest {
    private Instant now = Instant.EPOCH;
    private ReplayHarness replay;
    private Values values;
    private Settings settings;
    private ValuePublisher<SkyblockItem> held;
    private final List<Map<String, Object>> wrong = new ArrayList<>();
    private final List<Map<String, Object>> fixed = new ArrayList<>();

    @BeforeEach
    void start(@TempDir Path folder) {
        replay = ReplayHarness.withServices(folder, () -> now,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        replay.accept(new Facts.HypixelHello("PRODUCTION"));
        replay.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "garden", null));
        values = replay.kernel().services().get(Values.class);
        settings = replay.kernel().services().get(Settings.class);
        held = values.publish(SkyblockValues.HELD_ITEM);
        held.set(ToolCheckTest.tool("THEORETICAL_HOE_WHEAT_3", 10));
        replay.services().triggers().listen(Id.of("garden.tool_wrong"), wrong::add);
        replay.services().triggers().listen(Id.of("garden.tool_fixed"), fixed::add);
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), replay.errors());
    }

    private void melons() {
        for (int i = 0; i < 3; i++) {
            replay.kernel().events().post(new BlockBroken("minecraft:melon", new Vec3(i, 70, 0), now.toEpochMilli()));
        }
    }

    private boolean showsTool() {
        return GardenHud.content(values::get).toString().contains("Melon Dicer");
    }

    @Test
    void warnsRepeatsAndFixesImmediately() {
        settings.set(FarmingTool.CHAT, true);
        melons();
        assertEquals("wrong", values.get(FarmingTool.STATE).orElseThrow());
        assertEquals("Melon", values.get(FarmingTool.CROP).orElseThrow());
        assertEquals("melon_slice", values.get(FarmingTool.CROP_ICON).orElseThrow());
        assertEquals("Wheat", values.get(FarmingTool.HELD_CROP).orElseThrow());
        assertEquals(List.of(Map.of("crop", "Melon", "held", "Wheat", "needed", "Melon Dicer",
                "source", "block")), wrong);
        assertTrue(replay.alerts().contains("title Use Melon Dicer"));
        assertTrue(replay.alerts().contains("sound PING"));
        assertTrue(replay.alerts().contains("chat [SBU] Breaking Melon with a Wheat hoe: use the Melon Dicer"));
        assertTrue(showsTool());
        assertTrue(GardenHud.happening(values::get));
        now = now.plusSeconds(15);
        melons();
        now = now.plusSeconds(14);
        melons();
        assertEquals(1, wrong.size());
        now = now.plusSeconds(1);
        melons();
        assertEquals(2, wrong.size());
        assertEquals(2L, values.get(FarmingTool.WRONG_SESSION).orElseThrow());
        held.set(ToolCheckTest.tool("MELON_DICER", 500));
        assertEquals("ok", values.get(FarmingTool.STATE).orElseThrow());
        assertEquals(List.of(Map.of("crop", "Melon", "seconds", 30L)), fixed);
        assertFalse(showsTool());
        assertFalse(GardenHud.happening(values::get));
    }

    @Test
    void actionBarAndInventoryWorkWithoutHookOrAlerts() {
        settings.set(FarmingTool.TITLE, false);
        settings.set(FarmingTool.SOUND, false);
        var gain = new ItemGained("ENCHANTED_MELON", "ENCHANTED_MELON", "Enchanted Melon", 64);
        replay.accept(new Facts.Chat(GameText.of("+3 Mining (1,000/50,000)"), true));
        for (int i = 0; i < 3; i++) replay.kernel().events().post(gain);
        assertTrue(wrong.isEmpty());
        replay.accept(new Facts.Chat(GameText.of("+3 Farming (1,000/50,000)"), true));
        replay.kernel().events().post(gain);
        assertTrue(wrong.isEmpty());
        replay.kernel().events().post(gain);
        replay.kernel().events().post(gain);
        assertEquals("drop", values.get(FarmingTool.SOURCE).orElseThrow());
        assertEquals("Melon Dicer", values.get(FarmingTool.NEEDED).orElseThrow());
        assertEquals(1, wrong.size());
        assertEquals(List.of(), replay.alerts());
        replay.accept(new Facts.Location("mini2A", "SKYBLOCK", null, "hub", null));
        assertClear();
    }

    @Test
    void stalledCounterNeverGuessesACropAndClearsOnProgress() {
        for (int progress = 1000; progress < 1060; progress++) {
            assertClear();
            replay.accept(new Facts.Chat(GameText.of("+3 Farming (" + progress + "/50,000)"), true));
            now = now.plusMillis(500);
        }
        replay.accept(new Facts.Chat(GameText.of("+3 Farming (1060/50,000)"), true));
        assertEquals("wrong", values.get(FarmingTool.STATE).orElseThrow());
        assertEquals("counter", values.get(FarmingTool.SOURCE).orElseThrow());
        assertEquals("Crops not counting", values.get(FarmingTool.NEEDED).orElseThrow());
        assertTrue(values.get(FarmingTool.CROP).isEmpty());
        assertTrue(values.get(FarmingTool.CROP_ICON).isEmpty());
        assertTrue(GardenHud.content(values::get).toString().contains("Wrong crop"));
        held.set(ToolCheckTest.tool("THEORETICAL_HOE_WHEAT_3", 11));
        assertClear();
        assertTrue(fixed.isEmpty());
    }

    @Test
    void optionalHintsAndIdle() {
        held.set(ToolCheckTest.tool("GARDEN_SCYTHE", 1));
        melons();
        assertFalse(showsTool());
        settings.set(FarmingTool.GENERIC_WARN, true);
        assertTrue(showsTool());
        assertEquals(1, wrong.size());
        now = now.plusSeconds(20);
        replay.ticks(20);
        assertClear();
        settings.set(FarmingTool.NO_TOOL_WARN, false);
        held.clear();
        melons();
        assertEquals("no_tool", values.get(FarmingTool.STATE).orElseThrow());
        assertEquals(1, wrong.size());
    }

    @Test
    void clearsOnServerAndProfileChanges() {
        replay.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("12/16/26 m1A"))));
        melons();
        replay.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("12/16/26 m2A"))));
        assertClear();
        melons();
        replay.accept(new Facts.Chat(GameText.of("Profile ID: 691d6a3b-23ea-4541-80b5-771facc73b16"), false));
        assertClear();
    }

    private void assertClear() {
        for (var key : List.of(FarmingTool.STATE, FarmingTool.CROP, FarmingTool.CROP_ICON,
                FarmingTool.HELD_CROP, FarmingTool.NEEDED, FarmingTool.SOURCE, FarmingTool.WRONG_SESSION)) {
            assertTrue(values.get(key).isEmpty(), key.toString());
        }
    }

    @Test
    void toolsInTheToolkitCarryTheirCrop() {
        replay.accept(new Facts.MenuOpened(1, GameText.of("Farming Toolkit"), 54));
        replay.accept(new Facts.MenuContents(1, List.of(
                new SlotItem(10, "minecraft:golden_hoe", "THEORETICAL_HOE_CARROT_2", 1, GameText.of("Hoe"), List.of()),
                new SlotItem(11, "minecraft:arrow", null, 1, GameText.of("Go Back"), List.of()))));
        var menu = replay.kernel().services().get(SkyblockState.class).menu().orElseThrow();
        var overlays = replay.services().slotOverlays();
        assertEquals("CARROT_ITEM", overlays.guide(10, menu).orElseThrow().picture());
        assertTrue(overlays.guide(11, menu).isEmpty());
        settings.set(FarmingTool.TOOLKIT_ICONS, false);
        assertTrue(overlays.guide(10, menu).isEmpty());
    }

    /** Sun's Grasp works with an empty hand only (idea of the check: SkyHanni 852b886e). */
    @Test
    void anEmptyHandIsTheToolOfSunsGrasp() {
        settings.set(FarmingTool.NO_TOOL_WARN, true);
        var worn = values.publish(EquipmentSnapshot.KEY);
        worn.set(new EquipmentSnapshot(Map.of("gloves", "SUNS_GRASP"), true));
        held.clear();
        melons();
        assertEquals("ok", values.get(FarmingTool.STATE).orElseThrow());
        assertFalse(showsTool());
        assertEquals(List.of(), wrong);
        held.set(ToolCheckTest.tool("ASPECT_OF_THE_END", 0));
        assertEquals("no_tool", values.get(FarmingTool.STATE).orElseThrow());
        held.clear();
        assertEquals("ok", values.get(FarmingTool.STATE).orElseThrow());
        worn.set(new EquipmentSnapshot(Map.of("gloves", "LOTUS_BRACELET"), false));
        assertEquals("no_tool", values.get(FarmingTool.STATE).orElseThrow());
    }
}
