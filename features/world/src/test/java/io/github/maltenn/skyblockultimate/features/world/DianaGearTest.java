package io.github.maltenn.skyblockultimate.features.world;

import static io.github.maltenn.skyblockultimate.features.world.DianaGear.*;
import static org.junit.jupiter.api.Assertions.*;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.core.ui.*;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class DianaGearTest {
    private ReplayHarness game;
    private Instant now = Instant.ofEpochMilli(1750000000000L);
    private Values values;
    private final List<Map<String, Object>> upgrades = new ArrayList<>();

    @BeforeEach void start(@TempDir Path folder) {
        var module = new GeneratedModule().modules().getFirst();
        var only = new ModuleDescriptor(module.id(), module.dependsOn(), module.features().stream()
                .filter(f -> f.id().equals(Id.of("world.diana_gear"))).toList());
        game = ReplayHarness.withServices(folder, () -> now, only);
        game.services().triggers().listen(UPGRADED, upgrades::add);
        warp("hub", 1);
        values = game.session().values();
        DianaHunter.remember(values);
        values.publish(DianaRates.FIND).set(300d);
        values.publish(DianaRates.TOTAL).set(30d);
        values.publish(DianaRates.TIER).set("mythic");
    }

    private void warp(String mode, int id) {
        game.warp("mini" + id + mode, mode, id == 1 ? "Apple" : "Banana",
                "00000000-0000-0000-0000-00000000000" + id);
    }

    private String draw(String cloak) {
        return draw(new Menu("equipment_and_stats", "Stats & Equipment", Optional.empty(), 54, List.of()),
                DianaGearReadTest.item(cloak, "CLOAK"));
    }

    private String draw(Menu menu, SkyblockItem... items) {
        var panels = game.services().menuPanels();
        panels.update(new MenuContents(Optional.of(menu), List.of(items)),
                Themes.MODERN, new ElementLayout(new FixedWidthMeasurer()));
        var canvas = new TextCanvas(180, 80);
        panels.drawList().replay(canvas);
        game.ticks(2);
        return canvas.toString();
    }

    @AfterEach void healthy() { assertTrue(game.errors().isEmpty(), game.errors().toString()); }

    @Test void baselineAndProfile() {
        draw("MYTHOS_CLOAK");
        long count = values.get(UNKNOWN).orElseThrow();
        warp("garden", 1);
        draw("GOLDEN_FLEECE");
        assertTrue(upgrades.isEmpty());
        draw("MYTHOS_CLOAK");
        draw("GOLDEN_FLEECE");
        assertEquals(1, upgrades.size());
        warp("hub", 2);
        assertTrue(values.get(UNKNOWN).orElseThrow() > count);
        draw("GOLDEN_FLEECE");
        assertEquals(1, upgrades.size());
    }

    @Test void activationAndPartialLevels() {
        var active = values.publish(ACTIVE);
        active.set(true);
        values.publish(DianaCreatures.SPADE).set(true);
        assertTrue(draw("MYTHOS_CLOAK").contains("Diana gear"));
        long missing = values.get(UNKNOWN).orElseThrow();
        var levels = values.publish(ATTR);
        var map = Map.of("SHARD_SPHINX", new AttributeLevels.Level("Tracking", 8, 1, 4, true));
        levels.set(new AttributeLevels(map, false, 12));
        assertEquals(missing, values.get(UNKNOWN).orElseThrow());
        assertTrue(values.get(NEXT).isPresent());
        assertTrue(values.get(CARD).isEmpty());
        game.kernel().settings().set(HUD, true);
        assertTrue(values.get(CARD).isPresent());
        levels.set(new AttributeLevels(map, true, 14));
        assertEquals(missing - 1, values.get(UNKNOWN).orElseThrow());
        active.set(false);
        assertTrue(values.get(CARD).isEmpty());
        assertFalse(draw("GOLDEN_FLEECE").contains("Diana gear"));
        levels.clear();
        assertTrue(values.get(NEXT).isEmpty());
    }

    private final Map<String, ValuePublisher<String>> worn = new HashMap<>();

    private void wear(String slot, String name) {
        worn.computeIfAbsent(slot, s -> values.publish(ValueKey.of("items.equipment_" + s, String.class))).set(name);
    }

    private static SkyblockItem griffin(Rarity tier) {
        return new SkyblockItem("PET", Optional.empty(), "Griffin", List.of(), 1, Optional.empty(), "", false,
                Optional.empty(), 0, 0, false, Map.of(), Map.of(), List.of(), Optional.of(new PetInfo("GRIFFIN",
                tier, OptionalInt.of(100), 0, Optional.empty(), Optional.empty())), Map.of());
    }

    @Test void equipmentKnownBeforeTheProfileCounts() {
        for (String slot : List.of("necklace", "cloak", "belt", "gloves")) wear(slot, "Empty");
        long unknown = values.get(UNKNOWN).orElseThrow();
        warp("hub", 2);
        assertEquals(unknown, values.get(UNKNOWN).orElseThrow());
    }

    @Test void gearInTheRiftReplacesNothing() {
        draw("MYTHOS_CLOAK");
        long unknown = values.get(UNKNOWN).orElseThrow();
        warp("rift", 1);
        wear("cloak", "Rift Cloak");
        draw("RIFT_CLOAK");
        wear("cloak", "MYTHOS_CLOAK");
        warp("hub", 1);
        assertEquals(unknown, values.get(UNKNOWN).orElseThrow());
        draw("GOLDEN_FLEECE");
        draw("MYTHOS_CLOAK");
        assertEquals(unknown, values.get(UNKNOWN).orElseThrow());
    }

    @Test void noHelmetIsReadFromTheMenu() {
        long unknown = values.get(UNKNOWN).orElseThrow();
        var close = new MenuItem(49, "minecraft:barrier", Optional.empty(), 1, "Close", List.of());
        draw(new Menu("equipment_and_stats", "Stats & Equipment", Optional.empty(), 54, List.of(close)));
        assertEquals(unknown - 4, values.get(UNKNOWN).orElseThrow());
        assertEquals("Crown of Greed", values.get(NEXT).orElseThrow());
    }

    @Test void nameBeforeTheItemStillCountsAsAnUpgrade() {
        draw("MYTHOS_CLOAK");
        wear("cloak", "GOLDEN_FLEECE");
        draw("GOLDEN_FLEECE");
        assertEquals(1, upgrades.size());
    }

    @Test void owningBothGriffinsIsNoUpgrade() {
        var pets = new Menu("pets", "Pets", Optional.empty(), 54, List.of());
        draw(pets, griffin(Rarity.LEGENDARY), griffin(Rarity.MYTHIC));
        assertTrue(upgrades.isEmpty());
        warp("garden", 1);
        assertTrue(upgrades.isEmpty());
    }

    @Test void anOldSightingInStorageDoesNotMakeThePanelStale() {
        values.publish(ACTIVE).set(true);
        draw(new Menu("storage", "Ender Chest (1/9)", Optional.empty(), 54, List.of()),
                DianaGearReadTest.item("GOLDEN_FLEECE", "CLOAK"));
        now = now.plusSeconds(80 * 3600);
        for (String slot : List.of("necklace", "cloak", "belt", "gloves")) wear(slot, "Empty");
        values.publish(SkyblockValues.HELD_ITEM).set(DianaGearReadTest.item("DAEDALUS_AXE", ""));
        values.publish(ATTR).set(new AttributeLevels(Map.of(), true, now.toEpochMilli()));
        draw(new Menu("pets", "Pets", Optional.empty(), 54, List.of()), griffin(Rarity.MYTHIC));
        var close = new MenuItem(49, "minecraft:barrier", Optional.empty(), 1, "Close", List.of());
        var menu = new Menu("equipment_and_stats", "Stats & Equipment", Optional.empty(), 54, List.of(close));
        draw(menu);
        assertEquals(0, values.get(UNKNOWN).orElseThrow());
        game.ticks(20); // open panels are built again once a second
        String panel = draw(menu);
        assertTrue(panel.contains("just now"), panel);
        now = now.plusSeconds(80 * 3600);
        game.kernel().settings().set(MAX, 1L); // any change that rebuilds the panel
        game.ticks(20);
        panel = draw(menu);
        assertTrue(panel.contains("stale"), panel);
    }

    private void carry(SkyblockItem item) {
        game.kernel().events().post(new InventorySnapshot(Map.of(3, item)));
    }

    private static Menu hovering(String name) {
        return new Menu("storage", "Chest", Optional.empty(), 27,
                List.of(new MenuItem(0, "minecraft:stone", Optional.empty(), 1, name, List.of())));
    }

    private String hoverCard(String name) {
        var menu = hovering(name);
        var panels = game.services().menuPanels();
        panels.refresh();
        panels.hover(menu, menu.items().getFirst(), false, Themes.MODERN, new ElementLayout(new FixedWidthMeasurer()));
        var canvas = new TextCanvas(180, 80);
        panels.hoverDrawList().replay(canvas);
        return canvas.toString();
    }

    @Test void aCarriedItemIsReadAgainWhenItChanges() {
        values.publish(ACTIVE).set(true);
        carry(DianaGearReadTest.item("MYTHOS_CLOAK", "CLOAK", "Magic Find: +2"));
        assertTrue(hoverCard("MYTHOS_CLOAK").contains("+2"));
        carry(DianaGearReadTest.item("MYTHOS_CLOAK", "CLOAK", "Magic Find: +2"));
        assertTrue(hoverCard("MYTHOS_CLOAK").contains("+2"));
        carry(DianaGearReadTest.item("MYTHOS_CLOAK", "CLOAK", "Magic Find: +7"));
        assertTrue(hoverCard("MYTHOS_CLOAK").contains("+7"));
        carry(DianaGearReadTest.item("DIRT", ""));
        assertFalse(hoverCard("MYTHOS_CLOAK").contains("+7"));
        // The item from before comes back to the same slot.
        carry(DianaGearReadTest.item("MYTHOS_CLOAK", "CLOAK", "Magic Find: +7"));
        assertTrue(hoverCard("MYTHOS_CLOAK").contains("+7"));
        warp("hub", 2);
        assertFalse(hoverCard("MYTHOS_CLOAK").contains("+7"));
    }

    @Test void cardsBuiltLateShowTheLatestValues() {
        values.publish(ACTIVE).set(true);
        carry(DianaGearReadTest.item("MYTHOS_CLOAK", "CLOAK", "Magic Find: +2"));
        var power = values.publish(ValueKey.of("accessory.magical_power", Long.class));
        power.set(900L);
        assertTrue(hoverCard("MYTHOS_CLOAK").contains("900"));
        power.set(950L);
        assertTrue(hoverCard("MYTHOS_CLOAK").contains("950"));
    }
}
