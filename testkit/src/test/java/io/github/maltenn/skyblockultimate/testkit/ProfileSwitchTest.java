package io.github.maltenn.skyblockultimate.testkit;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The tab list names the profile seconds before its id comes in chat. */
class ProfileSwitchTest {
    private static final String APPLE = "691d6a3b-23ea-4541-80b5-771facc73b16";
    private static final String PEAR = "791d6a3b-23ea-4541-80b5-771facc73b16";
    @TempDir Path folder;

    private void arrive(ReplayHarness game, String profile) {
        game.accept(new Facts.Connection(true));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini2A", "SKYBLOCK", null, "hub", null));
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY,
                Stream.of("Info", "Profile: " + profile).map(GameText::of).toList()));
    }

    @Test
    void nothingBeforeTheNewIdGoesToTheOldProfile() {
        var game = ReplayHarness.withServices(folder, () -> Instant.EPOCH);
        Tracker coins = game.services().trackers().tracker(Id.of("coins"));
        game.warp("mini1A", "hub", "Apple", APPLE);
        coins.add("net", 100);

        // An island change on the same profile keeps the counters and their session.
        arrive(game, "Apple");
        coins.add("net", 5);
        assertEquals(105, coins.session("net"));

        arrive(game, "Pear");
        coins.add("net", 7);
        coins.setLabel("last", "Pear's");
        game.accept(new Facts.Chat(GameText.of("You are playing on profile: Pear"), false));
        game.accept(new Facts.Chat(GameText.of("Profile ID: " + PEAR), false));
        assertEquals(0, coins.total("net"));

        game.warp("mini3A", "hub", "Apple", APPLE);
        assertEquals(105, coins.total("net"));
        assertEquals(Optional.empty(), coins.label("last"));
        assertEquals(List.of(), game.errors());
    }

    @Test
    void aRestartKnowsTheIdFromTheName() {
        var first = ReplayHarness.withServices(folder, () -> Instant.EPOCH);
        first.warp("mini1A", "hub", "Apple", APPLE);
        first.accept(new Facts.Connection(false));
        first.services().flush();

        var game = ReplayHarness.withServices(folder, () -> Instant.EPOCH);
        Tracker coins = game.services().trackers().tracker(Id.of("coins"));
        arrive(game, "Apple");
        coins.add("net", 7);
        game.warp("mini3A", "hub", "Apple", APPLE);
        assertEquals(7, coins.total("net"));
        game.forgetProfiles(true);
        arrive(game, "Apple");
        assertEquals(Optional.empty(), game.session().values().get(SkyblockValues.PROFILE_ID));
    }
}
