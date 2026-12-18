package io.github.maltenn.skyblockultimate.features.fishing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter.Decision;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CompactCatchTest {
    private static final String HOOK = "It's a Double Hook! Woot woot!";
    private static final String RESTORED = "chat [SBU] " + HOOK;
    private static final String HYDRA = "The Water Hydra has come to test your strength.";
    private static final String LEECH = "Gross! A Sea Leech!";
    private static final String PARTY = "Party > [MVP+] Someone: Gross! A Sea Leech!";
    private Instant now = Instant.EPOCH;
    private ReplayHarness game;
    private Settings settings;

    private ReplayHarness replay(Path folder) {
        var replay = ReplayHarness.withServices(folder, () -> now, new GeneratedModule().modules().stream()
                .map(m -> new ModuleDescriptor(m.id(), m.dependsOn(), m.features().stream()
                        .filter(f -> List.of("fishing.compact_catch", "fishing.species").contains(f.id().value()))
                        .toList())).toArray(ModuleDescriptor[]::new));
        replay.accept(new Facts.HypixelHello("PRODUCTION"));
        replay.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "hub", null));
        return replay;
    }

    @BeforeEach
    void start(@TempDir Path folder) {
        game = replay(folder);
        settings = game.kernel().services().get(Settings.class);
    }

    @AfterEach
    void noErrors() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private Decision decide(String text) {
        return game.services().chatFilter().decide(text);
    }

    private void waitTwoSeconds() {
        now = now.plusSeconds(2);
        game.ticks(40);
    }

    @Test
    void singleInlineAndAlternate() {
        var single = decide(LEECH);
        assertFalse(single.spans().isEmpty());
        assertEquals("Caught Sea Leech", single.replacement().orElseThrow());
        assertEquals(LEECH, single.hover().orElseThrow());
        assertEquals("Caught 2× Squid", decide("Double Hook! A Squid appeared.").replacement().orElseThrow());
        assertEquals(Decision.HIDE, decide("Woah! A Double Hook!"));
        assertEquals("Caught 2× Sea Leech", decide(LEECH).replacement().orElseThrow());
    }

    @Test
    void partyDoesNotInterruptInclusiveOneSecondWindow() {
        assertEquals(Decision.HIDE, decide(HOOK));
        assertTrue(decide(PARTY).keeps());
        now = now.plusSeconds(1);
        game.ticks(20);
        var catchLine = decide(HYDRA);
        assertEquals("Caught 2× Water Hydra", catchLine.replacement().orElseThrow());
        assertEquals(HOOK + "\n" + HYDRA, catchLine.hover().orElseThrow());
        waitTwoSeconds();
        assertTrue(game.alerts().isEmpty());
    }

    @Test
    void timeoutRestoresOnlyOnce() {
        assertEquals(Decision.HIDE, decide(HOOK));
        waitTwoSeconds();
        assertEquals(List.of(RESTORED), game.alerts());
        assertEquals("Caught Water Hydra", decide(HYDRA).replacement().orElseThrow());
    }

    @Test
    void trophyAndLootRestoreImmediately() {
        for (String line : List.of("TROPHY FISH! You caught Lavahorse SILVER!", "GOOD CATCH! You caught a Raw Fish!")) {
            assertEquals(Decision.HIDE, decide(HOOK));
            assertTrue(decide(line).keeps());
            assertEquals("Caught Sea Leech", decide(LEECH).replacement().orElseThrow());
        }
        assertEquals(2, game.alerts().size());
        waitTwoSeconds();
        assertEquals(List.of(RESTORED, RESTORED), game.alerts());
    }

    @Test
    void optionsApplyOnNextLine() {
        settings.set(CompactCatch.SHORTEN, false);
        assertTrue(decide(LEECH).keeps());
        decide(HOOK);
        assertEquals("2× " + LEECH, decide(LEECH).replacement().orElseThrow());
        settings.set(CompactCatch.SHORTEN, true);
        settings.set(CompactCatch.KEEP_RARE, true);
        assertTrue(decide(HYDRA).keeps());
        decide(HOOK);
        assertEquals("2× " + HYDRA, decide(HYDRA).replacement().orElseThrow());
        settings.set(CompactCatch.HOVER, false);
        assertTrue(decide(LEECH).hover().isEmpty());
        decide(HOOK);
        settings.set(CompactCatch.DOUBLE_HOOK, false);
        assertTrue(decide(HOOK).keeps());
        assertEquals("Caught Sea Leech", decide(LEECH).replacement().orElseThrow());
        settings.set(CompactCatch.DOUBLE_HOOK, true);
        decide(HOOK);
        settings.set(CompactCatch.ENABLED, false);
        assertTrue(decide(HOOK).keeps());
        assertTrue(decide(LEECH).keeps());
        waitTwoSeconds();
        assertTrue(game.alerts().isEmpty());
    }

    @Test
    void catchConsumedByEarlierRuleDoesNotResurrectHook() {
        decide(HOOK);
        game.accept(new Facts.Chat(GameText.of(HOOK), false));
        game.accept(new Facts.Chat(GameText.of(HYDRA), false));
        waitTwoSeconds();
        assertFalse(game.alerts().contains(RESTORED));
        assertEquals("Caught Sea Leech", decide(LEECH).replacement().orElseThrow());
    }

    @Test
    void alternateArmsTrackerAndServerChangeDiscardsPending() {
        String alternate = "Whoa! A Double Hook!";
        for (String line : List.of(alternate, LEECH)) {
            decide(line);
            game.accept(new Facts.Chat(GameText.of(line), false));
        }
        var values = game.kernel().services().get(Values.class);
        assertEquals(1L, values.get(SeaCreatureSpecies.DOUBLE_HOOKS).orElseThrow());
        decide(HOOK);
        game.accept(new Facts.Location("mini2B", "SKYBLOCK", null, "crimson_isle", null));
        assertEquals("Caught Sea Leech", decide(LEECH).replacement().orElseThrow());
        waitTwoSeconds();
        assertFalse(game.alerts().contains(RESTORED));
    }

    @Test
    void rawFactsGiveIdenticalCountsWithDisplayOnAndOff(@TempDir Path second) {
        var plain = replay(second);
        plain.kernel().services().get(Settings.class).set(CompactCatch.ENABLED, false);
        for (String line : List.of(LEECH, HOOK, PARTY, HYDRA)) {
            var fact = new Facts.Chat(GameText.of(line), false);
            assertEquals(line.equals(PARTY), decide(line).keeps());
            assertTrue(plain.services().chatFilter().decide(line).keeps());
            game.accept(fact);
            plain.accept(fact);
        }
        var active = game.kernel().services().get(Values.class);
        var baseline = plain.kernel().services().get(Values.class);
        assertEquals(1L, active.get(SeaCreatureSpecies.DOUBLE_HOOKS).orElseThrow());
        assertEquals(3L, active.get(SeaCreatureSpecies.TOTAL).orElseThrow());
        for (var key : List.of(SeaCreatureSpecies.TOTAL, SeaCreatureSpecies.LAST_TOTAL, SeaCreatureSpecies.DOUBLE_HOOKS)) {
            assertEquals(baseline.get(key), active.get(key));
        }
        var counts = game.services().trackers().tracker(SeaCreatureSpecies.TRACKER);
        var unchanged = plain.services().trackers().tracker(SeaCreatureSpecies.TRACKER);
        for (var species : SeaCreatureCatalog.all()) {
            assertEquals(unchanged.total(species.counter()), counts.total(species.counter()), species.name());
        }
        assertTrue(plain.errors().isEmpty(), plain.errors().toString());
    }
}
