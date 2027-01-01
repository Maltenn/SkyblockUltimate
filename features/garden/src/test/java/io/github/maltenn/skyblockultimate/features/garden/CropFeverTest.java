package io.github.maltenn.skyblockultimate.features.garden;

import static io.github.maltenn.skyblockultimate.features.garden.CropFever.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.BlockBroken;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CropFeverTest {
    private static final Setting<Boolean> ENABLED = Setting.toggle("garden.crop_fever.enabled", true);
    private Instant now = Instant.parse("2026-12-17T10:00:00Z");
    private ReplayHarness game;
    private Values values;

    @BeforeEach void start(@TempDir Path folder) {
        var module = new GeneratedModule().modules().getFirst();
        game = ReplayHarness.withServices(folder, () -> now, new ModuleDescriptor(module.id(), module.dependsOn(),
                module.features().stream().filter(f -> f.id().equals(Id.of("garden.crop_fever"))).toList()));
        values = game.session().values();
        game.kernel().settings().set(ALERT, true);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "garden", null));
        game.accept(new Facts.Chat(GameText.of("Profile ID: 12345678-1234-1234-1234-123456789ab1"), false));
    }

    @AfterEach void healthy() { assertEquals(List.of(), game.errors()); }

    private List<Map<String, Object>> listen(String name) {
        var events = new ArrayList<Map<String, Object>>();
        game.services().triggers().listen(Id.of("garden." + name), events::add);
        return events;
    }

    private void chat(String text) { game.accept(new Facts.Chat(GameText.of(text), false)); }
    private void begin() { chat(FarmEventPatterns.START.examples().getFirst()); }

    private void wheat() {
        game.kernel().events().post(new BlockBroken("minecraft:wheat", new Vec3(0, 70, 0), now.toEpochMilli()));
    }

    @Test void startBreaksAndCure() {
        var starts = listen("fever_start");
        var ends = listen("fever_end");
        wheat();
        begin();
        assertTrue(values.get(ACTIVE).orElseThrow());
        assertEquals(List.of("title Crop Fever"), game.alerts());
        assertEquals("Unknown", starts.getFirst().get("crop"));
        wheat();
        wheat();
        now = now.plusSeconds(42);
        game.ticks(20);
        assertEquals(18L, values.get(SECONDS_LEFT).orElseThrow());
        assertEquals(1L, values.get(BREAKS_AVG).orElseThrow());
        chat(FarmEventPatterns.END.examples().getFirst());
        assertEquals(Map.of("crop", "Wheat", "seconds", 42L, "breaks", 2L, "value", 0L, "timeout", false,
                "crops", "Wheat"),
                ends.getFirst());
        assertFalse(values.get(ACTIVE).orElseThrow());
        assertTrue(values.get(SECONDS_LEFT).isEmpty());
        assertTrue(values.get(PANEL).isPresent());
        now = now.plusSeconds(20);
        game.ticks(20);
        assertTrue(values.get(PANEL).isEmpty());
        game.kernel().settings().set(ALWAYS, true);
        assertTrue(values.get(PANEL).isPresent());
    }

    @Test void observedZeroHealthInterruptsAndSoundsOnlyWhenEnabled() {
        var ends = listen("fever_end");
        game.kernel().settings().set(ALERT, false);
        game.kernel().settings().set(END_ALERT, true);
        begin();
        now = now.plusSeconds(4);
        game.accept(new Facts.Chat(GameText.of("0/1086\u2764"), true));
        assertEquals(true, ends.getFirst().get("timeout"));
        assertEquals(4L, ends.getFirst().get("seconds"));
        assertEquals(List.of("sound PING"), game.alerts());
    }

    @Test void anHourlyRateWaitsForTenMinutes() {
        var match = FarmEventPatterns.DROP.compiled().matcher(FarmEventPatterns.DROP.examples().getFirst());
        assertTrue(match.matches());
        game.prices().name("DROP", match.group("item")).bazaar("DROP", 9, 8);
        game.kernel().settings().set(ALWAYS, true);
        begin();
        chat(FarmEventPatterns.DROP.examples().getFirst());
        now = now.plusSeconds(120);
        game.ticks(20);
        assertTrue(values.get(PROFIT).orElseThrow() > 0);
        assertTrue(String.valueOf(values.get(PANEL).orElseThrow()).contains("rate=0,"));
        now = now.plusSeconds(600);
        game.ticks(20);
        String later = String.valueOf(values.get(PANEL).orElseThrow());
        assertTrue(later.contains("rate=") && !later.contains("rate=0,"), later);
    }

    @Test void aDropFollowsTheProfileAndIsNeverNothing() {
        var match = FarmEventPatterns.DROP.compiled().matcher(FarmEventPatterns.DROP.examples().getFirst());
        assertTrue(match.matches());
        long amount = Long.parseLong(match.group("amount").replace(",", ""));
        game.prices().name("DROP", match.group("item")).bazaar("DROP", 9, 8).valuation(Valuation.NPC);
        begin();
        chat(FarmEventPatterns.DROP.examples().getFirst());
        assertEquals(0L, values.get(PROFIT).orElseThrow());
        assertTrue(values.get(UNPRICED).orElseThrow());
        String card = String.valueOf(values.get(PANEL).orElseThrow());
        assertTrue(card.contains("unvalued=true"), card);
        game.prices().npc("DROP", 2);
        chat(FarmEventPatterns.DROP.examples().getFirst());
        assertEquals(2 * amount, values.get(PROFIT).orElseThrow());
        assertTrue(String.valueOf(values.get(PANEL).orElseThrow()).contains("unvalued=false"));
        game.prices().valuation(Valuation.MARKET);
        chat(FarmEventPatterns.DROP.examples().getFirst());
        assertEquals(10 * amount, values.get(PROFIT).orElseThrow());
    }

    @Test void graceAndExit() {
        var ends = listen("fever_end");
        begin();
        now = now.plusSeconds(63);
        game.ticks(20);
        assertEquals(true, ends.getFirst().get("timeout"));
        begin();
        now = now.plusSeconds(6);
        game.accept(new Facts.Location("mini2", "SKYBLOCK", null, "hub", null));
        assertEquals(2, ends.size());
        assertEquals(true, ends.getLast().get("timeout"));
        assertEquals(6L, ends.getLast().get("seconds"));
        assertTrue(values.get(ACTIVE).isEmpty());
    }

    @Test void quotesAndHandles() {
        var drops = listen("fever_drop");
        var ends = listen("fever_end");
        game.prices().bazaar("SLICE", 700, 640).name("SLICE", "Enchanted Melon Slice");
        chat("RARE DROP! You dropped 1x Mystery!");
        assertTrue(values.get(UNPRICED).orElseThrow());
        begin();
        chat(FarmEventPatterns.DROP.examples().getFirst());
        assertEquals(30720L, drops.getLast().get("value"));
        assertEquals(30720L, values.get(PROFIT).orElseThrow());
        assertEquals("Rare ×2", values.get(DROPS).orElseThrow());
        game.kernel().settings().set(ENABLED, false);
        game.kernel().features().refresh();
        assertEquals(30720L, ends.getFirst().get("value"));
        assertTrue(values.get(COUNT).isEmpty());
        begin();
        game.ticks(20);
        assertEquals(1, game.alerts().size());
    }

    @Test void theDetailsSplitAFeverByCrop() {
        game.prices().bazaar("SLICE", 700, 640).name("SLICE", "Enchanted Melon Slice");
        wheat();
        begin();
        wheat();
        now = now.plusSeconds(10);
        for (int i = 0; i < 3; i++) game.kernel().events().post(
                new BlockBroken("minecraft:melon", new Vec3(i, 70, 0), now.toEpochMilli()));
        chat(FarmEventPatterns.DROP.examples().getFirst());
        now = now.plusSeconds(20);
        game.ticks(20);
        assertEquals("Melon x1 30.7k · Wheat x1", values.get(CropFever.CROPS).orElseThrow());
        assertEquals(1L, values.get(COUNT).orElseThrow());
    }
}
