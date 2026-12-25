package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues.*;
import static io.github.maltenn.skyblockultimate.features.items.EvolvingItemsTest.*;
import static io.github.maltenn.skyblockultimate.features.items.EvolvingProgress.*;
import static io.github.maltenn.skyblockultimate.features.items.StackingProgressTest.tool;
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
import org.junit.jupiter.api.io.TempDir;

class EvolvingProgressTest {
    private ReplayHarness game;
    private Values values;
    private Instant now = Instant.EPOCH;
    private final List<Map<String, Object>> levels = new ArrayList<>();
    private final List<Map<String, Object>> ready = new ArrayList<>();
    private final SkyblockItem half = truffle("a", 540000);
    private final SkyblockItem done = truffle("a", 1080000);
    private final SkyblockItem duck = timed("MOBY_DUCK", "m", "seconds_held", 1080000);

    @BeforeEach
    void start(@TempDir Path folder) {
        var module = new GeneratedModule().modules().getFirst();
        var only = new ModuleDescriptor(module.id(), module.dependsOn(), module.features().stream()
                .filter(f -> f.id().equals(Id.of("items.evolving"))).toList());
        game = ReplayHarness.withServices(folder, () -> now, only);
        values = game.session().values();
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "hub", null));
        game.services().triggers().listen(Id.of("items.stacking_level_reached"), levels::add);
        game.services().triggers().listen(Id.of("items.evolving_ready"), ready::add);
    }

    @AfterEach
    void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private static SkyblockItem truffle(String uuid, long held) {
        return timed("DARK_CACAO_TRUFFLE", uuid, "seconds_held", held);
    }

    private static SkyblockItem drill(long blocks) {
        return tool("d", "compact", 7, "compact_blocks", blocks);
    }

    private void carry(SkyblockItem... items) {
        Map<Integer, SkyblockItem> slots = new HashMap<>();
        for (int i = 0; i < items.length; i++) slots.put(i, items[i]);
        game.kernel().events().post(new InventorySnapshot(slots));
    }

    @Test
    void surfaces() {
        var slots = game.services().slotOverlays();
        var tips = game.services().tooltips();
        var settings = game.kernel().settings();
        var expected = Optional.of(SlotDecoration.text("50%", TooltipLine.AQUA));
        assertEquals(expected, slots.playerSlotDecoration(3, Optional.of(half), SlotSurface.INVENTORY));
        assertEquals(expected, slots.playerSlotDecoration(3, Optional.of(half), SlotSurface.HOTBAR));
        assertTrue(slots.playerSlotDecoration(3, Optional.of(half), SlotSurface.MENU).isEmpty());
        assertTrue(slots.decoration(half, Optional.empty()).isEmpty());
        assertEquals(new ItemBar(.5f, TooltipLine.AQUA), slots.bar(half).orElseThrow());
        var line = List.of(new TooltipLine("Evolves after 150h 0m more held · 50.0%", TooltipLine.AQUA));
        assertEquals(line, tips.lines(half));
        settings.set(SLOT, false);
        assertTrue(slots.playerSlotDecoration(3, Optional.of(half), SlotSurface.HOTBAR).isEmpty());
        assertTrue(slots.bar(half).isPresent());
        settings.set(SLOT, true);
        settings.set(BAR, false);
        assertTrue(slots.bar(half).isEmpty());
        assertEquals(expected, slots.playerSlotDecoration(3, Optional.of(half), SlotSurface.HOTBAR));
        assertEquals(line, tips.lines(half));
        settings.set(BAR, true);
        settings.set(TOOLTIP, false);
        assertTrue(tips.lines(half).isEmpty());
        assertTrue(slots.bar(half).isPresent());
        settings.set(TOOLTIP, true);
        assertEquals(line, tips.lines(half));
        assertEquals(Optional.of(SlotDecoration.text("MAX", TooltipLine.GREEN)),
                slots.playerSlotDecoration(3, Optional.of(done), SlotSurface.HOTBAR));
        assertEquals(new ItemBar(1, TooltipLine.GREEN), slots.bar(done).orElseThrow());
        assertEquals(List.of(new TooltipLine("Ready to evolve", TooltipLine.GREEN)), tips.lines(done));
        for (var other : List.of(duck, timed("DIVAN_DRILL", "d", "fuel", 20))) {
            assertTrue(slots.playerSlotDecoration(0, Optional.of(other), SlotSurface.HOTBAR).isEmpty());
            assertTrue(slots.bar(other).isEmpty());
            assertTrue(tips.lines(other).isEmpty());
        }
    }

    @Test
    void heldTool() {
        var held = values.publish(HELD_ITEM);
        var tips = game.services().tooltips();
        held.set(drill(152004));
        assertTrue(game.services().slotOverlays().bar(drill(152004)).isEmpty());
        assertEquals(List.of(new TooltipLine("Compact VIII: 347,996 blocks left", TooltipLine.GRAY).asDetail()), tips.lines(drill(152004)));
        assertTrue(values.get(HELD_STACKING_PER_HOUR).isEmpty());
        now = now.plusSeconds(240);
        held.set(drill(156004));
        now = now.plusSeconds(240);
        held.set(drill(160004));
        assertEquals(List.of(new TooltipLine("Compact VIII: 339,996 blocks left · ~5h 40m at 60k/h · level X in ~14h",
                TooltipLine.GRAY).asDetail()), tips.lines(drill(160004)));
        assertEquals("compact", values.get(HELD_STACKING_ENCHANT).orElseThrow());
        assertEquals(160004L, values.get(HELD_STACKING_COUNT).orElseThrow());
        assertEquals(339996L, values.get(HELD_STACKING_LEFT).orElseThrow());
        assertEquals(60000L, values.get(HELD_STACKING_PER_HOUR).orElseThrow());
        assertEquals(20400L, values.get(HELD_STACKING_ETA_SECONDS).orElseThrow());
        game.kernel().settings().set(STACKING, false);
        assertTrue(tips.lines(drill(160004)).isEmpty());
        game.kernel().settings().set(STACKING, true);
        assertFalse(tips.lines(drill(160004)).isEmpty());
        assertTrue(tips.lines(tool("d", "compact", 10, "compact_blocks", 1000000)).isEmpty());
        now = now.plusSeconds(901);
        game.ticks(20);
        assertTrue(values.get(HELD_STACKING_PER_HOUR).isEmpty());
        held.set(timed("SWORD", "s", "other", 1));
        assertTrue(values.get(HELD_STACKING_ENCHANT).isEmpty());
        assertTrue(values.get(HELD_STACKING_COUNT).isEmpty());
        assertTrue(values.get(HELD_STACKING_LEFT).isEmpty());
        assertTrue(values.get(HELD_STACKING_PER_HOUR).isEmpty());
        assertTrue(values.get(HELD_STACKING_ETA_SECONDS).isEmpty());
    }

    @Test
    void slowerToolAndShorterWindow() {
        var held = values.publish(HELD_ITEM);
        held.set(drill(152004));
        now = now.plusSeconds(480);
        held.set(drill(156004));
        assertEquals(30000L, values.get(HELD_STACKING_PER_HOUR).orElseThrow());
        assertTrue(game.services().tooltips().lines(drill(156004)).getFirst().text().contains("at 30k/h"));
        game.kernel().settings().set(RATE_MINUTES, 2L);
        assertTrue(values.get(HELD_STACKING_PER_HOUR).isEmpty());
        assertTrue(values.get(HELD_STACKING_ETA_SECONDS).isEmpty());
    }

    @Test
    void rodAndHelmet() {
        var tips = game.services().tooltips();
        var helmet = values.publish(ARMOR_HELMET);
        helmet.set(tool("h", "hecatomb", 1, "hecatomb_s_runs", 1));
        var rod = tool("r", "expertise", 1, "expertise_kills", 1);
        carry(rod);
        assertTrue(tips.lines(rod).isEmpty());
        now = now.plusSeconds(60);
        helmet.set(tool("h", "hecatomb", 2, "hecatomb_s_runs", 2));
        assertEquals(1, levels.size());
        var next = tool("r", "expertise", 1, "expertise_kills", 2);
        values.publish(HELD_ITEM).set(next);
        assertEquals(List.of(new TooltipLine("Expertise II in ~48m at 60/h", TooltipLine.GRAY).asDetail()), tips.lines(next));
        assertEquals(List.of(new TooltipLine("Toxophilite IX: ~400,000 Combat XP left", TooltipLine.GRAY).asDetail()), tips.lines(item("""
                {"id":"BOW","enchantments":{"toxophilite":8}}
                """, "Toxophilite VIII 2.1M")));
    }

    @Test
    void multipleMilestonesAndNoUuid() {
        carry(tool("u", "compact", 1, "compact_blocks", 90));
        carry(tool("u", "compact", 3, "compact_blocks", 550));
        assertEquals(List.of(2, 3), levels.stream().map(event -> event.get("level")).toList());
        var held = values.publish(HELD_ITEM);
        held.set(tool("", "compact", 1, "compact_blocks", 90));
        now = now.plusSeconds(60);
        held.set(tool("", "compact", 3, "compact_blocks", 550));
        assertTrue(values.get(HELD_STACKING_PER_HOUR).isEmpty());
        assertEquals(2, levels.size());
    }

    @Test
    void crossings() {
        var held = values.publish(HELD_ITEM);
        held.set(drill(499900));
        carry(tool("other", "compact", 7, "compact_blocks", 500100));
        assertTrue(levels.isEmpty());
        carry(drill(500100));
        held.set(drill(500100));
        carry(drill(499900));
        carry(drill(500100));
        assertEquals(List.of(Map.of("item", "DIVAN_DRILL", "count", 500100L, "level", 8,
                "enchant", "compact")), levels);
        carry(half, timed("DISCRITE", "b", "rift_discrite_seconds", 810000), duck);
        assertEquals(2L, values.get(EVOLVING_ITEMS).orElseThrow());
        assertEquals("DISCRITE", values.get(EVOLVING_BEST).orElseThrow());
        assertEquals(75.0, values.get(EVOLVING_BEST_PERCENT).orElseThrow());
        assertEquals(270000L, values.get(EVOLVING_BEST_SECONDS_LEFT).orElseThrow());
        carry(truffle("a", 1079000), truffle("c", 1080000));
        assertTrue(ready.isEmpty());
        carry(done);
        carry(done);
        assertEquals(List.of(Map.of("item", "DARK_CACAO_TRUFFLE", "held", 1080000L)), ready);
        assertEquals(List.of("title Truffle can evolve", "sound PING"), game.alerts());
        carry();
        assertTrue(values.get(EVOLVING_ITEMS).isEmpty());
    }

    @Test
    void profileAndSilentAlert() {
        game.accept(new Facts.Chat(GameText.of("Profile ID: 00000000-0000-0000-0000-000000000001"), false));
        var held = values.publish(HELD_ITEM);
        held.set(drill(499900));
        carry(half);
        game.accept(new Facts.Chat(GameText.of("Profile ID: 00000000-0000-0000-0000-000000000002"), false));
        assertTrue(values.get(EVOLVING_BEST).isEmpty());
        assertTrue(values.get(HELD_STACKING_COUNT).isEmpty());
        held.set(drill(500100));
        carry(done);
        assertTrue(levels.isEmpty());
        assertTrue(ready.isEmpty());
        game.kernel().settings().set(READY_ALERT, false);
        carry(truffle("b", 1079000));
        carry(truffle("b", 1080000));
        assertEquals(1, ready.size());
        assertTrue(game.alerts().isEmpty());
    }

    @Test
    void theCardIsHiddenAndSaysWhatIsLeft() {
        carry(half);
        var text = EvolvingProgress.card(reader()).toString();
        assertTrue(text.contains("Dark Cacao Truffle") && text.contains("6d 6h left"), text);
        assertFalse(text.contains("Compact"), text);
    }

    private io.github.maltenn.skyblockultimate.api.value.ValueReader reader() {
        return new io.github.maltenn.skyblockultimate.api.value.ValueReader() {
            @Override public <T> Optional<T> get(io.github.maltenn.skyblockultimate.api.value.ValueKey<T> key) { return values.get(key); }
        };
    }
}
