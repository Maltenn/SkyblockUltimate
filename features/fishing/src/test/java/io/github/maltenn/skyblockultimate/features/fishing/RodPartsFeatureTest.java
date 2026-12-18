package io.github.maltenn.skyblockultimate.features.fishing;

import static io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues.HELD_ITEM;
import static io.github.maltenn.skyblockultimate.features.fishing.RodPartsFeature.*;
import static io.github.maltenn.skyblockultimate.features.fishing.RodPartsTest.item;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;

class RodPartsFeatureTest {
    private ReplayHarness game;
    private Values values;
    private final List<Map<String, Object>> events = new ArrayList<>();
    private final SkyblockItem sword = item("{\"id\":\"SWORD\"}", "Sword", "RARE SWORD");
    private final SkyblockItem rod = rod("one", 6, 1234);

    private static SkyblockItem rod(String uuid, int level, long kills) {
        return item("""
                {"id":"ROD_OF_THE_SEA","uuid":"%s","enchantments":{"expertise":%d},"expertise_kills":%d}
                """.formatted(uuid, level, kills), "Rod", "Expertise VI", "", "\u0DAE Treasure Hook",
                "description", "\uAA03 Speedy Line", "description", "\u0FC9 Junk Sinker", "description",
                "", "LEGENDARY FISHING ROD");
    }

    @BeforeEach
    void start(@org.junit.jupiter.api.io.TempDir Path folder) {
        var module = new GeneratedModule().modules().getFirst();
        var only = new ModuleDescriptor(module.id(), module.dependsOn(), module.features().stream()
                .filter(f -> f.id().equals(Id.of("fishing.rod_parts"))).toList());
        game = ReplayHarness.withServices(folder, () -> Instant.EPOCH, only);
        values = game.session().values();
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "hub", null));
        game.services().triggers().listen(Id.of("fishing.expertise_maxed"), events::add);
    }

    @AfterEach
    void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    @Test
    void slots() {
        var slots = game.services().slotOverlays();
        var settings = game.kernel().settings();
        var expected = Optional.of(SlotDecoration.text("TSJ", TooltipLine.AQUA));
        for (var surface : List.of(SlotSurface.INVENTORY, SlotSurface.HOTBAR)) {
            assertEquals(expected, slots.playerSlotDecoration(2, Optional.of(rod), surface));
        }
        assertEquals(expected, slots.decoration(rod, Optional.empty()));
        assertTrue(slots.decoration(sword, Optional.empty()).isEmpty());
        var gold = item("""
                {"id":"ROD_OF_THE_SEA","hook":{"part":"treasure_hook"}}
                """, "Rod", "LEGENDARY FISHING ROD");
        assertEquals(Optional.of(SlotDecoration.text("T--", TooltipLine.GOLD)), slots.decoration(gold, Optional.empty()));
        settings.set(SLOT, "sinker");
        var junk = Optional.of(SlotDecoration.text("Junk", TooltipLine.AQUA));
        assertEquals(junk, slots.decoration(rod, Optional.empty()));
        assertEquals(junk, slots.playerSlotDecoration(2, Optional.of(rod), SlotSurface.HOTBAR));
        assertTrue(slots.decoration(gold, Optional.empty()).isEmpty());
        settings.set(SLOT, "off");
        assertTrue(slots.decoration(rod, Optional.empty()).isEmpty());
        assertTrue(slots.playerSlotDecoration(2, Optional.of(rod), SlotSurface.HOTBAR).isEmpty());
        settings.set(SLOT, "all");
        assertEquals(expected, slots.decoration(rod, Optional.empty()));
    }

    @Test
    void compactBelowEnchantments() {
        var tips = game.services().tooltips();
        var edits = tips.loreEdits(rod, false);
        assertEquals(List.of(new LoreEdit(2, 8, List.of(LoreLine.original(2), LoreLine.original(4),
                LoreLine.original(6)))), edits);
        assertTrue(edits.getFirst().from() > rod.lore().indexOf("Expertise VI"));
        assertTrue(tips.loreEdits(rod, true).isEmpty());
        game.kernel().settings().set(COMPACT, false);
        assertTrue(tips.loreEdits(rod, false).isEmpty());
    }

    @Test
    void expertise() {
        var tips = game.services().tooltips();
        assertEquals(List.of(new TooltipLine("Expertise 1,234 / 15,000 kills to max · next VII at 2,500",
                TooltipLine.AQUA)), tips.lines(rod));
        assertEquals(List.of(new TooltipLine("Expertise 12,345 / 15,000 kills to max", TooltipLine.AQUA)),
                tips.lines(rod("one", 9, 12345)));
        assertEquals(List.of(new TooltipLine("Expertise maxed · 15,234 kills", TooltipLine.GREEN)),
                tips.lines(rod("one", 10, 15234)));
        game.kernel().settings().set(EXPERTISE, false);
        assertTrue(tips.lines(rod).isEmpty());
    }

    @Test
    void heldValues() {
        var held = values.publish(HELD_ITEM);
        held.set(rod);
        assertEquals(Optional.of("Treasure Hook"), values.get(HOOK));
        assertEquals(Optional.of("Speedy Line"), values.get(LINE));
        assertEquals(Optional.of("Junk Sinker"), values.get(SINKER));
        assertEquals(Optional.of(1234L), values.get(KILLS));
        held.set(item("{\"id\":\"ROD_OF_THE_SEA\"}", "Rod", "\u0DAE Hook NONE"));
        assertEquals(Optional.of("none"), values.get(HOOK));
        assertTrue(values.get(KILLS).isEmpty());
        held.set(rod);
        held.set(sword);
        assertTrue(values.get(HOOK).isEmpty());
        assertTrue(values.get(LINE).isEmpty());
        assertTrue(values.get(SINKER).isEmpty());
        assertTrue(values.get(KILLS).isEmpty());
    }

    @Test
    void onlySameRodCrossing() {
        var held = values.publish(HELD_ITEM);
        held.set(rod("one", 10, 15000));
        held.set(rod("one", 9, 14990));
        held.set(rod("two", 10, 15001));
        held.set(rod("two", 9, 14990));
        game.accept(new Facts.Chat(GameText.of("Profile ID: 00000000-0000-0000-0000-000000000001"), false));
        held.set(rod("two", 10, 15001));
        assertTrue(events.isEmpty());
        held.set(rod("one", 9, 14990));
        held.set(rod("one", 9, 15001));
        held.set(rod("one", 10, 15002));
        assertEquals(List.of(Map.of("rod", "ROD_OF_THE_SEA", "kills", 15001L)), events);
    }
}
