package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.maltenn.skyblockultimate.api.feature.GameContext;
import java.util.Set;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;

/** Every feature of the Garden rests on another player's, or stands here with what makes it right there too. */
class OwnGardenScopeTest {
    private static final Set<String> ANYWHERE = Set.of(
            // What the player breaks, holds, wears, presses, hears or picks up, whoever owns the ground.
            "garden.bps", "garden.crop_fever", "garden.farm_guide", "garden.fever_fx", "garden.mantid",
            "garden.mouse_lock", "garden.pest_profit", "garden.phantomleaf", "garden.quiet", "garden.rare_crops",
            "garden.sowdust", "garden.steady_crops", "garden.stereo", "garden.tool", "garden.tool_level", "garden.vacuum",
            // Jacob's contest is the same for everybody.
            "garden.contest", "garden.contest_medals",
            // Shows what other features read, and nothing of its own.
            "garden.hud",
            // Draws borders of any Garden and asks GUEST before it uses the player's own plot names.
            "garden.plots");

    @Test
    void aNewGardenFeatureDecidesAboutVisits() {
        var garden = GameContext.skyblock("garden");
        var running = new TreeSet<String>();
        for (var module : new GeneratedModule().modules()) {
            for (var feature : module.features()) {
                // Features that also run elsewhere ask Islands.own or SkyblockValues.GUEST where they read.
                if (!feature.scope().matches(GameContext.skyblock("hub"))
                        && feature.scope().matches(garden.visiting(true))) running.add(feature.id().value());
            }
        }
        assertEquals(new TreeSet<>(ANYWHERE), running, "add ownOnly = true, or a reason above");
    }
}
