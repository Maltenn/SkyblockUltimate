package io.github.maltenn.skyblockultimate.features.everyday;

import static io.github.maltenn.skyblockultimate.features.everyday.InventoryHud.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.EquipmentSnapshot;
import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.WornSnapshot;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.core.hud.HudSpace;
import io.github.maltenn.skyblockultimate.core.hud.VanillaLayout;
import io.github.maltenn.skyblockultimate.core.ui.DrawList;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class InventoryHudTest {
    private static final Id BAG = Id.of(ID);
    private static final Id SUIT = ARMOR.id();
    private static final Id GEAR = EQUIPMENT.id();
    private static final Setting<Boolean> ENABLED = Setting.toggle(ID + ".enabled", false);
    private static final String PROFILE = "00000000-0000-0000-0000-000000000001";
    private ReplayHarness game;
    private Settings settings;

    @BeforeEach void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        settings = game.kernel().settings();
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "hub", null));
        assertFalse(game.hud().widgets().contains(BAG));
        settings.set(ENABLED, true);
        settings.set(Setting.toggle("everyday.full_inventory.enabled", true), false);
        game.kernel().features().refresh();
    }

    @AfterEach void healthy() {
        assertEquals(List.of(), game.errors());
    }

    private Element card(Id id) {
        return game.hud().widget(id).content().apply(game.session().values());
    }

    private Object value(String key) {
        return game.session().values().get(Id.of("inventory." + key)).orElse(null);
    }

    private void fill(int count) {
        var slots = new HashMap<Integer, SkyblockItem>();
        slots.put(8, GriffinJudgeTest.item("MENU", ""));
        for (int i = 0; i < count; i++) slots.put(9 + i, GriffinJudgeTest.item("STONE", ""));
        game.kernel().events().post(new InventorySnapshot(slots));
    }

    private int icons() {
        return card(BAG).toString().split("ItemIcon", -1).length - 1;
    }

    @Test void nearlyFullCoalescesAndIgnoresTheHotbar() {
        settings.set(MODE, "low");
        settings.set(FREE_SLOTS, true);
        for (int i = 1; i <= 23; i++) fill(i);
        game.ticks(4);
        assertNull(value("main_free"));
        game.ticks(1);
        assertEquals(4L, value("main_free"));
        assertEquals(Element.EMPTY, card(BAG));
        settings.set(THRESHOLD, 4L);
        assertTrue(card(BAG).toString().contains("4 free"));
        settings.set(THRESHOLD, 3L);
        fill(24);
        game.ticks(5);
        assertEquals(24, icons());
        assertFalse(card(BAG).toString().contains("MENU"));
        fill(0);
        game.ticks(5);
        assertEquals(Element.EMPTY, card(BAG));
        assertTrue(game.alerts().isEmpty());
    }

    @Test void theCountIsALookOfItsOwn() {
        settings.set(LOOK, "count");
        fill(27);
        game.ticks(5);
        assertEquals(0, icons());
        assertTrue(card(BAG).toString().contains("Full"));
        assertTrue(card(BAG).toString().contains("Bar["));
        var widget = game.hud().widget(BAG);
        assertTrue(widget.content().apply(widget.previewReader()).toString().contains("Bar["));
    }

    @Test void staysOnScreenAlsoWhenEmpty() {
        fill(0);
        game.ticks(5);
        assertEquals(27L, value("main_free"));
        assertNotEquals(Element.EMPTY, card(BAG));
        assertEquals(0, icons());
    }

    @Test void theHotbarStandsUnderTheStorageAndATallOneIsTurned() {
        settings.set(HOTBAR, true);
        fill(27);
        game.ticks(5);
        assertEquals(28, icons());
        assertEquals("9 10 11 12 13 14 15 16 17", order(9));
        settings.set(SHAPE, "tall");
        // The hotbar is the last column; only its ninth slot holds something.
        assertEquals("9 18 27 10 19 28 11 20 29", order(9));
        assertTrue(order(99).endsWith("17 26 35 8"));
        settings.set(HOTBAR, false);
        assertEquals(27, icons());
        assertEquals("9 18 27 10", order(4));
    }

    /** The inventory slots of the first pictures, in the order they are drawn. */
    private String order(int count) {
        return java.util.regex.Pattern.compile("slot:(\\d+)").matcher(card(BAG).toString()).results().limit(count)
                .map(found -> found.group(1)).collect(java.util.stream.Collectors.joining(" "));
    }

    @Test void howSolidItIsIsThePlayersChoice() {
        fill(1);
        game.ticks(5);
        settings.set(BACKGROUND, 20L);
        settings.set(ITEMS, 50L);
        String slots = card(BAG).toString();
        assertTrue(slots.contains("percent=20"), slots);
        assertTrue(slots.contains("opacity=0.5"), slots);
        settings.set(ARMOR, "always");
        wear("FIRST");
        assertTrue(card(SUIT).toString().contains("percent=20"));
        settings.set(LOOK, "card");
        assertFalse(card(BAG).toString().contains("percent="));
        assertTrue(card(BAG).toString().contains("opacity=0.5"));
        assertFalse(card(SUIT).toString().contains("percent="));
    }

    private void frame(int width, int height) {
        game.hud().frame(new DrawList(), HudSpace.of(width, height, 2, game.hud().layout()), Map.of(), null);
    }

    @Test void countOverlayAndStableVisibleData() {
        var stack = new SkyblockItem("STONE", java.util.Optional.empty(), "Stone", List.of(), 64,
                java.util.Optional.empty(), "", false, java.util.Optional.empty(), 0, 0, false,
                Map.of(), Map.of(), List.of(), java.util.Optional.empty(), Map.of());
        game.kernel().events().post(new InventorySnapshot(Map.of(35, stack)));
        game.ticks(5);
        assertTrue(card(BAG).toString().contains("64"));
        var before = game.session().values().get(Id.of(ID + ".storage")).orElseThrow();
        game.kernel().events().post(new InventorySnapshot(Map.of(35, stack, 1, stack)));
        game.ticks(5);
        assertSame(before, game.session().values().get(Id.of(ID + ".storage")).orElseThrow());
    }

    @Test void detailsKeyAndDisable() {
        fill(1);
        game.ticks(5);
        assertNotEquals(Element.EMPTY, card(BAG));
        settings.set(MODE, "details");
        frame(427, 240);
        assertFalse(game.hud().live(BAG));
        game.hud().setExpanded(true);
        frame(427, 240);
        assertTrue(game.hud().live(BAG));
        game.hud().setExpanded(false);
        frame(427, 240);
        assertFalse(game.hud().live(BAG));
        fill(2);
        settings.set(ENABLED, false);
        game.kernel().features().refresh();
        game.ticks(6);
        assertNull(value("main_free"));
        assertTrue(game.hud().widgets().stream().noneMatch(id -> id.value().startsWith(ID)));
    }

    private void wear(String head) {
        var piece = GriffinJudgeTest.item("ARMOR", "");
        game.kernel().events().post(new WornSnapshot(Map.of(36, piece, 37, piece, 38, piece,
                39, GriffinJudgeTest.item(head, ""), 40, GriffinJudgeTest.item("SHIELD", ""))));
    }

    @Test void armorMissingSwapExpiryAndWarp() {
        wear("FIRST");
        assertEquals(Element.EMPTY, card(SUIT));
        assertEquals("FIRST", value("helmet_id"));
        wear("NEXT");
        assertTrue(card(SUIT).toString().contains("NEXT"));
        assertFalse(card(SUIT).toString().contains("SHIELD"));
        game.ticks(60);
        wear("NEXT");
        game.ticks(40);
        assertEquals(Element.EMPTY, card(SUIT));
        wear("LAST");
        assertNotEquals(Element.EMPTY, card(SUIT));
        game.warp("mini2", "hub", "Apple", PROFILE);
        wear("LAST");
        assertEquals(Element.EMPTY, card(SUIT));
        settings.set(ARMOR, "always");
        assertNotEquals(Element.EMPTY, card(SUIT));
        settings.set(ARMOR, "quiet");
        game.kernel().events().post(new WornSnapshot(Map.of(36, GriffinJudgeTest.item("BOOTS", ""))));
        game.ticks(101);
        assertNotEquals(Element.EMPTY, card(SUIT));
        assertNull(value("helmet_id"));
        game.kernel().events().post(new WornSnapshot(Map.of()));
        assertEquals(Element.EMPTY, card(SUIT));
    }

    @Test void equipmentUnknownIsDifferentFromConfirmedEmpty() {
        try (var publisher = game.session().values().publish(EquipmentSnapshot.KEY)) {
            settings.set(EQUIPMENT, "always");
            assertEquals(Element.EMPTY, card(GEAR));
            publisher.set(new EquipmentSnapshot(Map.of("cloak", "ICE"), true));
            assertTrue(card(GEAR).toString().contains("ICE"));
            settings.set(EQUIPMENT, "quiet");
            assertEquals(Element.EMPTY, card(GEAR));
            publisher.set(new EquipmentSnapshot(Map.of("cloak", "ICE", "belt", ""), false));
            assertNotEquals(Element.EMPTY, card(GEAR));
            publisher.set(new EquipmentSnapshot(Map.of("cloak", "FIRE", "belt", "A"), false));
            assertTrue(card(GEAR).toString().contains("FIRE"));
            game.ticks(100);
            assertEquals(Element.EMPTY, card(GEAR));
            publisher.set(new EquipmentSnapshot(Map.of("cloak", "ICE"), false));
            assertNotEquals(Element.EMPTY, card(GEAR));
            game.warp("mini2", "hub", "Apple", PROFILE);
            publisher.set(new EquipmentSnapshot(Map.of("cloak", "FIRE"), true));
            assertEquals(Element.EMPTY, card(GEAR));
            settings.set(EQUIPMENT, "always");
            publisher.clear();
            assertEquals(Element.EMPTY, card(GEAR));
        }
    }

    @Test void previewsFitBesideOtherDefaultsAtGuiScaleTwo() {
        var cards = Set.of(BAG, SUIT, GEAR, Id.of("everyday.event_timers"), Id.of("everyday.skill_tracker"));
        game.hud().preview(cards);
        for (int width : List.of(427, 480, 960)) {
            int height = width * 9 / 16;
            game.hud().setReserved(List.of(VanillaLayout.bottomZone(width, height)));
            frame(width, height);
            var drawn = game.hud().drawnRects();
            var hotbar = new Rect(width / 2f - 91, height - 22, 182, 22);
            // Armor and equipment stand in one row under the chat, which ends 39 over the bottom.
            assertEquals(drawn.get(SUIT).y(), drawn.get(GEAR).y());
            assertTrue(width < 480 || drawn.get(SUIT).y() > height - 39, drawn.get(SUIT).toString());
            assertTrue(width < 480 || drawn.get(BAG).x() >= hotbar.right(), drawn.get(BAG).toString());
            assertTrue(width < 480 || drawn.get(BAG).bottom() == height - 8, drawn.get(BAG).toString());
            for (Id id : List.of(BAG, SUIT, GEAR)) {
                var rect = drawn.get(id);
                assertNotNull(rect, id.value());
                assertFalse(rect.intersects(hotbar));
                drawn.forEach((other, bounds) -> {
                    if (!id.equals(other)) assertFalse(rect.intersects(bounds), id + " overlaps " + other);
                });
            }
        }
    }
}
