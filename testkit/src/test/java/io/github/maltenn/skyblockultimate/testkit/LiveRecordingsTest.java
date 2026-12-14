package io.github.maltenn.skyblockultimate.testkit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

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
