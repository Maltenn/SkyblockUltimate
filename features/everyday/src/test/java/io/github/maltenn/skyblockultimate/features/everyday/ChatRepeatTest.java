package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ChatRepeatTest {
    private ReplayHarness harness;
    private Settings settings;
    private Values values;

    @BeforeEach
    void start(@TempDir Path folder) {
        harness = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        harness.accept(new Facts.HypixelHello("PRODUCTION"));
        harness.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "hub", null));
        settings = harness.kernel().services().get(Settings.class);
        values = harness.kernel().services().get(Values.class);
    }

    @AfterEach
    void checkErrors() {
        assertTrue(harness.errors().isEmpty(), harness.errors().toString());
    }

    private void enable() {
        settings.set(ChatRepeat.ON, true);
    }

    @Test
    void offByDefaultAndReadsSettingsOnArrival() {
        var filter = harness.services().chatFilter();
        for (String line : List.of("alpha", "beta", "alpha", "   ")) assertTrue(filter.decide(line).keeps());
        assertTrue(values.get(ChatRepeat.HIDDEN).isEmpty());
        enable();
        assertTrue(filter.decide("alpha").keeps());
        assertTrue(filter.decide("alpha").keeps());
        assertTrue(filter.decide("   ").keeps());
        settings.set(ChatRepeat.BLANK_LINES, true);
        assertTrue(filter.decide("   ").hide());
        settings.set(ChatRepeat.ADJACENT, true);
        assertTrue(filter.decide("beta").keeps());
        assertTrue(filter.decide("beta").hide());
        assertTrue(filter.decide("beta", List.of("details")).keeps());
        settings.set(ChatRepeat.KEEP_HOVER, false);
        assertTrue(filter.decide("beta", List.of("details")).hide());
        assertTrue(filter.decide("ok").keeps());
        assertTrue(filter.decide("ok").keeps());
        assertEquals(Optional.of(2L), values.get(ChatRepeat.HIDDEN));
    }

    @Test
    void theSwitchTurnsItOffAgain() {
        enable();
        var filter = harness.services().chatFilter();
        settings.set(ChatRepeat.ADJACENT, true);
        assertTrue(filter.decide("alpha").keeps());
        assertTrue(filter.decide("alpha").hide());
        settings.set(ChatRepeat.ON, false);
        assertTrue(filter.decide("alpha").keeps());
        assertTrue(values.get(ChatRepeat.HIDDEN).isEmpty());
        enable();
        assertTrue(filter.decide("alpha").keeps(), "a new count");
        assertTrue(filter.decide("alpha").hide());
        assertEquals(Optional.of(1L), values.get(ChatRepeat.HIDDEN));
    }

    @Test
    void hiddenCopiesStillReachReaders() {
        enable();
        var filter = harness.services().chatFilter();
        var seen = new ArrayList<String>();
        String line = FilterPatterns.GUILD_EXP.examples().getFirst();
        harness.chat().on(Id.of("test"), FilterPatterns.GUILD_EXP, match -> seen.add(line));
        assertTrue(filter.decide(line).keeps());
        harness.accept(new Facts.Chat(GameText.of(line), false));
        assertTrue(filter.decide("other").keeps());
        harness.accept(new Facts.Chat(GameText.of("other"), false));
        assertTrue(filter.decide(line).hide());
        harness.accept(new Facts.Chat(GameText.of(line), false));
        assertEquals(List.of(line, line), seen);
        assertEquals(Optional.of(1L), values.get(ChatRepeat.HIDDEN));
        assertEquals(Optional.of(line), values.get(ChatRepeat.LAST_LINE));
        assertEquals(Optional.of(2L), values.get(ChatRepeat.LAST_COUNT));
    }

    @Test
    void burstIncludesAdjacentCopiesAndUsesTheFullLine() {
        enable();
        settings.set(ChatRepeat.BURST, 3L);
        var events = new ArrayList<Map<String, Object>>();
        harness.services().triggers().listen(ChatRepeat.BURST_TRIGGER, events::add);
        var filter = harness.services().chatFilter();
        String line = "a".repeat(121);
        assertTrue(filter.decide(line).keeps());
        assertTrue(filter.decide(line).keeps());
        assertTrue(events.isEmpty());
        assertTrue(filter.decide("other").keeps());
        assertTrue(filter.decide(line).hide());
        assertEquals(List.of(Map.of("line", line, "count", 3L)), events);
        assertTrue(filter.decide(line).keeps());
        assertEquals(1, events.size());
        assertEquals(Optional.of("a".repeat(120)), values.get(ChatRepeat.LAST_LINE));
        assertEquals(Optional.of(4L), values.get(ChatRepeat.LAST_COUNT));
    }

    @Test
    void categoryHidesAreNotCountedAgain() {
        enable();
        settings.set(ChatFilters.GUILD_EXP_ON, true);
        var filter = harness.services().chatFilter();
        String line = FilterPatterns.GUILD_EXP.examples().getFirst();
        assertTrue(filter.decide(line).hide());
        assertTrue(filter.decide("other").keeps());
        assertTrue(filter.decide(line).hide());
        harness.ticks(20);
        assertEquals(Optional.of(2L), values.get(ChatFilters.HIDDEN));
        assertEquals(Optional.of(0L), values.get(ChatRepeat.HIDDEN));
        assertTrue(values.get(ChatRepeat.LAST_COUNT).isEmpty());
    }
}
