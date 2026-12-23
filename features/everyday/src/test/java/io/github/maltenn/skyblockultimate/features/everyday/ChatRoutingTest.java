package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.core.custom.RuleSpec;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ChatRoutingTest {
    private Instant now = Instant.EPOCH;

    @Test
    void theDetectorPromptNeverReplacesTheFind(@TempDir Path folder) {
        var harness = ReplayHarness.withServices(folder, () -> now,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        harness.warp("mini1A", "crystal_hollows", "Apple", "00000000-0000-0000-0000-000000000001");
        var settings = harness.kernel().services().get(Settings.class);
        var filter = harness.services().chatFilter();
        var events = new ArrayList<Map<String, Object>>();
        harness.services().triggers().listen(ChatFilters.ROUTED.id(), events::add);
        settings.set(ChatFilters.METAL_ON, true);
        settings.set(ChatFilters.ROUTE_METAL, "toast");
        String first = "You found Treasurite with your Metal Detector!";
        String second = "You found Gemstone Powder x147 with your Metal Detector!";
        for (String line : List.of(first, "PICK IT UP!", second, "PICK IT UP!")) {
            assertTrue(filter.decide(line).hide(), line);
        }
        now = now.plusSeconds(1);
        harness.ticks(20);
        assertEquals(List.of(first, second), events.stream().map(event -> event.get("line")).toList());
        assertEquals(List.of(), harness.errors());
    }

    @Test
    void routesOnlyEnabledCategoriesAndPreservesDispatch(@TempDir Path folder) {
        var harness = ReplayHarness.withServices(folder, () -> now,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        harness.accept(new Facts.HypixelHello("PRODUCTION"));
        harness.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "hub", null));
        var settings = harness.kernel().services().get(Settings.class);
        var values = harness.kernel().services().get(Values.class);
        var filter = harness.services().chatFilter();
        var events = new ArrayList<Map<String, Object>>();
        harness.services().triggers().listen(ChatFilters.ROUTED.id(), events::add);
        String line = "+70 Event EXP";
        settings.set(ChatFilters.ROUTE_GUILD_EXP, "toast");
        assertTrue(filter.decide(line).keeps());
        settings.set(ChatFilters.WARPING_ON, true);
        assertTrue(filter.decide("Warping...").hide());
        assertTrue(values.get(Id.of("sbu.alert.line")).isEmpty());
        assertTrue(values.get(Id.of("sbu.alert.toast_0")).isEmpty());
        assertTrue(events.isEmpty());

        settings.set(ChatFilters.GUILD_EXP_ON, true);
        var seen = new ArrayList<String>();
        harness.chat().on(Id.of("test"), FilterPatterns.GUILD_EXP, match -> seen.add(line));
        harness.services().custom().putRule(RuleSpec.parse("xp", "chat \"Event EXP\" do title \"{message}\""));
        assertTrue(filter.decide(line).hide());
        harness.accept(new Facts.Chat(GameText.of(line), false));
        assertEquals(List.of(line), seen);
        assertEquals(Optional.of(line), values.get(Id.of("sbu.alert.title")));
        assertTrue(values.get(Id.of("sbu.alert.toast_0")).isPresent());
        assertTrue(values.get(Id.of("sbu.alert.toast_1")).isEmpty());
        assertTrue(filter.decide(line).hide());
        assertTrue(filter.decide(line).hide());
        assertEquals(List.of(Map.of("category", "guild_exp", "destination", "toast", "line", line)), events);
        settings.set(ChatFilters.ROUTE_WARPING, "action_bar");
        assertTrue(filter.decide("Warping...").hide());
        assertEquals(Optional.of("Warping..."), values.get(Id.of("sbu.alert.line")));
        assertEquals(Optional.of(1L), values.get(Id.of("sbu.alert.line_count")));
        assertTrue(values.get(ChatFilters.ROUTED).isEmpty());
        now = now.plusSeconds(1);
        harness.ticks(20);
        assertEquals(3, events.size());
        assertEquals(line + "  ×2", events.getLast().get("line"));
        assertEquals(Optional.of(4L), values.get(ChatFilters.ROUTED));
        assertEquals(Optional.of(5L), values.get(ChatFilters.HIDDEN));
        assertEquals(Optional.of("action_bar"), values.get(ChatFilters.LAST_ROUTE));
        assertTrue(harness.errors().isEmpty(), harness.errors().toString());
    }
}
