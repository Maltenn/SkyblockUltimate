package io.github.maltenn.skyblockultimate.features.fishing;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.ItemGained;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.Values;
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

class FishingAreasTest {
    private static final String SLUG = "From beneath the lava appears a Magma Slug.";
    private static final String THUNDER = "You hear a massive rumble as Thunder emerges.";
    private static final String JAWBUS = "You have angered a legendary creature... Lord Jawbus has arrived.";
    private static final String DROP = "RARE DROP! [2x Radioactive Vial] (+120% ✯ Magic Find)";
    private final List<Map<String, Object>> rares = new ArrayList<>();
    private final List<Map<String, Object>> changes = new ArrayList<>();
    private final List<Map<String, Object>> drops = new ArrayList<>();
    private Instant now = Instant.EPOCH;
    private ReplayHarness replay;
    private Values values;

    @BeforeEach
    void start(@TempDir Path folder) {
        replay = ReplayHarness.withServices(folder, () -> now,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        replay.accept(new Facts.HypixelHello("PRODUCTION"));
        move("crimson_isle");
        values = replay.kernel().services().get(Values.class);
        replay.services().triggers().listen(Id.of("fishing.area_rare"), rares::add);
        replay.services().triggers().listen(Id.of("fishing.area_changed"), changes::add);
        replay.services().triggers().listen(Id.of("fishing.area_drop"), drops::add);
    }

    private void move(String island) {
        replay.accept(new Facts.Location("mini1A", "SKYBLOCK", null, island, null));
    }

    private void chat(String line) {
        replay.accept(new Facts.Chat(GameText.of(line), false));
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), replay.errors());
    }

    @Test
    void catchesDropsAndPinFollowDifferentViews() {
        chat(SLUG);
        chat(SLUG);
        chat(JAWBUS);
        assertEquals(3L, rares.getFirst().get("since"));
        assertEquals(3.0, rares.getFirst().get("average"));
        assertTrue(values.get(FishingAreas.SINCE).orElseThrow().startsWith("Thunder 3 · Jawbus 0"));
        chat(DROP);
        assertEquals(1L, drops.getFirst().get("since"));
        assertEquals(2, drops.getFirst().get("count"));
        assertEquals(2, replay.services().trackers().tracker(Id.of("fishing_area_crimson")).total("drop.radioactive_vial"));
        replay.kernel().settings().set(FishingAreas.SHOW, "crimson");
        move("hub");
        assertEquals("hub", values.get(FishingAreas.AREA).orElseThrow());
        assertEquals(Map.of("from", "crimson", "to", "hub"), changes.getLast());
        chat(DROP);
        assertEquals(1, drops.size());
        chat("A Squid appeared.");
        assertEquals(1L, values.get(FishingAreas.CATCHES).orElseThrow());
        move("crimson_isle");
        assertEquals(3L, values.get(FishingAreas.CATCHES).orElseThrow());
    }

    @Test
    void dyeCountsFromTheItemBecauseItHasNoDropLine() {
        chat(SLUG);
        chat("WOW! [MVP+] Finch found a Carmine Dye #7!");
        assertTrue(drops.isEmpty());
        replay.kernel().events().post(new ItemGained("DYE_CARMINE", "DYE_CARMINE", "Carmine Dye", 1));
        assertEquals(1, drops.size());
        assertEquals("Carmine Dye", drops.getFirst().get("item"));
        replay.kernel().events().post(new ItemGained("RADIOACTIVE_VIAL", "RADIOACTIVE_VIAL", "Radioactive Vial", 1));
        assertEquals(1, drops.size());
    }

    @Test
    void theOnlyBaitThatCameBackCostsNothing() {
        chat("Profile ID: 691d6a3b-23ea-4541-80b5-771facc73b16");
        chat(SLUG);
        chat("GREAT CATCH! You caught 540 Coins!");
        var profits = replay.services().trackers().tracker(FishingProfit.TRACKER);
        profits.add(FishingProfit.BAIT_COST, 50);
        replay.ticks(100);
        assertEquals(490L, values.get(FishingAreas.EARNED).orElseThrow());
        profits.add(FishingProfit.BAIT_COST, -50);
        replay.ticks(100);
        assertEquals(540L, values.get(FishingAreas.EARNED).orElseThrow());
        profits.add(FishingProfit.BAIT_COST, 50);
        replay.ticks(100);
        profits.resetSession();
        replay.ticks(100);
        assertEquals(490L, values.get(FishingAreas.EARNED).orElseThrow());
    }

    @Test
    void profitAndSessionResetKeepProfileHistory() {
        String first = "Profile ID: 691d6a3b-23ea-4541-80b5-771facc73b16";
        chat(first);
        chat(SLUG);
        chat("GREAT CATCH! You caught 540 Coins!");
        assertEquals(540L, values.get(FishingAreas.EARNED).orElseThrow());
        move("hub");
        chat("You caught 30 Coins!");
        assertEquals(30L, values.get(FishingAreas.EARNED).orElseThrow());
        move("crimson_isle");
        var tracker = replay.services().trackers().tracker(Id.of("fishing_area_crimson"));
        tracker.resetSession();
        replay.ticks(20);
        assertEquals(0L, values.get(FishingAreas.CATCHES).orElseThrow());
        assertEquals(0L, values.get(FishingAreas.EARNED).orElseThrow());
        assertEquals(540, tracker.total("coins"));
        assertEquals(1L, values.get(FishingAreas.SINCE_TOP).orElseThrow());
        chat("Profile ID: 891d6a3b-23ea-4541-80b5-771facc73b17");
        assertEquals(0L, values.get(FishingAreas.SINCE_TOP).orElseThrow());
        chat("You caught 12 Coins!");
        assertEquals(12L, values.get(FishingAreas.EARNED).orElseThrow());
        chat(first);
        assertEquals(1L, values.get(FishingAreas.SINCE_TOP).orElseThrow());
    }

    @Test
    void otherIslandsLeaveTheHubsRaresAlone() {
        move("hub");
        chat("You've discovered a Hub Guardian of the sea.");
        chat("A Squid appeared.");
        assertEquals("Water Hydra 2 · Hub Guardian 1", values.get(FishingAreas.SINCE).orElseThrow());
        replay.kernel().settings().set(FishingAreas.SHOW, "water");
        assertTrue(FishingAreas.content(values).toString().contains("Counts start with your next catch"));
        replay.kernel().settings().set(FishingAreas.SHOW, "auto");
        move("foraging_1");
        chat("A Squid appeared.");
        assertEquals("water", values.get(FishingAreas.AREA).orElseThrow());
        assertEquals("", values.get(FishingAreas.SINCE).orElseThrow());
        assertTrue(values.get(FishingAreas.SINCE_TOP).isEmpty());
        assertFalse(FishingAreas.content(values).toString().contains("Counts start"));
        move("hub");
        assertEquals("Water Hydra 2 · Hub Guardian 1", values.get(FishingAreas.SINCE).orElseThrow());
    }

    @Test
    void hotspotAndCastMemoryExpire() {
        move("hub");
        chat("A Snapping Turtle is coming your way, and it's ANGRY!");
        assertEquals("hotspot", values.get(FishingAreas.AREA).orElseThrow());
        now = now.plusSeconds(61);
        replay.kernel().settings().set(FishingAreas.HOTSPOT_MINUTES, 1L);
        assertEquals("hub", values.get(FishingAreas.AREA).orElseThrow());
        move("crystal_hollows");
        var liquid = values.publish(SkyblockValues.BOBBER_LIQUID);
        liquid.set("lava");
        liquid.clear();
        chat("A Flaming Worm surfaces from the depths!");
        assertEquals("hollows_lava", values.get(FishingAreas.AREA).orElseThrow());
        move("winter");
        assertEquals("jerry", values.get(FishingAreas.AREA).orElseThrow());
        move("crystal_hollows");
        assertEquals("hollows_water", values.get(FishingAreas.AREA).orElseThrow());
    }

    @Test
    void optionalLineOnlyAtCrossing() {
        replay.kernel().settings().set(FishingAreas.DRY_ALERT, true);
        for (int i = 0; i < 3; i++) chat(THUNDER);
        for (int i = 0; i < 5; i++) chat(SLUG);
        int previous = replay.alerts().size();
        assertTrue(values.get(Id.of("sbu.alert.line")).isEmpty());
        chat(SLUG);
        chat(SLUG);
        assertEquals("Crimson Isle · 6 catches without Thunder", values.get(Id.of("sbu.alert.line")).orElseThrow());
        assertEquals(1L, values.get(Id.of("sbu.alert.line_count")).orElseThrow());
        assertEquals(previous, replay.alerts().size());
    }

    @Test
    void ratesUseAreaTimeAndMissingProfitStillAllowsPin() {
        chat(SLUG);
        now = now.plusSeconds(60);
        chat("You caught 50 Coins!");
        chat(SLUG);
        assertEquals(120L, values.get(FishingAreas.CATCH_RATE).orElseThrow());
        assertEquals(3000L, values.get(FishingAreas.COIN_RATE).orElseThrow());
        move("hub");
        assertEquals(0L, values.get(FishingAreas.CATCH_RATE).orElseThrow());
        replay.kernel().settings().set(Setting.toggle("fishing.tracker.enabled", true), false);
        replay.kernel().features().refresh();
        replay.kernel().settings().set(FishingAreas.SHOW, "crimson");
        assertTrue(values.get(FishingTracker.PROFIT).isEmpty());
        assertNotEquals(Element.EMPTY, FishingAreas.content(values));
        assertFalse(FishingAreas.content(values).toString().contains("Coins"));
    }

    @Test
    void previewGenericAreaAndDisabledFeature() {
        assertEquals(Element.EMPTY, FishingAreas.content(values));
        assertNotEquals(Element.EMPTY, FishingAreas.content(FishingAreas.widget().previewReader()));
        replay.kernel().settings().set(FishingAreas.SHOW, "lotus");
        assertNotEquals(Element.EMPTY, FishingAreas.content(values));
        replay.kernel().settings().set(FishingAreas.HUD, false);
        assertEquals(Element.EMPTY, FishingAreas.content(values));
        move("foraging_3");
        assertTrue(values.get(FishingAreas.SINCE_TOP).isPresent());
        replay.kernel().settings().set(Setting.toggle("fishing.areas.enabled", true), false);
        replay.kernel().features().refresh();
        chat("A Squid appeared.");
        assertFalse(values.published().contains(FishingAreas.AREA.id()));
        assertTrue(values.get(FishingAreas.CATCHES).isEmpty());
        assertTrue(replay.alerts().stream().noneMatch(line -> line.startsWith("chat ")));
    }

    @Test
    void torrhusAndLotusFollowTheirOwnRares() {
        move("foraging_3");
        chat("A Haggard stumbles to the shore, ready for a fight!");
        chat("A Sprawl emerges from the blue, and it's looking for you!");
        chat("Something zips through the air - it's a Silkbreeze!");
        assertEquals("torrhus", values.get(FishingAreas.AREA).orElseThrow());
        assertEquals("Silkbreeze", values.get(FishingAreas.LAST).orElseThrow());
        assertEquals(3L, values.get(FishingAreas.CATCHES).orElseThrow());
        chat("A Giant Isopod was dredged up from the depths!");
        chat("RARE DROP! Isopod Husk (+210% ✯ Magic Find)");
        assertEquals("Giant Isopod", values.get(FishingAreas.LAST).orElseThrow());
        move("lotus_atoll");
        chat("An inquisitive Atoll Croaker takes the bait!");
        chat("Bow down before the Frog Prince... or pay the hefty price!");
        assertEquals("lotus", values.get(FishingAreas.AREA).orElseThrow());
        assertEquals("Frog Prince", values.get(FishingAreas.LAST).orElseThrow());
        assertEquals(2L, values.get(FishingAreas.CATCHES).orElseThrow());
    }

    private void wear() {
        replay.session().values().publish(io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues.ARMOR_HELMET).set(
                io.github.maltenn.skyblockultimate.domain.item.ItemReader.read(Map.of("id",
                        io.github.maltenn.skyblockultimate.api.skyblock.HelmetDrops.HELMET), "Hat", List.of(), 1).orElseThrow());
    }

    @Test
    void aDropTheHelmetStillHoldsCountsWhereItFell() {
        wear();
        chat(SLUG);
        chat(DROP);
        assertTrue(drops.isEmpty());
        replay.warp("mini2A", "hub", "Apple", "00000000-0000-0000-0000-000000000001");
        assertEquals(1, drops.size());
        assertEquals("crimson", drops.getFirst().get("area"));
        assertEquals(2, drops.getFirst().get("count"));
    }
}
