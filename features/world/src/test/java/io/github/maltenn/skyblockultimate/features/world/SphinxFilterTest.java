package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter.*;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SphinxFilterTest {
    @Test
    void decoratesOnlyTheMatchingOption(@TempDir Path folder) {
        var game = ReplayHarness.withServices(folder, () -> Instant.EPOCH);
        var filter = new SphinxFilter(game.kernel().services().get(SkyblockState.class), () -> Instant.EPOCH);
        var lines = List.of("Question", "Which of these is NOT a type of Gemstone?", "A) Ruby");
        String correct = "   B) Prismite  ";
        for (var line : lines) assertTrue(filter.decide(line).keeps());
        assertTrue(filter.decide(correct).keeps());
        filter.active(true);
        for (var line : lines) assertTrue(filter.decide(line).keeps());
        var mark = filter.decide(correct);
        assertTrue(mark.decorates());
        assertEquals(List.of(new Insert(correct.length(), List.of(new Span(" ✔", 0x55FF55, false)),
                Optional.empty())), mark.inserts());
        for (var line : List.of(correct, "C) Slime", "Click your response to answer!", "Wrong answer!", correct))
            assertTrue(filter.decide(line).keeps());
        for (var line : lines) filter.decide(line);
        filter.active(false);
        filter.active(true);
        assertTrue(filter.decide(correct).keeps());
        assertTrue(game.errors().isEmpty());
    }
}
