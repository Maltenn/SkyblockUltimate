package io.github.maltenn.skyblockultimate.bench;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.domain.guide.RecordingGuide;
import io.github.maltenn.skyblockultimate.features.everyday.Advent;
import io.github.maltenn.skyblockultimate.features.everyday.Bingo;
import io.github.maltenn.skyblockultimate.features.everyday.CakeCounter;
import io.github.maltenn.skyblockultimate.features.everyday.Cakes;
import io.github.maltenn.skyblockultimate.features.everyday.PartyPanel;
import io.github.maltenn.skyblockultimate.features.everyday.QuickNav;
import io.github.maltenn.skyblockultimate.features.everyday.Raffle;
import io.github.maltenn.skyblockultimate.features.everyday.profile.ProfilePatterns;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The recording guide tells the player what to do for every pattern of every feature, not only what the game would say. */
class RecordingHintsTest {
    /** As in {@code GuideHost}: longer hints would be cut on the panel. */
    private static final int PANEL = 40;

    @Test
    void everyPatternSaysWhatToDo(@TempDir Path folder) {
        var game = ReplayHarness.withServices(folder, () -> Instant.parse("2026-12-14T12:00:00Z"),
                Bench.modules().toArray(ModuleDescriptor[]::new));
        Bench.preset(game, "everything");
        game.warp("mini1A", "hub", "Apple", "00000000-0000-0000-0000-000000000001").ticks(40);
        // What the client adds by itself (SkyblockUltimateClient, SbuCommands).
        var patterns = game.session().patterns();
        QuickNav.registerPatterns(patterns::observed);
        PartyPanel.registerPatterns(patterns::observed, patterns::unverified);
        Bingo.registerPatterns(patterns::observed, patterns::unverified);
        Raffle.registerPatterns(patterns::observed, patterns::unverified);
        Cakes.registerPatterns(patterns::observed, patterns::unverified);
        CakeCounter.registerPatterns(patterns::observed);
        Advent.registerPatterns(patterns::observed);
        ProfilePatterns.ALL.stream().filter(pattern -> !patterns.contains(pattern.key()))
                .forEach(pattern -> patterns.observed("profile", pattern));
        var guide = new RecordingGuide(patterns, List.of());
        assertTrue(guide.total() > 200, "the features brought their patterns: " + guide.total());
        assertEquals(List.of(), guide.withoutHint(),
                "add a line to domain/src/main/resources/skyblockultimate/recording-hints.tsv, or to its \"never\" lines");
        assertEquals(List.of(), guide.steps().stream().map(RecordingGuide.Step::hint).filter(h -> h.length() > PANEL).toList());
    }
}
