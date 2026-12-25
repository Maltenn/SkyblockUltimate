package io.github.maltenn.skyblockultimate.domain.session;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.core.Kernel;
import io.github.maltenn.skyblockultimate.domain.chat.ChatDispatcher;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class ServerHopTest {
    private final Kernel kernel = new Kernel(List.of(), (owner, stage, error) -> fail(error));
    private final GameSession session = new GameSession(kernel,
            new ChatDispatcher(kernel.clientThread(), kernel.features()));

    private void location(String server, String type) {
        session.accept(new Facts.Location(server, type, null, "hub", null));
    }

    private void board(String server) {
        session.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("12/14/26 " + server))));
    }

    private Optional<String> layout() {
        return session.values().get(SkyblockValues.MINESHAFT_LAYOUT);
    }

    @Test void aRoomAfterTheServerIdDoesNotHideTheServer() {
        location("mega4F", "SKYBLOCK");
        board("m4F 830,-420");
        assertEquals("m4F", session.values().get(SkyblockValues.SERVER).orElseThrow());
        assertTrue(layout().isEmpty());
    }

    @Test void theLayoutEndsWithItsServer() {
        location("mini1A", "SKYBLOCK");
        board("m1A JASP_C");
        assertEquals("m1A", session.values().get(SkyblockValues.SERVER).orElseThrow());
        assertEquals(Optional.of("JASP_C"), layout());
        var changes = new ArrayList<Optional<String>>();
        session.values().observe(SkyblockValues.MINESHAFT_LAYOUT, changes::add);
        location("mini2B", "SKYBLOCK");
        assertTrue(layout().isEmpty());
        board("m2B JASP_C");
        board("m3C JASP_C");
        assertEquals(List.of(Optional.empty(), Optional.of("JASP_C"), Optional.empty(), Optional.of("JASP_C")), changes);
        location("lobby3", "MAIN");
        assertTrue(layout().isEmpty());
    }

    @Test void aLoginKeepsWhatTheSidebarSaidFirst() {
        board("m1A LITT_L");
        location("mini1A", "SKYBLOCK");
        assertEquals(Optional.of("LITT_L"), layout());
    }

    @Test void theNewServerIsKnownBeforeItsSidebar() {
        location("mini1A", "SKYBLOCK");
        assertEquals("m1A", session.values().get(SkyblockValues.SERVER).orElseThrow());
        board("m1A");
        var changes = new ArrayList<Optional<String>>();
        session.values().observe(SkyblockValues.SERVER, changes::add);
        location("mini13DV", "SKYBLOCK");
        assertEquals(List.of(Optional.of("m13DV")), changes);
        board("m13DV");
        assertEquals(1, changes.size());
        location("mega7B", "SKYBLOCK");
        assertEquals("m13DV", session.values().get(SkyblockValues.SERVER).orElseThrow());
        location("lobby3", "MAIN");
        assertTrue(session.values().get(SkyblockValues.SERVER).isEmpty());
    }

    @Test void aTabListThatCameFirstIsReadOnceTheLocationIsKnown() {
        var state = kernel.services().get(SkyblockState.class);
        session.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, List.of(GameText.of("Info"), GameText.of("Pet:"),
                GameText.of(" [Lvl 100] Bee"))));
        assertTrue(state.tabList().widget("Pet").isEmpty());
        location("mini1A", "SKYBLOCK");
        assertTrue(state.tabList().widget("Pet").isPresent());
        location("lobby3", "MAIN");
        assertTrue(state.tabList().widget("Pet").isEmpty());
        session.accept(new Facts.Connection(false));
        location("mini1A", "SKYBLOCK");
        assertTrue(state.tabList().widget("Pet").isEmpty(), "the list of the connection before is gone");
    }

    @Test void limboIsLeftWithTheNextServer() {
        location("limbo", null);
        assertEquals(true, session.values().get(SkyblockValues.LIMBO).orElseThrow());
        location("mini1A", "SKYBLOCK");
        assertTrue(session.values().get(SkyblockValues.LIMBO).isEmpty());
        location("limbo", null);
        session.accept(new Facts.Connection(false));
        assertTrue(session.values().get(SkyblockValues.LIMBO).isEmpty());
    }
}
