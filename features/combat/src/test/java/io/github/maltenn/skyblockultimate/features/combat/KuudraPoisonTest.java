package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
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

class KuudraPoisonTest {
    private ReplayHarness replay;
    private Values values;
    private Settings settings;
    private final List<Map<String, Object>> checks = new ArrayList<>();
    private final List<Map<String, Object>> warnings = new ArrayList<>();

    @BeforeEach
    void start(@TempDir Path folder) {
        replay = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = replay.kernel().services().get(Values.class);
        settings = replay.kernel().services().get(Settings.class);
        settings.set(KuudraPoison.TITLE, true);
        settings.set(KuudraPoison.SOUND, true);
        replay.services().triggers().listen(Id.of("combat.kuudra_check"), checks::add);
        replay.services().triggers().listen(Id.of("combat.arrow_poison_low"), warnings::add);
        replay.accept(new Facts.HypixelHello("PRODUCTION"));
        location("kuudra");
    }

    @AfterEach
    void noErrors() {
        assertEquals(List.of(), replay.errors());
    }

    private void location(String island) {
        replay.accept(new Facts.Location("mini1A", "SKYBLOCK", null, island, null));
    }

    private static SkyblockItem stack(String id, int count, String type) {
        return new SkyblockItem(id, Optional.empty(), id, List.of(), count, Optional.empty(), type, false,
                Optional.empty(), 0, 0, false, Map.of(), Map.of(), List.of(), Optional.empty(), Map.of());
    }

    private void snapshot(int count) {
        replay.kernel().events().post(new InventorySnapshot(count == 0 ? Map.of() : Map.of(
                0, stack("TOXIC_ARROW_POISON", 1, ""), 35, stack("TOXIC_ARROW_POISON", count - 1, ""),
                8, stack("OTHER", 64, ""))));
    }

