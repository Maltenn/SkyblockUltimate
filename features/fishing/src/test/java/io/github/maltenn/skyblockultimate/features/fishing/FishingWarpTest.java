package io.github.maltenn.skyblockultimate.features.fishing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.TextInputs;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Every island change restarts all features (docs/playtests/2026-12-21.md). What the player sees must not. */
class FishingWarpTest {
    private static final String ID = "00000000-0000-0000-0000-00000000000";
    private final Map<String, List<Map<String, Object>>> events = new HashMap<>();
    private final List<String> lines = new ArrayList<>();
    private ReplayHarness game;
    private Values values;
    private ValuePublisher<Long> bobber;
    private ValuePublisher<Boolean> bite;
    private long now = 1_000_000;

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new)).showNotices();
        values = game.session().values();
        bobber = values.publish(SkyblockValues.BOBBER_TENTHS);
        bite = values.publish(SkyblockValues.BITE);
        values.observe(ValueKey.of("sbu.alert.line", String.class), text -> text.ifPresent(lines::add));
        game.services().triggers().listenAll((id, fields) ->
                events.computeIfAbsent(id.value(), ignored -> new ArrayList<>()).add(fields));
        warp("crimson_isle", 1);
    }

    @AfterEach
    void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private void warp(String island, int profile) {
        now += 5000;
        game.warp("mini" + now + "A", island, profile == 1 ? "Apple" : "Banana", ID + profile);
    }

    private int fired(String id) {
        return events.getOrDefault(id, List.of()).size();
    }

    private void chat(String line) {
        game.accept(new Facts.Chat(GameText.of(line), false));
    }

    private void lava() {
        var liquid = values.publish(SkyblockValues.BOBBER_LIQUID);
        liquid.set("lava");
        liquid.close();
    }

    private static SkyblockItem stack(String id, int count, String... lore) {
        return new SkyblockItem(id, Optional.empty(), BaitReadings.name(id), List.of(lore), count,
                Optional.empty(), "", false, Optional.empty(), 0, 0, false, Map.of(), Map.of(), List.of(),
                Optional.empty(), Map.of());
    }

    private void toggle(String id, boolean on) {
        game.kernel().settings().set(Setting.toggle(id + ".enabled", true), on);
        game.kernel().features().refresh();
    }

    @Test
    void goldenFishKeepsItsClockOnlyWhenAsked() {
        chat("You spot a Golden Fish surface from beneath the lava!");
        chat("TROPHY FISH! You caught a Golden Fish BRONZE.");
        warp("crimson_isle", 1);
        assertEquals("idle", values.get(GoldenFish.STATE).orElseThrow());
        assertEquals(1L, values.get(GoldenFish.CAUGHT).orElseThrow());
        assertTrue(lines.stream().noneMatch(line -> line.contains("clock reset")), lines.toString());

        game.kernel().settings().set(GoldenFish.KEEP_ON_SERVER, true);
        lava();
        now += 60_000;
        warp("crimson_isle", 1);
        assertEquals(65L, values.get(GoldenFish.SECONDS).orElseThrow());
        assertEquals("waiting", values.get(GoldenFish.STATE).orElseThrow());

        warp("hub", 1);
        assertEquals("idle", values.get(GoldenFish.STATE).orElseThrow());
        assertEquals(1, lines.stream().filter(line -> line.contains("clock reset")).count(), lines.toString());
        warp("crimson_isle", 2);
        assertEquals(0L, values.get(GoldenFish.CAUGHT).orElse(0L));
    }

    private void bait(int count) {
        game.kernel().events().post(new InventorySnapshot(Map.of(8, stack("FISH_BAIT", count))));
        bobber.set(0L);
    }

    @Test
    void lowBaitWarnsOnce() {
        game.kernel().settings().set(FishingBait.WARN_AT, 64L);
        var held = values.publish(SkyblockValues.HELD_ITEM);
        held.set(stack("FISHING_ROD", 1));
        bait(40);
        assertEquals(1, fired("fishing.bait_low"));
        bobber.clear();
        warp("hub", 1);
        bait(39);
        assertEquals(1, fired("fishing.bait_low"));
        bobber.clear();
        warp("hub", 2);
        bait(39);
        assertEquals(2, fired("fishing.bait_low"));
    }

    @Test
    void biteStatisticsBelongToTheSession() {
        bobber.set(100L);
        bite.set(true);
        now += 300;
        bobber.clear();
        bite.clear();
        warp("hub", 1);
        assertEquals(1L, values.get(BiteAlert.BITES).orElseThrow());
        assertEquals(300L, values.get(BiteAlert.REACTION_AVG).orElseThrow());
        warp("hub", 2);
        assertEquals(0L, values.get(BiteAlert.BITES).orElseThrow());
        assertTrue(values.get(BiteAlert.REACTION_AVG).isEmpty());
    }

    private void reel() {
        bobber.set(8L);
        bobber.clear();
        now += 4000;
        game.ticks(20);
    }

    @Test
    void treasureStreakAndDryWarning() {
        game.kernel().settings().set(TreasureTracker.DRY_ALERT, 10L);
        bobber.set(8L);
        chat("GOOD CATCH! You caught 4x Enchanted Raw Fish!");
        bobber.clear();
        chat("GOOD CATCH! You caught 4x Enchanted Raw Fish!");
        assertEquals(1L, values.get(TreasureTracker.STREAK).orElseThrow());
        warp("hub", 1);
        assertEquals(1L, values.get(TreasureTracker.STREAK).orElseThrow());
        assertTrue(values.get(TreasureTracker.LAST).isPresent());
        for (int i = 0; i < 10; i++) reel();
        assertEquals(10L, values.get(TreasureTracker.DRY).orElseThrow());
        assertEquals(1, fired("fishing.treasure_dry"));
        warp("hub", 1);
        game.ticks(40);
        assertEquals(1, fired("fishing.treasure_dry"));
        warp("hub", 2);
        assertEquals(0L, values.get(TreasureTracker.STREAK).orElseThrow());
        assertTrue(values.get(TreasureTracker.LAST).isEmpty());
    }

    @Test
    void sparkTotalsEndOnAnotherIsland() {
        spark(1);
        warp("crimson_isle", 1);
        assertEquals(1L, values.get(ThunderSparks.COLLECTED).orElseThrow());
        spark(2);
        assertEquals(2L, values.get(ThunderSparks.COLLECTED).orElseThrow());
        warp("hub", 1);
        warp("crimson_isle", 1);
        assertEquals(0L, values.get(ThunderSparks.COLLECTED).orElseThrow());
        spark(3);
        toggle("fishing.thunder_sparks", false);
        toggle("fishing.thunder_sparks", true);
        assertEquals(0L, values.get(ThunderSparks.COLLECTED).orElseThrow());
    }

    private void spark(int id) {
        game.accept(new Facts.Entities("Me", 10, 64, 0, List.of(new SeenEntity(id, SeenEntity.HELD_HEAD,
                "texture:" + SparkTextures.KNOWN.iterator().next(), 10, 64, 0, .5, 2, 240L))));
        game.accept(new Facts.Entities("Me", 10, 64, 0, List.of()));
    }

    @Test
    void lastCatchStaysOnTheCardAndShareable() {
        chat("You hear a massive rumble as Thunder emerges.");
        chat("TROPHY FISH! You caught a Moldfin SILVER.");
        warp("hub", 1);
        assertEquals("Thunder", values.get(FishingTracker.LAST_RARE).orElseThrow());
        assertEquals("Moldfin SILVER", values.get(FishingTracker.TROPHY_LAST).orElseThrow());
        var hint = game.services().textInputs().hint(
                new TextInputs.Input(TextInputs.Kind.CHAT, "!catch", List.of(), -1)).orElseThrow();
        assertTrue(hint.replacement().isPresent(), hint.label());
        warp("hub", 2);
        assertTrue(values.get(FishingTracker.LAST_RARE).isEmpty());
    }

    @Test
    void fullBottleReminderWaitsItsMinutes() {
        game.kernel().settings().set(ChargeBottle.REMINDER, true);
        bottle();
        assertEquals(1, fired("fishing.bottle_full_reminder"));
        warp("crimson_isle", 1);
        bottle();
        assertEquals(1, fired("fishing.bottle_full_reminder"));
        warp("crimson_isle", 2);
        bottle();
        assertEquals(2, fired("fishing.bottle_full_reminder"));
    }

    private void bottle() {
        game.kernel().events().post(new InventorySnapshot(Map.of(1, stack(BottleKind.THUNDER.fullId(), 1))));
        bobber.set(1L);
        game.ticks(210);
        bobber.clear();
    }
}
