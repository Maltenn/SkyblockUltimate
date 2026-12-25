package io.github.maltenn.skyblockultimate.domain.session;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.core.Kernel;
import io.github.maltenn.skyblockultimate.domain.chat.ChatDispatcher;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import java.util.List;
import org.junit.jupiter.api.Test;

class AlphaNetworkTest {
    private static final String ID = "691d6a3b-23ea-4541-80b5-771facc73b16";
    private final Kernel kernel = new Kernel(List.of(), (owner, stage, error) -> fail(error));
    private final GameSession session = new GameSession(kernel,
            new ChatDispatcher(kernel.clientThread(), kernel.features()));

    private void join() {
        session.accept(new Facts.Location("mini1", "SKYBLOCK", null, "hub", null));
        session.accept(new Facts.Chat(GameText.of("Profile ID: " + ID), false));
    }

    private void check(boolean alpha, String environment) {
        assertEquals(alpha, session.values().get(SkyblockValues.ALPHA).orElseThrow());
        assertEquals(environment, session.values().get(SkyblockValues.ENVIRONMENT).orElseThrow());
        assertEquals(alpha ? "alpha-" + ID : ID, session.values().get(SkyblockValues.PROFILE_ID).orElseThrow());
    }

    @Test void connectionLifetime() {
        session.accept(new Facts.HypixelHello("BETA"));
        assertTrue(session.values().get(SkyblockValues.ALPHA).orElseThrow());
        join();
        check(true, "beta");
        session.accept(new Facts.Location("lobby", "LOBBY", null, null, null));
        assertTrue(session.values().get(SkyblockValues.ALPHA).orElseThrow());
        session.accept(new Facts.Connection(false));
        assertTrue(session.values().get(SkyblockValues.ALPHA).isEmpty());
        assertTrue(session.values().get(SkyblockValues.ENVIRONMENT).isEmpty());
        session.accept(new Facts.Connection(true));
        session.accept(new Facts.HypixelHello("PRODUCTION"));
        join();
        check(false, "production");
    }

    @Test void lobbyKind() {
        session.accept(new Facts.HypixelHello("PRODUCTION"));
        lobby("", "lobby", "MAIN", null);
        lobby("lobby", "dynamiclobby1A", "MAIN", "lobby17");
        lobby("bedwarslobby", "dynamiclobby2B", "BEDWARS", "bedwarslobby3");
        lobby("", "mini3C", "BEDWARS", null);
        lobby("swlobby", "dynamiclobby4D", "SKYWARS", "swlobby1");
        lobby("", "mini5E", "SKYBLOCK", null);
        lobby("lobby", "dynamiclobby1A", "MAIN", "lobby1");
        lobby("", "limbo", null, null);
        lobby("lobby", "dynamiclobby1A", "MAIN", "lobby1");
        session.accept(new Facts.Connection(true));
        assertTrue(session.values().get(SkyblockValues.LOBBY).isEmpty());
    }

    private void lobby(String expected, String server, String type, String name) {
        session.accept(new Facts.Location(server, type, name, null, null));
        assertEquals(expected, session.values().get(SkyblockValues.LOBBY).orElse(""));
    }

    @Test void lateHello() {
        join();
        assertEquals(ID, session.values().get(SkyblockValues.PROFILE_ID).orElseThrow());
        session.accept(new Facts.HypixelHello("TEST"));
        check(true, "test");
    }

    private void board(String footer) {
        session.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of(footer))));
    }

    @Test void sidebarOverrideSticksOnlyForThisConnection() {
        session.accept(new Facts.HypixelHello("PRODUCTION"));
        join();
        board("alpha.hypixel.net");
        check(true, "production");
        board("www.hypixel.net");
        session.accept(new Facts.HypixelHello("PRODUCTION"));
        check(true, "production");
        assertTrue(session.networkStatus().contains("alphaFromFooter=1"));
        session.accept(new Facts.Connection(false));
        session.accept(new Facts.HypixelHello("PRODUCTION"));
        join();
        board("www.hypixel.net");
        check(false, "production");
    }

    @Test void sidebarBeforeLocationWithoutHello() {
        board("ALPHA.HYPIXEL.NET");
        join();
        assertTrue(session.values().get(SkyblockValues.ENVIRONMENT).isEmpty());
        assertTrue(session.values().get(SkyblockValues.ALPHA).orElseThrow());
        session.accept(new Facts.HypixelHello("PRODUCTION"));
        check(true, "production");
    }
}