    private void tier(int tier) {
        replay.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"),
                List.of(GameText.of(" \u23E3 Kuudra's Hollow (T" + tier + ")"))));
    }

    /** No tier in the sidebar: the check is made without it. */
    private void noTier() {
        replay.ticks(60);
    }

    @Test
    void basicAndHotAskForArrowsOnly() {
        var arrows = values.publish(ValueKey.of("quiver.arrows", Long.class));
        arrows.set(100L);
        snapshot(0);
        replay.ticks(5);
        assertTrue(replay.alerts().isEmpty(), "the tier is not known yet");
        tier(1);
        assertEquals(List.of("chat [SBU] Kuudra check: 100 arrows", "title Arrows low (100)", "sound WARNING"), replay.alerts());
        assertEquals("warning", checks.getFirst().get("level"));
        String card = KuudraPoison.content(values).toString();
        assertTrue(card.contains("100") && !card.contains("oison") && !card.contains("Toxic"), card);
        arrows.set(1000L);
        assertEquals(Element.EMPTY, KuudraPoison.content(values));
        replay.ticks(100);
        snapshot(12);
        snapshot(0);
        assertEquals(1, checks.size());
        assertEquals(3, replay.alerts().size());
    }

    @Test
    void hotWithoutPoisonIsQuiet() {
        tier(2);
        snapshot(0);
        noTier();
        assertTrue(replay.alerts().isEmpty());
        assertTrue(warnings.isEmpty());
        assertEquals("ok", checks.getFirst().get("level"));
        assertEquals(Element.EMPTY, KuudraPoison.content(values));
        replay.warp("mini2A", "kuudra", "Apple", "11111111-1111-1111-1111-111111111111");
        tier(3);
        snapshot(0);
        assertEquals("missing", warnings.getFirst().get("state"));
        tone(Tone.DANGER);
    }

    private void tone(Tone tone) {
        assertTrue(KuudraPoison.content(values).toString().contains(tone.text().toString()));
    }

    @Test
    void waitsForInventoryAndRearmsOnlyOnRecovery() {
        assertTrue(values.get(KuudraPoison.TOTAL).isEmpty());
        assertTrue(checks.isEmpty());
        assertTrue(replay.alerts().isEmpty());
        snapshot(12);
        assertTrue(checks.isEmpty());
        noTier();
        snapshot(12);
        assertEquals(List.of(Map.of("poison", 12L, "toxic", 12L, "twilight", 0L, "arrows", -1L,
                "state", "low", "level", "warning")), checks);
        assertEquals(12L, values.get(KuudraPoison.TOTAL).orElseThrow());
        assertEquals("low", values.get(KuudraPoison.STATE).orElseThrow());
        assertEquals(List.of("chat [SBU] Kuudra check: 12 Toxic and 0 Twilight Arrow Poison, arrows unknown",
                "title Arrow poison low (12)", "sound WARNING"), replay.alerts());
        tone(Tone.WARNING);
        snapshot(0);
        snapshot(0);
        tone(Tone.DANGER);
        snapshot(10);
        assertEquals(2, warnings.size());
        assertEquals("missing", warnings.getLast().get("state"));
        snapshot(40);
        tone(Tone.NEUTRAL);
        snapshot(31);
        assertEquals(3, warnings.size());
        assertEquals(1, checks.size());
    }

    @Test
    void bowSelectionDoesNotRepeatAndArrowsStayLocal() {
        location("hub");
        var held = values.publish(SkyblockValues.HELD_ITEM);
        snapshot(0);
        var bow = stack("TERMINATOR", 1, "SHORTBOW");
        held.set(bow);
        assertEquals(Element.EMPTY, KuudraPoison.content(values));
        held.set(stack("CRYPT_BOW", 1, "BOW"));
        settings.set(KuudraPoison.SCOPE, "bow_held");
        assertTrue(warnings.isEmpty());
        held.set(bow);
        tone(Tone.DANGER);
        held.clear();
        assertEquals(Element.EMPTY, KuudraPoison.content(values));
        held.set(bow);
        values.publish(ValueKey.of("quiver.arrows", Long.class)).set(100L);
        assertEquals(1, warnings.size());
        assertTrue(checks.isEmpty());
        location("kuudra");
        assertTrue(checks.isEmpty());
        snapshot(40);
        noTier();
        assertEquals("warning", checks.getFirst().get("level"));
        assertEquals(100L, warnings.getLast().get("arrows"));
        assertTrue(replay.alerts().contains("title Arrows low (100)"));
    }

    @Test
    void disabledArrivalStillAllowsLaterEdgesWithoutTitles() {
        settings.set(KuudraPoison.PRERUN_CHECK, false);
        settings.set(KuudraPoison.TITLE, false);
        snapshot(12);
        noTier();
        snapshot(12);
        assertTrue(checks.isEmpty());
        assertTrue(replay.alerts().isEmpty());
        snapshot(0);
        assertEquals(List.of("sound WARNING"), replay.alerts());
        settings.set(KuudraPoison.HUD, false);
        assertEquals(Element.EMPTY, KuudraPoison.content(values));
    }

    @Test
    void healthySummaryAndLateQuiverReading() {
        settings.set(KuudraPoison.PRERUN_SUMMARY, true);
        replay.kernel().events().post(new InventorySnapshot(Map.of(9, stack("TWILIGHT_ARROW_POISON", 32, ""))));
        noTier();
        assertEquals("ok", checks.getFirst().get("level"));
        assertEquals(List.of("chat [SBU] Kuudra check: 0 Toxic and 32 Twilight Arrow Poison, arrows unknown"), replay.alerts());
        var arrows = values.publish(ValueKey.of("quiver.arrows", Long.class));
        arrows.set(100L);
        arrows.set(99L);
        assertEquals(1, warnings.size());
        assertEquals(1, checks.size());
        assertTrue(KuudraPoison.content(values).toString().contains("99"));
    }

    @Test
    void aWarpDoesNotRepeatTheWarningForTheHeldBow() {
        settings.set(KuudraPoison.SCOPE, "bow_held");
        var bow = stack("TERMINATOR", 1, "SHORTBOW");
        var held = values.publish(SkyblockValues.HELD_ITEM);
        for (String server : List.of("mini2A", "mini3B")) {
            replay.warp(server, "hub", "Apple", "11111111-1111-1111-1111-111111111111");
            held.set(bow);
            snapshot(0);
        }
        assertEquals(1, warnings.size());
        replay.warp("mini4C", "hub", "Pear", "22222222-2222-2222-2222-222222222222");
        held.set(bow);
        snapshot(0);
        assertEquals(2, warnings.size(), "another profile has its own arrows");
    }

    @Test
    void theNextRunHearsAboutArrowsReadLate() {
        var arrows = values.publish(ValueKey.of("quiver.arrows", Long.class));
        for (String server : List.of("mini2A", "mini3B")) {
            arrows.clear();
            replay.warp(server, "kuudra", "Apple", "11111111-1111-1111-1111-111111111111");
            snapshot(40);
            noTier();
            arrows.set(100L);
        }
        assertEquals(2, warnings.size());
    }
}
