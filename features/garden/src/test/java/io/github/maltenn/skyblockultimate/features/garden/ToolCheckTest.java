package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class ToolCheckTest {
    private static final Instant NOW = Instant.EPOCH;
    private static final String WHEAT = "THEORETICAL_HOE_WHEAT_3";
    private final ToolCheck check = new ToolCheck();

    static SkyblockItem tool(String id, long count) {
        return ItemReader.read(ItemReader.parseJson("{\"id\":\"" + id + "\",\"mined_crops\":" + count + "}"),
                id, List.of("LEGENDARY HOE"), 1).orElseThrow();
    }

    private void hold(String id) {
        check.hold(Optional.of(tool(id, 10)));
    }

    private ToolCheck.State state() {
        return check.state(NOW, 3, true);
    }

    @Test
    void switchingRechecksLastConfirmedCropUntilIdle() {
        for (int i = 0; i < 3; i++) check.block("minecraft:melon", NOW);
        assertEquals("no_tool", state().status());
        hold("ASPECT_OF_THE_END");
        assertEquals("no_tool", state().status());
        hold("BASIC_GARDENING_HOE");
        assertEquals("generic", state().status());
        hold(WHEAT);
        assertEquals(new ToolCheck.State("wrong", "Melon", "melon_slice", "Wheat", "Melon Dicer", "block"), state());
        hold("MELON_DICER_3");
        assertEquals("ok", state().status());
        assertEquals("ok", check.state(NOW.plusSeconds(19), 3, true).status());
        assertEquals("idle", check.state(NOW.plusSeconds(20), 3, true).status());
    }

    @Test
    void ignoresStraysAndExpiresOldEvidence() {
        hold("THEORETICAL_HOE_CANE_2");
        check.block("minecraft:sugar_cane", NOW.minusMillis(3001));
        check.block("minecraft:sugar_cane", NOW);
        check.block("minecraft:sugar_cane", NOW);
        assertEquals("idle", state().status());
        check.block("minecraft:sugar_cane", NOW);
        check.block("minecraft:red_mushroom", NOW);
        assertEquals("ok", state().status());
        check.block("minecraft:brown_mushroom", NOW);
        assertEquals("ok", state().status());
        check.block("minecraft:stone", NOW);
        assertEquals("Sugar Cane", state().crop());
    }

    @Test
    void dropsNeedRecentFarmingXpAndCountByFamily() {
        hold("THEORETICAL_HOE_SUNFLOWER_3");
        check.drop("ENCHANTED_WHEAT", NOW);
        assertEquals("idle", check.state(NOW, 1, true).status());
        check.farmingXp(NOW);
        check.drop("MOONFLOWER", NOW);
        check.drop("DOUBLE_PLANT", NOW);
        check.drop("MOONFLOWER", NOW.plusMillis(1500));
        assertEquals("ok", check.state(NOW.plusMillis(1500), 3, true).status());
        check.drop("ENCHANTED_MELON", NOW.plusMillis(1501));
        assertEquals("Sunflower", check.state(NOW.plusMillis(1501), 1, true).crop());
    }

    @Test
    void compactedFormsAndSourcePriority() {
        check.farmingXp(NOW);
        for (String id : List.of("ENCHANTED_SEEDS", "ENCHANTED_HAY_BLOCK", "ENCHANTED_WHEAT")) check.drop(id, NOW);
        assertEquals("Wheat", state().crop());
        check.block("minecraft:carved_pumpkin", NOW);
        check.block("minecraft:pumpkin", NOW);
        check.block("minecraft:pumpkin", NOW);
        assertEquals("Pumpkin", state().crop());
        for (int i = 0; i < 3; i++) check.drop("ENCHANTED_COCOA", NOW);
        assertEquals("Pumpkin", state().crop());
    }

    @Test
    void stallNeedsFourGainsOnOneUnchangedCounterAndYieldsToFreshEvidence() {
        hold(WHEAT);
        farm(NOW.minusSeconds(60), NOW.minusSeconds(30));
        check.hold(Optional.of(tool(WHEAT, 11)));
        farm(NOW.minusSeconds(29), NOW.minusSeconds(4));
        for (int i = 0; i < 4; i++) check.farmingXp(NOW.minusSeconds(1));
        assertEquals("idle", check.state(NOW.minusSeconds(1), 3, true).status(), "the counter may only be late");
        check.hold(Optional.of(tool(WHEAT, 12)));
        farm(NOW.minusSeconds(30), NOW.minusSeconds(4));
        for (int i = 0; i < 3; i++) check.farmingXp(NOW);
        assertEquals("idle", state().status());
        check.farmingXp(NOW);
        assertEquals(new ToolCheck.State("wrong", "", "", "Wheat", "Crops not counting", "counter"), state());
        check.block("minecraft:wheat", NOW);
        assertEquals("ok", check.state(NOW, 1, true).status());
        for (int i = 0; i < 4; i++) check.farmingXp(NOW);
        assertEquals("ok", check.state(NOW, 1, true).status());
    }

    /** Farming XP once a second, as with a slow crop. */
    private void farm(Instant from, Instant to) {
        for (Instant at = from; !at.isAfter(to); at = at.plusSeconds(1)) check.farmingXp(at);
    }

    /** #1454: a counter sent every ten seconds, or only now and then, is no stuck counter. */
    @Test
    void aCounterThatArrivesLateIsNoStall() {
        long count = 10;
        for (int second = 0; second < 180; second++) {
            Instant at = NOW.plusSeconds(second);
            if (second % 25 == 0) check.hold(Optional.of(tool(WHEAT, count += 400)));
            for (int i = 0; i < 2; i++) {
                check.farmingXp(at.plusMillis(i * 500));
                assertEquals("idle", check.state(at.plusMillis(i * 500), 3, true).status(), "second " + second);
            }
        }
        // It really stops: said after half a minute, and a pause starts that anew.
        Instant stop = NOW.plusSeconds(180);
        for (int half = 0; half < 60; half++) check.farmingXp(stop.plusMillis(half * 500));
        assertEquals("counter", check.state(stop.plusSeconds(30), 3, true).source());
        Instant later = stop.plusSeconds(60);
        for (int half = 0; half < 40; half++) check.farmingXp(later.plusMillis(half * 500));
        assertEquals("idle", check.state(later.plusSeconds(20), 3, true).status());
    }

    @Test
    void aSingleBreakAndItsDropCannotDoubleCount() {
        hold(WHEAT);
        check.farmingXp(NOW);
        check.block("minecraft:melon", NOW);
        check.drop("MELON", NOW);
        assertEquals("idle", check.state(NOW, 2, true).status());
        check.drop("ENCHANTED_MELON", NOW);
        assertEquals("drop", check.state(NOW, 2, true).source());
    }

    @Test
    void counterWindowAndOptOut() {
        hold(WHEAT);
        farm(NOW.minusSeconds(40).minusMillis(1), NOW.minusMillis(3001));
        for (int i = 0; i < 3; i++) check.farmingXp(NOW);
        assertEquals("idle", state().status());
        check.farmingXp(NOW);
        assertEquals("idle", check.state(NOW, 3, false).status());
    }
}
