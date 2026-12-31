package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.core.hud.HudSpace;
import io.github.maltenn.skyblockultimate.core.ui.TextCanvas;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RiftSuitTest {
    private ReplayHarness game;
    private Values values;
    private final List<String> lines = new ArrayList<>();
    private final List<Map<String, Object>> events = new ArrayList<>();
    private ValuePublisher<SkyblockItem> helmet, chest, legs, boots;

    @BeforeEach void boot(@TempDir Path folder) {
        var modules = new GeneratedModule().modules().stream().map(m -> new ModuleDescriptor(m.id(), m.dependsOn(),
                m.features().stream().filter(f -> f.id().equals(Id.of("world.rift_suit"))).toList()))
                .toArray(ModuleDescriptor[]::new);
        game = ReplayHarness.withServices(folder, () -> Instant.EPOCH, modules).showNotices();
        game.showEveryCard();
        values = game.kernel().services().get(Values.class);
        helmet = values.publish(SkyblockValues.ARMOR_HELMET);
        chest = values.publish(SkyblockValues.ARMOR_CHESTPLATE);
        legs = values.publish(SkyblockValues.ARMOR_LEGGINGS);
        boots = values.publish(SkyblockValues.ARMOR_BOOTS);
        values.observe(ValueKey.of("sbu.alert.line", String.class), line -> line.ifPresent(lines::add));
        game.services().triggers().listen(RiftSuit.PIECE, events::add);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "rift", null));
    }

    @AfterEach void clean() { assertEquals(List.of(), game.errors()); }

    /** A worn piece; below zero carries no counter. */
    static SkyblockItem piece(String name, int evo) {
        return new SkyblockItem(name.toUpperCase(java.util.Locale.ROOT).replace(' ', '_'), Optional.of("uuid " + name),
                name, List.of(), 1, Optional.empty(), "", false, Optional.empty(), 0, 0, false, Map.of(), Map.of(),
                List.of(), Optional.empty(), evo < 0 ? Map.of() : Map.of(SuitProgress.FIELD, evo));
    }

    private String hud() {
        var canvas = new TextCanvas(200, 100);
        game.hud().setExpanded(true);
        game.hud().frame(canvas, new HudSpace(1200, 900, 1, 1), Map.of(), null);
        return canvas.toString();
    }

    @Test void percentCountsMissingAndUnstartedPieces() {
        var suit = SuitProgress.of(List.of(Optional.of(piece("A", 100)), Optional.of(piece("B", 60)),
                Optional.of(piece("C", -1)), Optional.empty()));
        assertEquals(40, suit.percent());
        assertEquals(1, suit.full());
        assertEquals(3, suit.pieces().size());
        assertTrue(suit.started());
        assertFalse(suit.done());
        assertEquals(100, SuitProgress.of(List.of(Optional.of(piece("A", 400)), Optional.empty(), Optional.empty(),
                Optional.empty())).pieces().getFirst().percent().orElseThrow());
    }

    @Test void otherArmorShowsNothing() {
        helmet.set(piece("Old Helmet", -1));
        assertTrue(values.get(RiftSuit.CARD).isEmpty());
        assertTrue(values.get(RiftSuit.PERCENT).isEmpty());
    }

    @Test void progressThenOneLinePerFullPieceThenGone() {
        helmet.set(piece("Living Metal Helmet", 100));
        chest.set(piece("Living Metal Chestplate", 98));
        legs.set(piece("Living Metal Leggings", 100));
        boots.set(piece("Living Metal Boots", 99));
        assertTrue(lines.isEmpty(), "wearing a full piece is not news");
        assertEquals(99L, values.get(RiftSuit.PERCENT).orElseThrow());
        assertEquals(2L, values.get(RiftSuit.FULL).orElseThrow());
        String card = hud();
        for (String text : List.of("Living Metal", "99%", "Helmet", "Full", "98%")) assertTrue(card.contains(text), card);
        chest.set(piece("Living Metal Chestplate", 100));
        assertEquals(List.of("Living Metal Chestplate · full Living Metal"), lines);
        assertEquals(List.of(Map.of("item", "Living Metal Chestplate", "full", 3L)), events);
        game.kernel().settings().set(RiftSuit.HUD, false);
        assertTrue(values.get(RiftSuit.CARD).isEmpty());
        game.kernel().settings().set(RiftSuit.HUD, true);
        assertTrue(values.get(RiftSuit.CARD).isPresent());
        boots.set(piece("Living Metal Boots", 100));
        game.readLines();
        assertEquals("Living Metal suit full", lines.getLast());
        assertTrue(values.get(RiftSuit.CARD).isEmpty());
        assertEquals(100L, values.get(RiftSuit.PERCENT).orElseThrow());
        boots.clear();
        boots.set(piece("Living Metal Boots", 100));
        assertEquals(2, lines.size());
    }
}
