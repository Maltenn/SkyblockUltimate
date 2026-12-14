package io.github.maltenn.skyblockultimate.testkit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.EventPriority;
import io.github.maltenn.skyblockultimate.api.skyblock.SkillXpGained;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.guide.RecordingGuide;
import io.github.maltenn.skyblockultimate.domain.text.Confidence;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import io.github.maltenn.skyblockultimate.domain.text.UnparsedReport;
import java.io.IOException;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * Replays every recording from the live server in {@code src/test/resources/recordings/live/}
 * (made in game with {@code /sbu record}, player names scrubbed) through the readers.
 *
 * <p>It fails when a reader throws or when a pattern is marked verified without any live
 * recording containing it. It writes {@code build/reports/game-state/coverage.txt}: per pattern
 * how often the live recordings contain it, which unverified patterns they confirm (mark those
 * {@code VERIFIED}), and every text no reader recognised.
 */
class LiveRecordingsTest {
    @Test
    void repeatedCombatXpWithZeroTargetCountsOnce() {
        ReplayHarness harness = new ReplayHarness();
        List<SkillXpGained> gains = new ArrayList<>();
        harness.kernel().events().subscribe(Id.of("test"), SkillXpGained.class, EventPriority.NORMAL, gains::add);
        harness.accept(new Facts.Location("mini1", "SKYBLOCK", null, "hub", "Hub"));
        Recording xp = Recording.resource("/recordings/live/2026-12-14-combat-xp.jsonl");
        assertEquals(3, xp.facts().size());
        harness.play(xp);
        assertTrue(harness.errors().isEmpty());
        assertEquals(1, gains.size());
        SkillXpGained gain = gains.getFirst();
        assertEquals("Combat", gain.skill());
        assertEquals(14.9, gain.gained());
        assertEquals(720_909_385.0, gain.progress().orElseThrow());
        assertEquals(0.0, gain.needed().orElseThrow());
        assertEquals(0.0, gain.remaining().orElseThrow());
    }

    @Test
    void guidedSessionsTickTheChecklistWithoutDependingOnOlderRecordings() {
        PatternCatalog pending = new PatternCatalog();
        for (var entry : new ReplayHarness().session().patterns().entries()) {
            pending.add(entry.declared(), Confidence.UNVERIFIED, "replay as pending");
        }
        RecordingGuide guide = new RecordingGuide(pending, List.of());
        for (int i = 1; i <= 2; i++) {
            Recording recording = Recording.resource("/recordings/live/2026-12-14-guide-" + i + ".jsonl");
            assertTrue(recording.facts().stream().anyMatch(t -> t.fact() instanceof Facts.Scoreboard));
            for (var timed : recording.facts()) {
                guide.accept(timed.fact(), ignored -> {});
            }
            guide = new RecordingGuide(pending, guide.seen());
        }
        var captured = guide.seen().stream().map(id -> id.value()).toList();
        for (String key : List.of("sidebar.profile_mode", "sidebar.copper", "sidebar.motes",
                "menu.crafted_minions", "menu.wardrobe", "menu.accessory_bag", "menu.equipment_and_stats",
                "menu.party_finder", "menu.melody", "menu.harp", "menu.contacts", "menu.loadouts")) {
            assertTrue(captured.contains(key), key);
        }
    }

    @Test
    void liveRecordingsReplayCleanAndBackEveryVerifiedPattern() throws IOException, URISyntaxException {
        List<Recording> recordings = new ArrayList<>();
        URL folder = LiveRecordingsTest.class.getResource("/recordings/live");
        if (folder != null) {
            try (Stream<Path> files = Files.list(Path.of(folder.toURI()))) {
                files.filter(f -> f.toString().endsWith(".jsonl") || f.toString().endsWith(".jsonl.gz")).sorted().forEach(f -> recordings.add(Recording.read(f)));
            }
        }

        ReplayHarness harness = new ReplayHarness();
        for (Recording recording : recordings) {
            harness.play(recording);
        }
        PatternCoverage coverage = PatternCoverage.of(harness.session().patterns(), recordings);

        StringBuilder report = new StringBuilder();
        report.append("Live recordings: ").append(recordings.size()).append("\n\n");
        report.append("Ready to mark VERIFIED: ").append(coverage.readyToVerify()).append("\n\n");
        report.append(coverage.report()).append("\nNot recognised:\n");
        for (UnparsedReport.Entry entry : harness.session().unparsed().entries()) {
            report.append("  ").append(entry.source()).append(": ").append(entry.text()).append('\n');
        }
        Path out = Path.of("build", "reports", "game-state", "coverage.txt");
        Files.createDirectories(out.getParent());
        Files.writeString(out, report);

        assertTrue(harness.errors().isEmpty(), harness.errors().toString());
        assertEquals(List.of(), coverage.verifiedWithoutEvidence(),
                "patterns marked VERIFIED need a live recording that contains them");
    }
}
