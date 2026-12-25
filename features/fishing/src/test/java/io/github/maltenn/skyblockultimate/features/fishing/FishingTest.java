package io.github.maltenn.skyblockultimate.features.fishing;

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
        assertEquals(List.of("title 2× Lord Jawbus!", "sound MOB"), harness.alerts());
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
        assertEquals(List.of("sound MOB"), harness.alerts());
    }

    @Test
    void countsCatchesAndCatchesSinceTheLastRare() {
        Values values = harness.kernel().services().get(Values.class);
        assertEquals(Optional.of(false), values.get(FishingTracker.ACTIVE));
        chat("A Squid appeared.");
        chat("Double Hook! You caught a Sea Walker.");
        chat("A Fire Eel slithers out from the depths.");
        assertEquals(Optional.of(4L), values.get(FishingTracker.CAUGHT_SESSION));
        assertEquals(Optional.of(4L), values.get(FishingTracker.SINCE_RARE));
        assertEquals(Optional.of(true), values.get(FishingTracker.ACTIVE));
        chat("You hear a massive rumble as Thunder emerges.");
        assertEquals(Optional.of(5L), values.get(FishingTracker.CAUGHT_SESSION));
        assertEquals(Optional.of(0L), values.get(FishingTracker.SINCE_RARE));
        assertEquals(Optional.of("Thunder"), values.get(FishingTracker.LAST_RARE));
    }

    @Test
    void trophyFishAlertsOnFirstCatchAndDiamond() {
        Values values = harness.kernel().services().get(Values.class);
        chat("TROPHY FISH! You caught a Moldfin SILVER.");
        chat("TROPHY FISH! You caught a Moldfin SILVER.");
        chat("TROPHY FISH! You caught an Obfuscated 1 DIAMOND.");
        assertEquals(List.of("title New: Moldfin SILVER", "sound LEVEL_UP", "title New: Obfuscated 1 DIAMOND", "sound RARE"),
                harness.alerts());
        assertEquals(Optional.of(3L), values.get(FishingTracker.TROPHY_TOTAL));
        assertEquals(Optional.of("Obfuscated 1 DIAMOND"), values.get(FishingTracker.TROPHY_LAST));
    }

    @Test
    void doubleTrophyCatchCountsTwice() {
        Values values = harness.kernel().services().get(Values.class);
        chat("\uE02A TROPHY FISH! You caught Mana Ray BRONZE x2!");
        assertEquals(Optional.of(2L), values.get(FishingTracker.TROPHY_TOTAL));
        assertEquals(Optional.of("Mana Ray BRONZE"), values.get(FishingTracker.TROPHY_LAST));
    }

    @Test
    void formattedTrophyUsesPlainTextAndSurvivesAnInterleavedDoubleHookNotice() {
        var values = harness.kernel().services().get(Values.class);
        chat("It's a Double Hook! Woot woot!");
        chat("");
        chat("A Reindrake forms from the depths.");
        assertEquals(Optional.of(2L), values.get(FishingTracker.CAUGHT_SESSION));
        harness.accept(new Facts.Chat(new GameText("\uE02A TROPHY FISH! You caught Blobfish BRONZE!",
                "§6\uE02A §r§6§lTROPHY FISH! §r§fYou caught §r§fBlobfish §r§8§lBRONZE§r§f!"), false));
        assertEquals(Optional.of("Blobfish BRONZE"), values.get(FishingTracker.TROPHY_LAST));
    }

    @Test
    void patternExamplesMatch() {
        List<io.github.maltenn.skyblockultimate.api.text.TextPattern> patterns = new ArrayList<>(FishingTracker.COMMON_CATCHES);
        patterns.add(FishingTracker.TROPHY);
        for (var pattern : patterns) {
            for (String example : pattern.examples()) {
                assertEquals(true, pattern.compiled().matcher(example).matches(), example);
            }
        }
    }

    @Test
    void bobberTimerAndBiteTitle() {
        harness.kernel().services().get(Settings.class).set(BiteAlert.TITLE, true);
        Values values = harness.kernel().services().get(Values.class);
        var bobber = values.publish(io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues.BOBBER_TENTHS);
        var bite = values.publish(io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues.BITE);
        bobber.set(123L);
        assertEquals(Optional.of(true), values.get(FishingTracker.ACTIVE), "casting shows the panel");
        bite.set(true);
        assertEquals(List.of("title !!!", "sound PING"), harness.alerts());
    }

    @Test
    void profileSwitchDropsTheOtherProfilesRareCatches() {
        Values values = harness.kernel().services().get(Values.class);
        chat("Profile ID: 691d6a3b-23ea-4541-80b5-771facc73b16");
        chat("You hear a massive rumble as Thunder emerges.");
        chat("TROPHY FISH! You caught a Moldfin SILVER.");
        assertEquals(Optional.of(1L), values.get(SeaCreatureAlerts.RARE_CATCHES));
        chat("Profile ID: 891d6a3b-23ea-4541-80b5-771facc73b17");
        assertEquals(Optional.of(0L), values.get(SeaCreatureAlerts.RARE_CATCHES));
        assertEquals(Optional.empty(), values.get(FishingTracker.LAST_RARE));
        assertEquals(Optional.empty(), values.get(FishingTracker.TROPHY_LAST));
        chat("Profile ID: 691d6a3b-23ea-4541-80b5-771facc73b16");
        assertEquals(Optional.of(1L), values.get(SeaCreatureAlerts.RARE_CATCHES));
    }

    @Test
    void theRareAlertFollowsTheListedCreatures() {
        Settings settings = harness.kernel().services().get(Settings.class);
        settings.set(SeaCreatureAlerts.ONLY, "squid, thunder");
        chat("What is this creature!?");
        assertEquals(List.of(), harness.alerts());
        chat("Double Hook!");
        chat("A Squid appeared.");
        assertEquals(List.of("title 2× Squid!", "sound MOB"), harness.alerts());
        settings.set(SeaCreatureAlerts.ONLY, "-jawbus");
        chat("A Squid appeared.");
        chat("You have angered a legendary creature... Lord Jawbus has arrived.");
        assertEquals(2, harness.alerts().size());
        chat("You hear a massive rumble as Thunder emerges.");
        assertEquals("title Thunder!", harness.alerts().get(2));
    }

    @Test
    void everyGoldTrophyFishOnlyOnRequest() {
        Settings settings = harness.kernel().services().get(Settings.class);
        String gold = "TROPHY FISH! You caught a Moldfin GOLD.";
        chat(gold);
        int before = harness.alerts().size();
        chat(gold);
        assertEquals(before, harness.alerts().size());
        settings.set(FishingTracker.GOLD_ALERTS, true);
        harness.ticks(100);
        chat(gold);
        assertTrue(harness.alerts().size() > before, harness.alerts().toString());
    }
}
