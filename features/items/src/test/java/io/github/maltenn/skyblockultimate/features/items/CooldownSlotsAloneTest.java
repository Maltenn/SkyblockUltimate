package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.skyblock.AbilityUsed;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The marks on the slots with the cooldown card of the other module off: here that module is not even there. */
class CooldownSlotsAloneTest {
    private long now = 100_000;

    @Test
    void aCastMarksTheItemWithoutTheCooldownCard(@TempDir Path folder) {
        var game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "hub", null));
        var staff = ItemReader.read(ItemReader.parseJson("{\"id\":\"STAFF\"}"), "Staff",
                List.of("Ability: Wave RIGHT CLICK", "Mana Cost: 50", "Cooldown: 10s"), 1).orElseThrow();
        var values = game.session().values();
        values.publish(SkyblockValues.HELD_ITEM).set(staff);
        game.kernel().events().post(new AbilityUsed("Wave", 50));
        assertEquals("Wave", values.get(CooldownSlots.HELD).orElseThrow());
        now += 4000;
        game.ticks(20);
        assertEquals(6.0, values.get(CooldownSlots.LEFT).orElseThrow());
        assertEquals("6s", game.services().slotOverlays().decoration(staff, Optional.empty()).orElseThrow().text().orElseThrow());
        assertEquals(List.of(), game.alerts());
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }
}
