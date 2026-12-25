package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.SupercraftMax.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.item.TooltipLine;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.core.ui.ElementLayout;
import io.github.maltenn.skyblockultimate.core.ui.FixedWidthMeasurer;
import io.github.maltenn.skyblockultimate.core.ui.TextCanvas;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.Test;

class SupercraftMaxTest {
    private static final String TITLE = "Enchanted Glowstone Recipe";
    private static final String DUST = "Enchanted Glowstone Dust";
    private static final String HAVE = "✔ 177,889/32 (5,559x) " + DUST;
    private ReplayHarness game;
    private Values values;

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(100000),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = game.session().values();
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "hub", null));
        game.accept(new Facts.Chat(GameText.of("You are playing on profile: Profile1"), false));
        game.accept(new Facts.Chat(GameText.of("Profile ID: 00000000-0000-0000-0000-000000000001"), false));
    }

    @AfterEach
    void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private SlotItem[] recipe(int output, String... lore) {
        return new SlotItem[] {
            new SlotItem(10, "minecraft:glowstone_dust", "DUST", 32, GameText.of(DUST), List.of()),
            icon(23, "Crafting Table"),
            new SlotItem(25, "minecraft:glowstone", "GLOW", output, GameText.of("Enchanted Glowstone"), List.of()),
            new SlotItem(32, "minecraft:golden_pickaxe", null, 1, GameText.of("Supercraft"),
                    List.of(lore).stream().map(GameText::of).toList())
        };
    }

    private List<TooltipLine> tips(boolean shift, String... lore) {
        return game.services().tooltips().iconLines(List.of(lore), shift);
    }

    private SlotItem icon(int slot, String name, String... lines) {
        return new SlotItem(slot, "minecraft:player_head", null, 1, GameText.of(name),
                List.of(lines).stream().map(GameText::of).toList());
    }

    private Menu open(String title, SlotItem... slots) {
        game.accept(new Facts.MenuOpened(1, GameText.of(title), 54));
        game.accept(new Facts.MenuContents(1, List.of(slots)));
        return game.kernel().services().get(SkyblockState.class).menu().orElseThrow();
    }

    private String draw(Menu menu, int slot) {
        var panels = game.services().menuPanels();
        var canvas = new TextCanvas(160, 80);
        var layout = new ElementLayout(new FixedWidthMeasurer());
        if (slot < 0) {
            // MenuPanels refreshes unchanged contents once per second.
            for (int tick = 0; tick < 20; tick++) panels.tick();
            panels.update(new MenuContents(Optional.ofNullable(menu), List.of()), Themes.MODERN, layout);
            panels.drawList().replay(canvas);
        } else {
            panels.hover(menu, menu.item(slot).orElseThrow(), false, Themes.MODERN, layout);
            panels.hoverDrawList().replay(canvas);
        }
        return canvas.toString();
    }


    @Test
    void openingPublishesOnceAndClosingClearsEverything() {
        var events = new ArrayList<Map<String, Object>>();
        game.services().triggers().listen(Id.of("items.supercraft_read"), events::add);
        var menu = open(TITLE, recipe(1, HAVE));
        var panel = draw(menu, -1);
        assertTrue(panel.contains("Max 5,559") && panel.contains("Next craft"), panel);
        assertEquals(5559, values.get(MAX).orElseThrow());
        assertEquals(5559, values.get(MAX_ITEMS).orElseThrow());
        assertEquals("Enchanted Glowstone", values.get(ITEM).orElseThrow());
        assertEquals(DUST, values.get(LIMIT).orElseThrow());
        assertEquals(31, values.get(SHORT).orElseThrow());
        assertFalse(values.get(ESTIMATE).orElseThrow());
        assertEquals("Max 5,559 crafts", tips(false, HAVE).getFirst().text());
        assertTrue(tips(true, HAVE).getLast().text().contains("177,889 · 32 each · 5,559× · runs out first"));
        assertTrue(tips(false, "Other").isEmpty());
        game.accept(new Facts.MenuContents(1, List.of(recipe(1, HAVE, "Crafting 1 item into your sacks!"))));
        assertEquals(1, events.size());
        assertEquals(5559L, events.getFirst().get("max"));
        game.accept(new Facts.MenuClosed(1));
        assertTrue(values.get(MAX).isEmpty());
        assertTrue(values.get(ITEM).isEmpty());
        assertFalse(draw(null, -1).contains("Supercraft"));
        assertTrue(tips(false, HAVE).isEmpty());
    }

    @Test
    void shortageRepricesAndSettingsOnlyHideTheirOwnParts() {
        String line = "✖ 12/32 " + DUST;
        var menu = open(TITLE, recipe(1, line));
        assertEquals(new TooltipLine("Max 0 · need 20 " + DUST, TooltipLine.RED), tips(false, line).getFirst());
        assertTrue(draw(menu, -1).contains("Next craft"));
        assertFalse(draw(menu, -1).contains("costs"));
        game.prices().bazaar("DUST", 10, 8);
        game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.BAZAAR));
        assertEquals(200, values.get(NEXT_COST).orElseThrow());
        assertTrue(draw(menu, -1).contains("costs"));
        var settings = game.kernel().settings();
        settings.set(COST, false);
        assertFalse(draw(menu, -1).contains("costs"));
        assertTrue(values.get(NEXT_COST).isEmpty());
        settings.set(SHIFT_DETAILS, false);
        assertEquals(1, tips(true, line).size());
        settings.set(TOOLTIP, false);
        assertTrue(tips(false, line).isEmpty());
        assertTrue(draw(menu, -1).contains("Supercraft"));
        settings.set(PANEL, false);
        assertFalse(draw(menu, -1).contains("Supercraft"));
        assertEquals(0, values.get(MAX).orElseThrow());
    }

    @Test
    void lockedMultiOutputEstimateUsesSavedSacksAndInventoryWithoutAHoverCard() {
        var saved = game.kernel().services().get(Trackers.class).tracker(Id.of("items.sack_contents"));
        var meta = SackCodec.encodeMeta(List.of("mining_sack"), 0);
        saved.setLabel("sacks", meta.index());
        saved.setLabel("meta", meta.timestamp());
        var entry = new SackBook.Entry("DUST", DUST, Optional.of("DUST"), "mining_sack", 60,
                OptionalLong.of(120), true, SackBook.Certainty.EXACT, 123);
        saved.setLabel("sack.mining_sack", SackCodec.encode("mining_sack",
                new SackBook.Sack("Mining Sack", 234), List.of(entry)));
        game.prices().bazaar("DUST", 10, 8);
        String lock = "Recipe not unlocked!";
        var menu = open(TITLE, recipe(4, lock));
        assertEquals(1, values.get(MAX).orElseThrow());
        var stack = ItemReader.read(Map.of("id", "DUST"), DUST, List.of(), 4).orElseThrow();
        game.kernel().events().post(new InventorySnapshot(Map.of(0, stack)));
        assertTrue(values.get(LOCKED).orElseThrow());
        assertTrue(values.get(ESTIMATE).orElseThrow());
        assertEquals("Max ~2 crafts · 8 items · recipe locked", tips(false, lock).getFirst().text());
        game.kernel().settings().set(ShoppingList.MENU, false);
        String panel = draw(menu, -1);
        for (String label : List.of("Items made", "Next craft", "costs", "Sacks", "locked")) {
            assertTrue(panel.contains(label), panel);
        }
        assertFalse(panel.contains("Limit"), "the one missing item is named once");
        assertEquals(6, panel.lines().filter(line -> line.chars().anyMatch(Character::isLetter)).count(), panel);
        assertTrue(draw(menu, 32).isBlank());
        game.kernel().settings().set(SACKS, false);
        assertTrue(values.get(MAX).isEmpty());
        assertFalse(draw(menu, -1).contains("Sacks"));
    }

    @Test
    void profileLineAfterAWarpKeepsWhatIsCarried() {
        game.accept(new Facts.Connection(true));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini2", "SKYBLOCK", null, "hub", null));
        var stack = ItemReader.read(Map.of("id", "DUST"), DUST, List.of(), 64).orElseThrow();
        game.kernel().events().post(new InventorySnapshot(Map.of(0, stack)));
        game.accept(new Facts.Chat(GameText.of("You are playing on profile: Profile1"), false));
        game.accept(new Facts.Chat(GameText.of("Profile ID: 00000000-0000-0000-0000-000000000001"), false));
        open(TITLE, recipe(1, "Recipe not unlocked!"));
        assertEquals(2, values.get(MAX).orElseThrow());
        // Another profile without a new connection has another inventory.
        game.accept(new Facts.Chat(GameText.of("You are playing on profile: Profile2"), false));
        assertTrue(values.get(MAX).isEmpty());
    }

    @Test
    void missingCountsStayUnknown() {
        String amount = "Crafting 1 item into your sacks!";
        var menu = open(TITLE, recipe(1, amount));
        assertTrue(draw(menu, -1).contains("not counted") && !draw(menu, -1).contains("?"));
        assertTrue(tips(false, amount).getFirst().text().contains(DUST + " not counted"));
        assertTrue(values.get(MAX).isEmpty());
    }

    @Test
    void unrelatedMenusAndDisabledFeatureStaySilent() {
        var plural = open("Inferno Minion Recipes", recipe(1, HAVE));
        assertFalse(draw(plural, -1).contains("Supercraft"));
        assertTrue(values.get(ITEM).isEmpty());
        var other = open(TITLE, icon(32, "Other", HAVE));
        assertFalse(draw(other, -1).contains("Supercraft"));
        assertTrue(tips(false, HAVE).isEmpty());
        game.kernel().settings().set(Setting.toggle("items.supercraft_max.enabled", true), false);
        game.kernel().features().refresh();
        var menu = open(TITLE, recipe(1, HAVE));
        assertFalse(draw(menu, -1).contains("Supercraft"));
        assertTrue(tips(false, HAVE).isEmpty());
        assertTrue(values.get(MAX).isEmpty());
    }
}
