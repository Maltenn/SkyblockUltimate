package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ChatRadioTest {
    private static final String WEAK = "Your radio is weak. Find another enjoyer to boost it.";
    private static final String STRONG = "Your radio signal is strong!";
    private static final String LOST = "Your radio lost signal. There's too many enjoyers on this channel.";

    private Instant now = Instant.EPOCH;
    private ReplayHarness harness;
    private Settings settings;
    private Values values;

    @BeforeEach
    void start(@TempDir Path folder) {
        harness = ReplayHarness.withServices(folder, () -> now,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        harness.accept(new Facts.HypixelHello("PRODUCTION"));
        harness.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "combat_3", null));
        settings = harness.kernel().services().get(Settings.class);
        values = harness.kernel().services().get(Values.class);
    }

    private void hidden(String... lines) {
        for (String line : lines) assertTrue(harness.services().chatFilter().decide(line).hide(), line);
    }

    private void shown(String... lines) {
        for (String line : lines) assertTrue(harness.services().chatFilter().decide(line).keeps(), line);
    }

    @Test
    void offAndQuietShowEveryLine() {
        shown(WEAK, WEAK, STRONG, LOST, LOST);
        settings.set(ChatFilters.PRESET, "quiet");
        shown(WEAK, WEAK, STRONG, LOST, LOST);
    }

    @Test
    void anyFirstLineIsTheBaseline() {
        settings.set(ChatFilters.RADIO_ON, true);
        for (String first : List.of(WEAK, STRONG, LOST)) {
            harness.warp("mini2B", "combat_3", "Apple", "691d6a3b-23ea-4541-80b5-771facc73b16");
            hidden(first, first);
        }
    }

    @Test
    void onlyTheFirstLineOfADropShows() {
        settings.set(ChatFilters.RADIO_ON, true);
        hidden(WEAK, WEAK, STRONG, STRONG);
        shown(LOST);
        hidden(LOST, LOST);
        shown(WEAK);
        hidden(WEAK, STRONG);
        shown(WEAK);
        hidden(WEAK);
        harness.ticks(20);
        assertEquals(Optional.of(9L), values.get(ValueKey.of("chat_filter.hidden_radio", Long.class)));
    }

    @Test
    void aWarpStartsFromANewBaseline() {
        settings.set(ChatFilters.RADIO_ON, true);
        hidden(STRONG);
        harness.warp("mini2B", "hub", "Apple", "691d6a3b-23ea-4541-80b5-771facc73b16");
        hidden(WEAK, WEAK, STRONG);
        shown(LOST);
        harness.warp("mini3C", "combat_3", "Apple", "691d6a3b-23ea-4541-80b5-771facc73b16");
        hidden(LOST);
    }

    @Test
    void switchingOnKeepsTheStateAlreadySeen() {
        shown(STRONG);
        settings.set(ChatFilters.RADIO_ON, true);
        shown(LOST);
        hidden(LOST);
    }

    @Test
    void routesRepeatsButKeepsADropInChat() {
        settings.set(ChatFilters.RADIO_ON, true);
        settings.set(ChatFilters.ROUTE_RADIO, "action_bar");
        hidden(STRONG);
        assertEquals(Optional.of(STRONG), values.get(Id.of("sbu.alert.line")));
        now = now.plusSeconds(2);
        shown(LOST);
        assertEquals(Optional.of(STRONG), values.get(Id.of("sbu.alert.line")));
        hidden(LOST);
        assertEquals(Optional.of(LOST), values.get(Id.of("sbu.alert.line")));
    }

    @Test
    void quotedAndPartialLinesStayAndDoNotCountAsAState() {
        settings.set(ChatFilters.RADIO_ON, true);
        hidden(STRONG);
        for (String line : List.of(WEAK, STRONG, LOST)) {
            shown("[MVP+] Someone: " + line, "Party > Someone: " + line, "From Someone: " + line, line + " lol");
        }
        shown("Your radio is weak.", "Your radio is great!");
        hidden(STRONG);
        shown(LOST);
    }
}
