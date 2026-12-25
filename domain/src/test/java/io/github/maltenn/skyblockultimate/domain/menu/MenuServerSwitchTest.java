package io.github.maltenn.skyblockultimate.domain.menu;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.EventPriority;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.core.Kernel;
import io.github.maltenn.skyblockultimate.domain.chat.ChatDispatcher;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.domain.session.GameSession;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * A switch of servers with a menu open (#831). The game replaces the screen itself; what our panels read
 * must go as well, even when the close never arrives because the connection ended first.
 */
class MenuServerSwitchTest {
    private final Kernel kernel = new Kernel(List.of(), (owner, stage, error) -> fail(error));
    private final GameSession session = new GameSession(kernel,
            new ChatDispatcher(kernel.clientThread(), kernel.features()));

    private static Facts.MenuContents contents() {
        return new Facts.MenuContents(1, List.of(new SlotItem(3, "minecraft:stone", "CAPE", 1,
                GameText.of("Cape"), List.of())));
    }

    @Test
    void nothingOfTheOldMenuStays() {
        var changes = new ArrayList<MenuChanged>();
        kernel.events().subscribe(Id.of("test"), MenuChanged.class, EventPriority.NORMAL, changes::add);
        var state = kernel.services().get(SkyblockState.class);
        var location = new Facts.Location("mini1", "SKYBLOCK", null, "hub", null);
        session.accept(location);
        session.accept(new Facts.MenuOpened(1, GameText.of("Community Shop"), 54));
        session.accept(contents());
        assertTrue(session.values().get(SkyblockValues.MENU).isPresent());
        changes.clear();

        session.accept(new Facts.Connection(true));
        assertTrue(state.menu().isEmpty());
        assertTrue(session.menu().isEmpty());
        assertTrue(session.values().get(SkyblockValues.MENU).isEmpty());
        assertTrue(state.menuTooltip(3).isEmpty());
        assertEquals(1, changes.size());
        assertTrue(changes.getFirst().reset(), "features can tell it from a menu the player closed");

        // Late facts of the old menu change nothing on the new server.
        session.accept(new Facts.Location("mini2", "SKYBLOCK", null, "garden", null));
        session.accept(contents());
        session.accept(new Facts.MenuClosed(1));
        assertTrue(state.menu().isEmpty());
        assertEquals(1, changes.size());

        // The new server counts containers from one again.
        session.accept(new Facts.MenuOpened(1, GameText.of("Desk"), 54));
        assertEquals("Desk", state.menu().orElseThrow().title());
        assertTrue(state.menu().orElseThrow().items().isEmpty());
        assertFalse(changes.getLast().reset());
    }
}
