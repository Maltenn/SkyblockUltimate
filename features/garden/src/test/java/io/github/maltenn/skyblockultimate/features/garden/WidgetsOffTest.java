package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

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
}
