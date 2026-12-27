package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.PowerStoneReadingTest.*;
import static io.github.maltenn.skyblockultimate.features.items.PowerStones.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.item.SackStock;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.core.ui.*;
import io.github.maltenn.skyblockultimate.domain.fact.*;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class PowerStonesTest {
    private ReplayHarness game;
    private Values values;
    private final List<Map<String, Object>> changes = new ArrayList<>();

    @BeforeEach void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                new GeneratedModule().modules().stream().map(m -> new ModuleDescriptor(m.id(), m.dependsOn(),
                        m.features().stream().filter(f -> f.id().value().equals("items.power_stones")).toList()))
                        .toArray(ModuleDescriptor[]::new));
        values = game.session().values();
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "hub", null));
        game.services().triggers().listenAll((id, fields) -> {
            if (id.value().equals("power_stones.learned_new")) changes.add(fields);
        });
        profile("Apple", 1);
    }

    @AfterEach void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private void profile(String name, int id) {
        game.accept(new Facts.Chat(GameText.of("You are playing on profile: " + name), false));
        game.accept(new Facts.Chat(GameText.of("Profile ID: 00000000-0000-0000-0000-00000000000" + id), false));
    }

    private void open(Menu menu) {
        game.accept(new Facts.MenuOpened(1, GameText.of(menu.title()), 54));
        game.accept(new Facts.MenuContents(1, menu.items().stream().map(i -> new SlotItem(i.slot(), i.itemId(),
                null, 1, GameText.of(i.name()), i.lore().stream().map(GameText::of).toList())).toList()));
    }

    private Menu current() {
        return game.kernel().services().get(SkyblockState.class).menu().orElseThrow();
    }

    private Optional<SlotDecoration> overlay(int slot) {
        return game.services().slotOverlays().menuSlotDecoration(current().item(slot).orElseThrow(), current());
    }

    /** What clicks on the panel's rows would send. */
    private java.util.Set<String> commands() {
        var panels = game.services().menuPanels();
        for (int i = 0; i < 20; i++) panels.tick();
        var menu = game.kernel().services().get(SkyblockState.class).menu();
        var size = panels.update(new MenuContents(menu, List.of()), Themes.MODERN, new ElementLayout(new FixedWidthMeasurer()));
        var found = new java.util.HashSet<String>();
        for (int y = 0; y < size.height(); y++) panels.partAt(size.width() / 2f, y)
                .ifPresent(part -> found.add(part.click().orElseThrow().command()));
        return found;
    }

    private String draw(int slot, boolean shift) {
        var panels = game.services().menuPanels();
        var layout = new ElementLayout(new FixedWidthMeasurer());
        var canvas = new TextCanvas(420, 360);
        if (slot >= 0) {
            panels.hover(current(), current().item(slot).orElseThrow(), shift, Themes.MODERN, layout);
            panels.hoverDrawList().replay(canvas);
        } else {
            panels.update(new MenuContents(Optional.of(current()), List.of()), Themes.MODERN, layout);
            panels.drawList().replay(canvas);
        }
        return canvas.toString();
    }

    @Test void comparisonsAndSettings() {
        values.publish(SELECTED).set("Bloody");
        var mp = values.publish(MP);
        mp.set(1263L);
        open(powers());
        assertEquals("strength", values.get(FOCUS_VALUE).orElseThrow());
        assertEquals("Strong", values.get(BEST).orElseThrow());
        assertEquals(16, values.get(BEST_LEAD).orElseThrow());
        assertTrue(draw(11, false).contains("+16"));
        assertTrue(draw(11, true).contains("+32"));
        assertTrue(overlay(11).isEmpty());
        game.kernel().settings().set(FAVORITES, "sTrOnG, Locked");
        assertTrue(overlay(11).isPresent());
        assertTrue(draw(-1, false).contains("locked"));
        game.kernel().settings().set(HIGHLIGHT, false);
        assertTrue(overlay(11).isEmpty());
        mp.set(419L);
        assertEquals(14 * PowerStoneMath.multiplier(419) / PowerStoneMath.multiplier(1263) + 2,
                values.get(BEST_LEAD).orElseThrow(), 1e-6);
        assertTrue(draw(11, false).contains("~"));
        game.kernel().settings().set(FOCUS, "health");
        assertEquals("Bloody", values.get(BEST).orElseThrow());
        assertEquals(0, values.get(BEST_LEAD).orElseThrow());
    }

    @Test void pendingReadingsAndHud() {
        assertEquals(Element.EMPTY, PowerStoneCard.content(values));
        game.accept(new Facts.Chat(GameText.of("You are playing on profile: Pear"), false));
        open(guide("", entry(10, "Strong", "Rock", false)));
        game.accept(new Facts.Chat(GameText.of("Profile ID: 00000000-0000-0000-0000-000000000002"), false));
        assertEquals(1L, values.get(MISSING).orElseThrow());
        assertTrue(PowerStoneCard.content(values).toString().contains("Not learned"));
        game.kernel().settings().set(GUIDE_PRICES, false);
        assertFalse(draw(10, false).contains("no price"));
        game.kernel().settings().set(HOVER, false);
        assertFalse(draw(10, false).contains("Rock"));
        game.kernel().settings().set(PANEL, false);
        assertFalse(draw(-1, false).contains("Not learned"));
        profile("Apple", 1);
        assertTrue(values.get(MISSING).isEmpty());
        profile("Pear", 2);
        assertEquals(1L, values.get(MISSING).orElseThrow());
    }

    @Test void guideAndProfiles() {
        game.prices().name("FANG", "Fang").bazaar("FANG", 10, 1).lowestBin("FANG", 2)
                .name("ROCK", "Rock").lowestBin("ROCK", 5);
        values.publish(SELECTED).set("Bloody");
        open(powers());
        open(guide("", entry(10, "Bloody", "Heart", true), entry(11, "Strong", "9x Fang", false),
                entry(12, "Lucky", "Rock", false)));
        assertEquals(1, values.get(LEARNED).orElseThrow());
        assertEquals(3, values.get(TOTAL).orElseThrow());
        assertEquals(2, values.get(MISSING).orElseThrow());
        assertEquals(135, values.get(MISSING_COST).orElseThrow());
        assertEquals("Lucky", values.get(CHEAPEST_MISSING).orElseThrow());
        assertEquals("Bloody", values.get(BEST).orElseThrow());
        assertTrue(draw(11, false).contains("+16"));
        assertTrue(draw(-1, false).contains("135"));
        assertEquals(java.util.Set.of("bz Fang"), commands(), "the Bazaar has no Rock");
        game.kernel().settings().set(PowerStones.CLICK, false);
        assertTrue(commands().isEmpty());
        assertTrue(changes.isEmpty());
        open(guide("", entry(10, "New", "Unknown", false)));
        assertTrue(values.get(MISSING_COST).isEmpty());
        assertFalse(draw(10, false).contains("9 stones"));
        profile("Pear", 2);
        assertTrue(values.get(TOTAL).isEmpty());
        profile("Apple", 1);
        assertEquals(4, values.get(TOTAL).orElseThrow());
        open(guide("", entry(11, "Strong", "Fang", true)));
        open(guide("", entry(11, "Strong", "Fang", true)));
        assertEquals(List.of(Map.of("name", "Strong")), changes);
    }

    @Test void withoutAMarketTheStonesNameTheirPlace() {
        game.prices().name("FANG", "Fang").bazaar("FANG", 10, 1).valuation(Valuation.NPC);
        open(guide("", entry(11, "Strong", "9x Fang", false), entry(12, "Lucky", "Rock", false)));
        assertTrue(values.get(MISSING_COST).isEmpty() && values.get(CHEAPEST_MISSING).isEmpty());
        assertFalse(draw(-1, false).contains("coins"), draw(-1, false));
        assertFalse(draw(11, false).contains("9 stones"));
        assertTrue(commands().isEmpty());
        values.publish(SackStock.STOCK).set(new SackStock(List.of(
                new SackStock.Entry("Fang", java.util.Optional.of("FANG"), 4, true, 0))));
        assertTrue(draw(11, false).contains("4 in sacks"), draw(11, false));
    }

    @Test void theCheapestStoneIsNoAdvice() {
        game.prices().name("FANG", "Fang").bazaar("FANG", 10, 1);
        open(guide("", entry(11, "Strong", "9x Fang", false)));
        var card = new PowerStoneCard(Map.of(), java.util.Set.of(), null, "strength", null, null, Map.of(), 0, 1,
                Map.of("Strong", 90.0), 90.0, true, Map.of()).panel(true, (row, power) -> row);
        assertTrue(card.toString().contains("Cheapest") && !card.toString().contains("SUCCESS"), card.toString());
    }
}
