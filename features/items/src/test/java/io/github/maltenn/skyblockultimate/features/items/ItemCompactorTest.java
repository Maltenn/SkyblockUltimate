package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.CompactorReadingTest.item;
import static io.github.maltenn.skyblockultimate.features.items.ItemCompactor.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class ItemCompactorTest {
    private ReplayHarness game;
    private final List<Map<String, Object>> events = new ArrayList<>();
    private final SkyblockItem coal = item("COAL", "");
    private final SkyblockItem compactor = item("PERSONAL_COMPACTOR_4000",
            "\"personal_compact_0\":\"COAL\",\"personal_compact_1\":\"NEW_DROP\"");

    @BeforeEach
    void start(@TempDir Path folder) {
        var module = new GeneratedModule().modules().getFirst();
        var only = new ModuleDescriptor(module.id(), module.dependsOn(), module.features().stream()
                .filter(f -> f.id().equals(Id.of("items.compactor"))).toList());
        game = ReplayHarness.withServices(folder, () -> Instant.EPOCH, only);
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "hub", null));
        game.services().triggers().listen(Id.of("compactor.changed"), events::add);
    }

    @AfterEach
    void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private SkyblockItem device(String flag) {
        return item("PERSONAL_DELETOR_5000", "\"personal_deletor_0\":\"COAL\""
                + (flag.isEmpty() ? "" : ",\"PERSONAL_DELETOR_ACTIVE\":" + flag));
    }

    private void carry(Map<Integer, SkyblockItem> slots) {
        game.kernel().events().post(new InventorySnapshot(slots));
    }

    private List<TooltipLine> lines(SkyblockItem item) {
        return game.services().tooltips().lines(item);
    }

    @Test
    void inventoryAndChanges() {
        var values = game.session().values();
        assertTrue(values.get(CARRIED).isEmpty());
        carry(Map.of(0, device("1"), 13, compactor));
        assertEquals(2L, values.get(CARRIED).orElseThrow());
        assertEquals(1L, values.get(ACTIVE).orElseThrow());
        assertEquals(2L, values.get(LISTED).orElseThrow());
        assertEquals("yes", values.get(DELETOR).orElseThrow());
        assertEquals("New Drop", lines(compactor).getLast().text());
        assertEquals("Personal Deletor removes this when picked up", lines(coal).getFirst().text());
        carry(Map.of(0, device("1"), 13, compactor));
        carry(Map.of(2, device("1"), 13, compactor));
        assertTrue(events.isEmpty());
        carry(Map.of(2, device("0"), 13, compactor));
        assertEquals(List.of(Map.of("kind", "deletor", "tier", 5000L, "items", 1L, "status", "off")), events);
        assertEquals("no", values.get(DELETOR).orElseThrow());
        assertEquals("Personal Compactor makes this", lines(coal).getFirst().text());
        carry(Map.of());
        for (var key : List.of(CARRIED, ACTIVE, LISTED)) assertEquals(0L, values.get(key).orElseThrow());
        assertEquals("none", values.get(DELETOR).orElseThrow());
        assertTrue(lines(coal).isEmpty());
    }

    @Test
    void warningsAndSettings() {
        carry(Map.of(0, device("0")));
        assertTrue(lines(coal).isEmpty());
        carry(Map.of(0, device("")));
        assertEquals("unknown", game.session().values().get(DELETOR).orElseThrow());
        assertEquals("Personal Deletor removes this when picked up", lines(coal).getFirst().text());
        assertTrue(lines(item("PERSONAL_COMPACTOR_5000", "")).getFirst().text().contains("no items set"));
        game.kernel().settings().set(WARN_LISTED, false);
        game.kernel().settings().set(TOOLTIP, false);
        assertTrue(lines(device("")).isEmpty());
        assertTrue(lines(coal).isEmpty());
    }

    @Test
    void contentsOnlyChangeRefreshesCardAndWarnings() {
        assertTrue(game.hud().widgets().contains(Id.of("items.compactor")));
        carry(Map.of(0, compactor));
        var key = io.github.maltenn.skyblockultimate.api.value.ValueKey.of(
                "compactor.contents", CompactorCard.Contents.class);
        game.kernel().settings().set(ROWS, 1L);
        var card = game.session().values().get(key).orElseThrow();
        var shown = new ArrayList<String>();
        CompactorCard.content(card, id -> {
            shown.add(id);
            return id;
        });
        assertEquals(List.of("COAL"), shown);
        assertTrue(events.isEmpty());
        carry(Map.of(0, item(compactor.id(), "\"personal_compact_0\":\"ICE\",\"personal_compact_1\":\"NEW_DROP\"")));
        assertEquals(1, events.size());
        assertTrue(lines(coal).isEmpty());
        assertNotEquals(card, game.session().values().get(key).orElseThrow());
    }

    @Test
    void shiftProviderExpandsAllSlots() {
        var fields = new StringJoiner(",");
        for (int i = 0; i < 8; i++) fields.add("\"personal_compact_" + i + "\":\"DROP_" + i + "\"");
        var stack = item(compactor.id(), fields.toString());
        assertEquals("+2 more", lines(stack).getLast().text());
        assertEquals("Drop 7", game.services().tooltips().lines(stack, true).getLast().text());
    }

    /** The profile id arrives seconds after the inventory, and no new snapshot follows it. */
    @Test
    void inventoryReadBeforeTheProfileIdStays() {
        carry(Map.of(0, device("1")));
        game.accept(new Facts.Chat(GameText.of("Profile ID: 00000000-0000-0000-0000-000000000001"), false));
        assertEquals(1L, game.session().values().get(CARRIED).orElseThrow());
        assertEquals("Personal Deletor removes this when picked up", lines(coal).getFirst().text());
        assertTrue(game.services().slotOverlays()
                .playerSlotDecoration(0, Optional.of(device("1")), SlotSurface.HOTBAR).isPresent());
        game.accept(new Facts.Chat(GameText.of("Profile ID: 00000000-0000-0000-0000-000000000002"), false));
        assertTrue(game.session().values().get(CARRIED).isEmpty());
    }

    @Test
    void marks() {
        var slots = game.services().slotOverlays();
        var on = Optional.of(device("1"));
        carry(Map.of(0, on.orElseThrow(), 1, compactor));
        for (SlotSurface surface : List.of(SlotSurface.INVENTORY, SlotSurface.HOTBAR)) {
            assertEquals(Optional.of(SlotDecoration.text("✔", TooltipLine.GREEN)),
                    slots.playerSlotDecoration(0, on, surface));
            assertTrue(slots.playerSlotDecoration(0, Optional.of(coal), surface).isEmpty());
            assertTrue(slots.playerSlotDecoration(1, Optional.of(compactor), surface).isEmpty());
        }
        assertTrue(slots.playerSlotDecoration(0, on, SlotSurface.MENU).isEmpty());
        game.kernel().settings().set(SLOT_MARK, false);
        assertTrue(slots.playerSlotDecoration(0, on, SlotSurface.HOTBAR).isEmpty());
        game.kernel().settings().set(SLOT_MARK, true);
        carry(Map.of(0, device("0")));
        assertEquals(Optional.of(SlotDecoration.text("✖", TooltipLine.RED)),
                slots.playerSlotDecoration(0, Optional.of(device("0")), SlotSurface.HOTBAR));
    }
}
