package io.github.maltenn.skyblockultimate.domain.profile;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.fail;

import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.core.Kernel;
import io.github.maltenn.skyblockultimate.domain.chat.ChatDispatcher;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.session.GameSession;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** On a warp the tab list names the profile three seconds before the chat says its id. */
class RememberedProfileTest {
    private static final String APPLE = "691d6a3b-23ea-4541-80b5-771facc73b16";
    private static final String PEAR = "791d6a3b-23ea-4541-80b5-771facc73b16";
    private final Map<String, String> kept = new HashMap<>();
    private final Kernel kernel = new Kernel(List.of(), (owner, stage, error) -> fail(error));
    private final GameSession session = new GameSession(kernel, new ChatDispatcher(kernel.clientThread(), kernel.features()));

    @BeforeEach
    void remember() {
        session.profileMemory(kept::get, kept::put);
    }

    private void arrive(String environment, String name) {
        session.accept(new Facts.Connection(true));
        session.accept(new Facts.HypixelHello(environment));
        session.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "hub", null));
        session.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, List.of(GameText.of("Info"), GameText.of("Profile: " + name))));
    }

    private void line(String id) {
        session.accept(new Facts.Chat(GameText.of("Profile ID: " + id), false));
    }

    private String id() {
        return session.values().get(SkyblockValues.PROFILE_ID).orElse("");
    }

    @Test
    void theNameTellsTheIdItHadLast() {
        arrive("PRODUCTION", "Apple");
        assertEquals("", id(), "never seen before");
        line(APPLE);
        arrive("PRODUCTION", "Pear");
        assertEquals("", id(), "another profile never seen before");
        line(PEAR);
        arrive("PRODUCTION", "Apple");
        assertEquals(APPLE, id());
        arrive("PRODUCTION", "Apple");
        assertEquals(APPLE, id());
    }

    @Test
    void theLineIsRight() {
        kept.put("Apple", PEAR);
        arrive("PRODUCTION", "Apple");
        assertEquals(PEAR, id());
        line(APPLE);
        assertEquals(APPLE, id());
        session.accept(new Facts.Connection(false));
        assertEquals(Map.of("Apple", APPLE), kept);
    }

    @Test
    void aDamagedOneIsNoId() {
        kept.put("Apple", "691d6a3b");
        arrive("PRODUCTION", "Apple");
        assertEquals("", id());
    }

    @Test
    void theAlphaNetworkHasNamesOfItsOwn() {
        kept.put("Apple", APPLE);
        arrive("BETA", "Apple");
        assertEquals("", id());
        line(PEAR);
        session.accept(new Facts.Connection(false));
        assertEquals(Map.of("Apple", APPLE, "alpha-Apple", PEAR), kept);
        arrive("BETA", "Apple");
        assertEquals("alpha-" + PEAR, id());
    }
}
