package io.github.maltenn.skyblockultimate.domain.menu;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.core.Kernel;
import io.github.maltenn.skyblockultimate.domain.chat.ChatDispatcher;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.domain.session.GameSession;
import java.util.List;
import org.junit.jupiter.api.Test;

class MenuTooltipTest {
    private final Kernel kernel = new Kernel(List.of(), (owner, stage, error) -> fail(error));
    private final GameSession session = new GameSession(kernel,
            new ChatDispatcher(kernel.clientThread(), kernel.features()));

    @Test
    void keepsColoursOnlyWhileTheMenuIsOpen() {
        session.accept(new Facts.Location("mini1", "SKYBLOCK", null, "hub", null));
        var state = kernel.services().get(SkyblockState.class);
        assertEquals(List.of(), state.menuTooltip(3));
        session.accept(new Facts.MenuOpened(1, GameText.of("Test"), 54));
        session.accept(new Facts.MenuContents(1, List.of(new SlotItem(3, "minecraft:stone", "CAPE", 1,
                new GameText("Cape", "§6Cape"), List.of(new GameText("Health: +5", "§7Health: §a+5"))))));
        assertEquals(List.of("§6Cape", "§7Health: §a+5"), state.menuTooltip(3));
        assertEquals("Health: +5", state.menu().orElseThrow().item(3).orElseThrow().lore().getFirst());
        assertEquals(List.of(), state.menuTooltip(4));
        session.accept(new Facts.MenuOpened(2, GameText.of("Next"), 54));
        assertEquals(List.of(), state.menuTooltip(3));
        session.accept(new Facts.MenuClosed(2));
        assertEquals(List.of(), state.menuTooltip(3));
    }

    @Test
    void aRepaintKeepsTheIconsThatSayTheSame() {
        session.accept(new Facts.Location("mini1", "SKYBLOCK", null, "hub", null));
        var state = kernel.services().get(SkyblockState.class);
        session.accept(new Facts.MenuOpened(1, GameText.of("Test"), 54));
        session.accept(new Facts.MenuContents(1, List.of(icon(3, "Cape", 1), icon(4, "Boots", 1), icon(5, "Hat", 1))));
        var first = state.menu().orElseThrow().items();
        session.accept(new Facts.MenuContents(1, List.of(icon(3, "Cape", 1), icon(4, "Boots", 2), icon(5, "Hat", 1))));
        var second = state.menu().orElseThrow().items();
        assertSame(first.get(0), second.get(0));
        assertEquals(2, second.get(1).count());
        assertSame(first.get(2), second.get(2));
        session.accept(new Facts.MenuContents(1, List.of(icon(4, "Boots", 2), icon(5, "Hat", 1))));
        assertEquals(List.of(4, 5), state.menu().orElseThrow().items().stream().map(i -> i.slot()).toList());
        session.accept(new Facts.MenuOpened(2, GameText.of("Next"), 54));
        session.accept(new Facts.MenuContents(2, List.of(icon(3, "Cape", 1))));
        assertEquals(List.of("Cape"), state.menu().orElseThrow().items().stream().map(i -> i.name()).toList());
    }

    private static SlotItem icon(int slot, String name, int count) {
        return new SlotItem(slot, "minecraft:stone", "ID", count, GameText.of(name), List.of(GameText.of("A line")));
    }

    private static SlotItem slot(int index, String name, GameText... lore) {
        return new SlotItem(index, "minecraft:stone", null, 1, GameText.of(name), List.of(lore));
    }

    @Test
    void struckTextEndsAtAResetOrTheNextColour() {
        session.accept(new Facts.Location("mini1", "SKYBLOCK", null, "hub", null));
        session.accept(new Facts.MenuOpened(1, GameText.of("Test"), 54));
        session.accept(new Facts.MenuContents(1, List.of(slot(2, "Other", new GameText("x", "§mx")), slot(3, "Chest",
                new GameText("Cost: 5 Dungeon Chest Key x1", "§7Cost: §m5§r §5§mDungeon Chest §lKey§r x1"),
                new GameText("Kismet Feather", "§mKismet§a Feather"), new GameText("plain", "§7plain§"), new GameText("end", "§Mend§")))));
        var state = kernel.services().get(SkyblockState.class);
        assertEquals(List.of("5", "Dungeon Chest Key", "Kismet", "end§"), state.struckLore(3));
        assertEquals(List.of(), state.struckLore(4));
        session.accept(new Facts.MenuClosed(1));
        assertEquals(List.of(), state.struckLore(3));
    }

    @Test
    void latePacketsOfThePreviousMenuChangeNothing() {
        session.accept(new Facts.Location("mini1", "SKYBLOCK", null, "hub", null));
        session.accept(new Facts.MenuOpened(1, GameText.of("Pets"), 54));
        var state = kernel.services().get(SkyblockState.class);
        assertEquals("pets", session.values().get(SkyblockValues.MENU).orElseThrow());
        session.accept(new Facts.MenuOpened(2, GameText.of("Large Chest"), 54));
        assertEquals("storage_chest", state.menu().orElseThrow().type(), "observers know a plain chest");
        session.accept(new Facts.MenuContents(1, List.of(slot(3, "Bee"))));
        session.accept(new Facts.MenuClosed(1));
        assertEquals("Large Chest", state.menu().orElseThrow().title());
        assertEquals(List.of(), state.menu().orElseThrow().items());
        session.accept(new Facts.Location("lobby", "MAIN", null, null, null));
        assertTrue(state.menu().isEmpty());
        assertTrue(session.values().get(SkyblockValues.MENU).isEmpty());
        session.accept(new Facts.MenuContents(2, List.of(slot(3, "Bee"))));
        assertTrue(state.menu().isEmpty(), "outside SkyBlock a menu is nobody's business");
    }
}
