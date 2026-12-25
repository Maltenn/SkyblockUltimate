package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.command.CommandOffers.Keys;
import io.github.maltenn.skyblockultimate.api.command.CommandOffers.Kind;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.core.command.CommandOfferRegistry;
import io.github.maltenn.skyblockultimate.core.command.CommandOfferRegistry.Press;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CommandRetryTest {
    private static final String REFUSED = "You may only use this command after 4s on the server!";
    @TempDir Path folder;
    private Instant now = Instant.parse("2026-12-01T00:00:00Z");
    private ReplayHarness game;
    private CommandOfferRegistry offers;
    private final List<String> sent = new ArrayList<>();

    @BeforeEach
    void start() {
        game = ReplayHarness.withServices(folder, () -> now, new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        offers = game.services().commandOffers();
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "hub", null));
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), game.errors());
    }

    private void refuse() {
        game.accept(new Facts.Chat(GameText.of(REFUSED), false));
    }

    private void advance(long millis) {
        now = now.plusMillis(millis);
        game.ticks(4);
    }

    private String command() {
        return game.session().values().get(CommandRetry.COMMAND).orElse("");
    }

    private long left() {
        return game.session().values().get(CommandRetry.SECONDS_LEFT).orElse(-1L);
    }

    @Test
    void countsFromJoiningTheServerAndWaitsForThePress() {
        advance(1500);
        offers.left("warp garden");
        refuse();
        assertEquals("/warp garden", command());
        assertEquals(3, left());
        offers.keys(new Keys("", "R"));
        offers.seen(Kind.SEND_AGAIN, true);
        advance(1000);
        assertEquals(Press.WAIT, offers.press(Kind.SEND_AGAIN, sent::add));
        advance(1600);
        assertEquals(0, left());
        assertTrue(sent.isEmpty(), "nothing goes out by itself");
        assertEquals(Press.SENT, offers.press(Kind.SEND_AGAIN, sent::add));
        assertEquals(List.of("warp garden"), sent);
        assertEquals("", command());
    }

    @Test
    void refusedAgainWaitsAnotherSecond() {
        advance(9000);
        offers.left("warp garden");
        refuse();
        assertEquals(1, left());
    }

    @Test
    void theCardLeavesSoonWithoutAKey() {
        offers.left("warp garden");
        refuse();
        advance(5900);
        assertEquals(0, left());
        advance(200);
        assertEquals("", command());
        offers.keys(new Keys("", "R"));
        offers.left("warp garden");
        refuse();
        advance(9000);
        assertEquals("/warp garden", command());
        advance(3000);
        assertEquals("", command());
        assertEquals(Press.NOTHING, offers.press(Kind.SEND_AGAIN, sent::add));
    }

    @Test
    void anOldCommandWasNotRefused() {
        refuse();
        assertEquals("", command());
        offers.left("warp garden");
        advance(6000);
        refuse();
        assertEquals("", command());
    }

    @Test
    void aWarpEndsIt() {
        offers.left("warp garden");
        refuse();
        game.warp("mini2", "garden", "Apple", "id-1");
        assertEquals("", command());
        assertTrue(offers.offering(Kind.SEND_AGAIN).isEmpty());
        refuse();
        assertEquals("", command());
    }

    @Test
    void typingItAgainEndsIt() {
        offers.left("warp garden");
        refuse();
        offers.left("p list");
        assertEquals("/warp garden", command());
        offers.left("warp garden");
        assertEquals("", command());
    }

    @Test
    void playersCannotFakeIt() {
        offers.left("warp garden");
        game.accept(new Facts.Chat(GameText.of("[MVP+] Bob: " + REFUSED), false));
        assertEquals("", command());
    }
}
