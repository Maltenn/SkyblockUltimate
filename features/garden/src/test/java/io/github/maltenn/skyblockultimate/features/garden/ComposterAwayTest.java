package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ComposterAwayTest {
    private static final String EMPTY = "Your Composter is empty";
    private final List<String> lines = new ArrayList<>();
    private Instant now = Instant.ofEpochSecond(1_800_000_000);
    private ReplayHarness game;
    private Values values;

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> now,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new)).showNotices();
        values = game.session().values();
        values.observe(ValueKey.of("sbu.alert.line", String.class), line -> line.ifPresent(lines::add));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        go("garden");
        game.accept(new Facts.Chat(GameText.of("Profile ID: 12345678-1234-1234-1234-123456789ab1"), false));
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, Stream.of("Info", "Composter:",
                " Organic Matter: 8000", " Fuel: 4000", " Time Left: 3m", " Stored Compost: 2").map(GameText::of).toList()));
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), game.errors());
    }

    private void go(String island) {
        game.accept(new Facts.Location("mini" + island, "SKYBLOCK", null, island, null));
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, List.of(GameText.of("Info"))));
    }

    private void pass(long seconds) {
        now = now.plusSeconds(seconds);
        game.ticks(20);
    }

    @Test
    void saysOnceElsewhereWhenItRunsDry() {
        long left = values.get(ComposterAway.LEFT).orElseThrow();
        assertTrue(left > 60, "left " + left);
        go("hub");
        pass(1);
        assertEquals(List.of(), lines);
        assertTrue(values.get(ComposterAway.LEFT).orElseThrow() > 0);
        go("mining_3");
        pass(left + 60);
        assertEquals(List.of(EMPTY), lines);
        assertEquals(0L, values.get(ComposterAway.LEFT).orElseThrow());
        go("hub");
        pass(60);
        assertEquals(List.of(EMPTY), lines);
    }

    @Test
    void oneFoundStoppedBeforeTheProfileIsKnownIsEmpty() {
        assertTrue(values.get(ComposterAway.LEFT).orElseThrow() > 0);
        go("hub");
        game.accept(new Facts.Connection(true));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        go("garden");
        assertTrue(values.get(SkyblockValues.PROFILE_ID).isEmpty());
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, Stream.of("Info", "Composter:",
                " Organic Matter: 0", " Fuel: 0", " Time Left: INACTIVE", " Stored Compost: 9").map(GameText::of).toList()));
        game.accept(new Facts.Chat(GameText.of("Profile ID: 12345678-1234-1234-1234-123456789ab1"), false));
        assertEquals(0L, values.get(ComposterCost.EMPTY_IN).orElseThrow());
        assertEquals(0L, values.get(ComposterAway.LEFT).orElseThrow());
    }

    @Test
    void oneThatWasEmptyBeforeIsNoNews() {
        now = now.plusSeconds(100_000);
        go("hub");
        pass(1);
        assertEquals(List.of(), lines);
    }

    private void composter(String matter, String fuel, String time) {
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, Stream.of("Info", "Composter:",
                " Organic Matter: " + matter, " Fuel: " + fuel, " Time Left: " + time, " Stored Compost: 2")
                .map(GameText::of).toList()));
    }

    private void refillsWithout(String... features) {
        for (String id : features) {
            game.kernel().settings().set(Setting.toggle(id + ".enabled", true), false);
        }
        game.kernel().features().refresh();
        long before = values.get(ComposterAway.LEFT).orElseThrow();
        composter("40000", "20000", "5m");
        assertTrue(values.get(ComposterCost.EMPTY_IN).isEmpty());
        long filled = values.get(ComposterAway.LEFT).orElseThrow();
        assertTrue(filled > 3 * before, before + " then " + filled);
        go("hub");
        pass(before + 120);
        assertEquals(List.of(), lines);
        pass(filled);
        assertEquals(List.of(EMPTY), lines);
        assertEquals(0L, values.get(ComposterAway.LEFT).orElseThrow());
    }

    @Test
    void aRefillCountsWithComposterCostsOff() {
        refillsWithout("garden.composter_cost");
    }

    @Test
    void aRefillCountsWithTheComposterFeatureOff() {
        refillsWithout("garden.composter");
    }
}
