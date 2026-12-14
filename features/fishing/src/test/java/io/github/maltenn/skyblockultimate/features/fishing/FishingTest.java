package io.github.maltenn.skyblockultimate.features.fishing;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Rare sea creature alerts through the real wiring. */
class FishingTest {
    @TempDir
    Path folder;

    private ReplayHarness harness;

    @BeforeEach
    void start() {
        List<ModuleDescriptor> modules = new GeneratedModule().modules();
        harness = ReplayHarness.withServices(folder, (InstantSource) () -> Instant.parse("2026-12-14T12:00:00Z"),
                modules.toArray(ModuleDescriptor[]::new));
        harness.accept(new Facts.HypixelHello("PRODUCTION"));
        harness.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "crimson_isle", null));
    }

    private void chat(String text) {
        harness.accept(new Facts.Chat(GameText.of(text), false));
    }

    @Test
    void alertsAndCountsARareCatch() {
        List<Map<String, Object>> fired = new ArrayList<>();
        harness.services().triggers().listen(Id.of("fishing.rare_catch"), fired::add);
        chat("You caught a Squid.");
        assertEquals(List.of(), harness.alerts());
        chat("Double Hook! You have angered a legendary creature... Lord Jawbus has arrived.");
        assertEquals(List.of("title Lord Jawbus!", "sound BELL"), harness.alerts());
        assertEquals(List.of(Map.of("creature", "Lord Jawbus")), fired);
        assertEquals(Optional.of(1L), harness.kernel().services().get(Values.class).get(SeaCreatureAlerts.RARE_CATCHES));
    }

    @Test
    void everyCreatureMatchesItsOwnExamples() {
        for (SeaCreatureAlerts.Creature creature : SeaCreatureAlerts.CREATURES) {
            for (String example : creature.pattern().examples()) {
                assertEquals(true, creature.pattern().compiled().matcher(example).matches(), creature.name() + ": " + example);
            }
        }
    }

    @Test
    void titleAndSoundCanBeSwitchedOff() {
        Settings settings = harness.kernel().services().get(Settings.class);
        settings.set(SeaCreatureAlerts.TITLE, false);
        chat("What is this creature!?");
        assertEquals(List.of("sound BELL"), harness.alerts());
    }
}
