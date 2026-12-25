package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import java.util.Locale;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The pest, visitor and contest alerts switched off: what the others need from the tab list stays. */
class WidgetsOffTest {
    @Test
    void theOthersStillKnowPestsVisitorsAndTheContest(@TempDir Path folder) {
        var game = ReplayHarness.withServices(folder, () -> Instant.parse("2026-12-14T12:00:00Z"),
                new GeneratedModule().modules().getFirst());
        for (String feature : List.of("pests", "visitors", "contest")) {
            game.kernel().settings().set(Setting.toggle("garden." + feature + ".enabled", true), false);
        }
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini70CE", "SKYBLOCK", null, "garden", null));
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, Stream.of("               Info", "Area: Garden",
                "Jacob's Contest:", " Starts in: 1m", " ○ Mushroom", " ○ Carrot",
                "Pests:", " Alive: 8", " Plots: 3, 5", " Cooldown: MAX PESTS",
                "Visitors: (2)", " Pearl Dealer", " Odawa", " Next Visitor: 4m 12s").map(GameText::of).toList()));

        Values values = game.kernel().services().get(Values.class);
        assertEquals(Optional.of(8L), values.get(Pests.ALIVE));
        assertEquals(Optional.of("3, 5"), values.get(Pests.PLOTS));
        assertEquals(Optional.of("Pearl Dealer, Odawa"), values.get(Visitors.NAMES));
        assertEquals(Optional.of("Mushroom, Carrot"), values.get(ContestWatch.CROPS));
        assertTrue(values.get(PestFinder.NEXT_PLOT).isPresent() || game.session().mobs().wanted(), "pests are looked for");

        assertEquals(List.of(), game.alerts(), "the alerts are off");
        String card = GardenHud.content(values).toString();
        for (String row : List.of("Pests", "Visitors", "Next contest")) {
            assertFalse(card.contains("text=" + row + ","), "no row of a feature that is off: " + row);
        }
        assertEquals(List.of(), game.errors());
    }

    @Test
    void theMilestoneGoalAndSowdustNeedNoFarmingRate(@TempDir Path folder) {
        var now = new Instant[] {Instant.parse("2026-12-14T12:00:00Z")};
        var game = ReplayHarness.withServices(folder, () -> now[0], new GeneratedModule().modules().getFirst());
        var settings = game.kernel().settings();
        settings.set(Setting.toggle("garden.farming.enabled", true), false);
        settings.set(MilestoneAlert.GOAL, 12L);
        settings.set(Sowdust.GOAL, 9_000_000L);
        Values values = game.session().values();
        var held = values.publish(SkyblockValues.HELD_ITEM);
        game.warp("mini1", "garden", "Apple", "00000000-0000-0000-0000-000000000001");
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, Stream.of("Info", "Area: Garden",
                "Crop Milestones:", " Wheat 10: 0%").map(GameText::of).toList()));
        for (int i = 0; i < 40; i++) {
            held.set(ItemReader.read(ItemReader.parseJson("{\"id\":\"THEORETICAL_HOE_WHEAT_3\",\"uuid\":\"a\","
                    + "\"farmed_cultivating\":" + (1000 + 20 * i) + "}"), "Hoe", List.of(), 1).orElseThrow());
            game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(
                    GameText.of(String.format(Locale.ROOT, "Sowdust: %,d", 1_000_000 + 100 * i)))));
            now[0] = now[0].plusSeconds(1);
            game.ticks(20);
        }
        assertEquals(Optional.of(12L), values.get(MilestoneAlert.GOAL_TIER));
        assertTrue(values.get(MilestoneAlert.GOAL_ETA).isPresent());
        assertTrue(values.get(Sowdust.PER_HOUR).isPresent());
        String card = GardenHud.content(values).toString();
        for (String row : List.of("Wheat/h", "Profit/h", "To tier 11")) {
            assertFalse(card.contains("text=" + row + ","), "no row of the rate that is off: " + row);
        }
        assertTrue(card.contains("text=Sowdust goal,"), card);
        for (String row : List.of("Sowdust/h", "Sowdust goal in")) {
            assertFalse(card.contains("text=" + row + ","), "the Sowdust rows already say it: " + row);
        }
        assertEquals(List.of(), game.errors());
    }
}
