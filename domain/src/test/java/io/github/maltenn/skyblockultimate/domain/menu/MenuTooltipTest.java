package io.github.maltenn.skyblockultimate.domain.menu;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.fail;

import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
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
}
